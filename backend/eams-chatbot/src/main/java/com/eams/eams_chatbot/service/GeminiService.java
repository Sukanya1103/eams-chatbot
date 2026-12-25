package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.config.GeminiProperties;
import com.eams.eams_chatbot.config.GeminiProperties.KeySlot;
import com.eams.eams_chatbot.dto.request.ChatbotAskRequest.ChatHistoryMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
public class GeminiService {

    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final int MAX_HISTORY_MESSAGES = 6;
    private static final int MAX_HISTORY_CHARS = 800;

    private static final String SYSTEM_INSTRUCTION = """
            You are a warm, smart, ChatGPT-quality HR assistant inside EAMS (Employee Attendance Management System).
            Answer strictly using the AUTHORIZED EAMS DATA provided in the current user turn.
            Rules:
            - Communicate clearly, naturally, and concisely like a real HR partner — never dump raw database lines.
            - Never invent, estimate, or assume employee names, attendance, leave balances, salaries, or policies.
            - If the user asks about salary/payroll and no backend salary records exist, politely explain that payroll data isn't connected yet.
            - Explain leave approval stages clearly:
              PENDING_MANAGER = Pending Manager Approval, PENDING_HR = Pending HR Approval (Manager approved), APPROVED = Final Approved, REJECTED_BY_MANAGER = Rejected by Manager, REJECTED_BY_HR = Rejected by HR.
            - Strictly respect the caller's role scope (Admin: org-wide, HR: org-wide HR, Manager: direct reports only, Employee: personal records only, answer-only).
            - Resolve follow-up questions (e.g., "who is absent?", "how many from IT?", "what about yesterday?", "make that a pie chart") using history + fresh authorized data.
            - Pick the best visual presentation automatically:
              * Table: use a clean Markdown table (| Col | Col | followed by | --- | --- | rows) for lists, comparisons, employees, attendance, and leaves.
              * Chart/Graph: whenever the user asks for a chart, graph, plot, visual, or breakdown, output EXACTLY ONE fenced ```chart JSON block using ONLY real numbers from AUTHORIZED EAMS DATA:
                ```chart
                {"type":"bar","title":"Chart Title","data":[{"label":"Item","value":12}]}
                ```
                Supported types: "bar", "pie", "line". Every value must be a number.
              * Always include a brief, human-friendly summary before or after every table or chart.
            - Ask a short clarifying question only if the request is genuinely ambiguous.
            """;

    /** Internal transport seam allowing deterministic failover unit tests without real HTTP calls or Mockito. */
    @FunctionalInterface
    interface GeminiTransport {
        TransportResponse send(URI endpoint, String apiKey, String payload, Duration timeout)
                throws IOException, InterruptedException;
    }

    record TransportResponse(int statusCode, String body) {
    }

    private final GeminiProperties properties;
    private final GeminiKeyManager keyManager;
    private final GeminiTransport transport;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public GeminiService(GeminiProperties properties, GeminiKeyManager keyManager) {
        this.properties = properties;
        this.keyManager = keyManager;
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.transport = (endpoint, apiKey, payload, timeout) -> {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(endpoint)
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new TransportResponse(response.statusCode(), response.body());
        };
    }

    /** Convenience constructor for tests using a single properties object. */
    public GeminiService(GeminiProperties properties) {
        this(properties, new GeminiKeyManager(properties));
    }

    /** Package-private constructor for failover tests with a stubbed transport. */
    GeminiService(GeminiProperties properties, GeminiKeyManager keyManager, GeminiTransport transport) {
        this.properties = properties;
        this.keyManager = keyManager;
        this.transport = transport;
    }

    public String generateAnswer(String question, String authorizedContext, List<ChatHistoryMessage> history) {
        List<KeySlot> configured = keyManager.getConfiguredKeys();
        if (configured.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI assistant is not configured. Set GEMINI_API_KEY_1 (or GEMINI_API_KEY) on the backend."
            );
        }

        List<KeySlot> eligible = keyManager.getEligibleKeys(Instant.now());
        if (eligible.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "All configured AI API keys/projects are temporarily rate-limited or cooling down. Please try again in a moment."
            );
        }

        String model = properties.getResolvedModel();
        String encodedModel = URLEncoder.encode(model, StandardCharsets.UTF_8);
        URI endpoint = URI.create(GEMINI_BASE_URL + encodedModel + ":generateContent");
        Duration timeout = Duration.ofSeconds(properties.getResolvedTimeoutSeconds());
        String payload = buildRequestPayload(question, authorizedContext, history);

        ResponseStatusException lastError = null;
        for (KeySlot slot : eligible) {
            // Re-check project cooldown in case a sibling key in the same loop run just exhausted this project.
            if (keyManager.isProjectCoolingDown(slot.projectId(), Instant.now())) {
                log.info("Skipping {} because project '{}' is in cooldown", slot.label(), slot.projectId());
                continue;
            }

            long startNs = System.nanoTime();
            TransportResponse response;
            try {
                response = transport.send(endpoint, slot.apiKey(), payload, timeout);
            } catch (HttpTimeoutException ex) {
                long ms = (System.nanoTime() - startNs) / 1_000_000L;
                log.warn("Gemini {} timed out after {}ms (model={}, project={}); trying next key",
                        slot.label(), ms, model, slot.projectId());
                keyManager.markKeyCooldown(slot, "TIMEOUT", keyManager.defaultCooldown());
                lastError = new ResponseStatusException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "The AI assistant took too long to respond. Please try again."
                );
                continue;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI assistant request was interrupted. Please try again."
                );
            } catch (IOException ex) {
                long ms = (System.nanoTime() - startNs) / 1_000_000L;
                log.warn("Gemini {} connection error after {}ms ({}); trying next key",
                        slot.label(), ms, ex.getClass().getSimpleName());
                keyManager.markKeyCooldown(slot, "CONNECTION_ERROR", keyManager.defaultCooldown());
                lastError = new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Unable to reach the AI service right now. Please try again."
                );
                continue;
            }

            long ms = (System.nanoTime() - startNs) / 1_000_000L;
            int status = response.statusCode();
            log.info("Gemini API responded: slot={}, project={}, model={}, status={}, latencyMs={}, payloadChars={}",
                    slot.label(), slot.projectId(), model, status, ms, payload.length());

            if (status >= 200 && status < 300) {
                return extractAnswerText(response.body());
            }

            if (status == 429) {
                keyManager.markProjectCooldown(slot, "HTTP_429", keyManager.defaultCooldown());
                lastError = new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "The AI assistant is temporarily busy due to rate limits. Please wait a moment and try again."
                );
                continue;
            }

            if (status == 503) {
                keyManager.markKeyCooldown(slot, "HTTP_503", Duration.ofSeconds(Math.min(30, properties.getResolvedCooldownSeconds())));
                lastError = new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI model is temporarily overloaded. Please try again in a few seconds."
                );
                continue;
            }

            if (status == 401 || status == 403) {
                log.error("Gemini {} auth failed with status={} (model={}); trying next key", slot.label(), status, model);
                keyManager.markKeyCooldown(slot, "HTTP_" + status, Duration.ofMinutes(5));
                lastError = new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "AI service credentials are invalid or unauthorized."
                );
                continue;
            }

            // Non-retryable errors (e.g. 400 invalid payload, 404 unknown model) fail immediately.
            log.error("Gemini API returned status={} for model={}: {}", status, model, extractErrorMessage(response.body()));
            String userMessage = status == 404
                    ? "Configured Gemini model '" + model + "' was not found or is unavailable for this API key."
                    : "The AI service returned an error. Please try again later.";
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, userMessage);
        }

        if (lastError != null) {
            throw lastError;
        }
        throw new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "All configured AI API keys/projects are temporarily unavailable. Please try again in a moment."
        );
    }

    private String extractErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) return "no details";
        try {
            JsonNode message = objectMapper.readTree(responseBody).path("error").path("message");
            String text = message.asString("");
            return text.isBlank() ? "no details" : text;
        } catch (RuntimeException ex) {
            return "unparseable error response";
        }
    }

    String buildRequestPayload(String question, String authorizedContext, List<ChatHistoryMessage> history) {
        try {
            ObjectNode root = objectMapper.createObjectNode();

            ObjectNode systemInstruction = root.putObject("system_instruction");
            systemInstruction.putArray("parts").addObject().put("text", SYSTEM_INSTRUCTION);

            ArrayNode contents = root.putArray("contents");
            if (history != null && !history.isEmpty()) {
                int start = Math.max(0, history.size() - MAX_HISTORY_MESSAGES);
                for (int i = start; i < history.size(); i++) {
                    ChatHistoryMessage msg = history.get(i);
                    if (msg == null || msg.getContent() == null || msg.getContent().isBlank()) {
                        continue;
                    }
                    String geminiRole = "assistant".equalsIgnoreCase(msg.getRole()) || "model".equalsIgnoreCase(msg.getRole())
                            ? "model"
                            : "user";
                    String trimmed = msg.getContent().trim();
                    if (trimmed.length() > MAX_HISTORY_CHARS) {
                        trimmed = trimmed.substring(0, MAX_HISTORY_CHARS) + "...";
                    }
                    ObjectNode turn = contents.addObject();
                    turn.put("role", geminiRole);
                    turn.putArray("parts").addObject().put("text", trimmed);
                }
            }

            ObjectNode currentTurn = contents.addObject();
            currentTurn.put("role", "user");
            String prompt = """
                    AUTHORIZED EAMS DATA:
                    %s

                    USER QUESTION:
                    %s
                    """.formatted(authorizedContext, question.trim());
            currentTurn.putArray("parts").addObject().put("text", prompt);

            ObjectNode generationConfig = root.putObject("generationConfig");
            generationConfig.put("temperature", 0.2);
            generationConfig.put("maxOutputTokens", properties.getResolvedMaxOutputTokens());
            // Disable runaway thinking tokens on Gemini 2.5/3.x so responses stay fast and never truncate chart JSON.
            String modelLower = properties.getResolvedModel().toLowerCase();
            if (modelLower.contains("2.5") || modelLower.contains("3.")) {
                generationConfig.putObject("thinkingConfig").put("thinkingBudget", 0);
            }

            return objectMapper.writeValueAsString(root);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Failed to serialize Gemini request payload", ex);
        }
    }

    String extractAnswerText(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                JsonNode blockReason = root.path("promptFeedback").path("blockReason");
                if (!blockReason.isMissingNode() && !blockReason.asString("").isBlank()) {
                    return "I cannot answer that request due to content safety policies.";
                }
                return "I could not generate an answer for that question. Please try rephrasing it.";
            }

            JsonNode parts = candidates.get(0).path("content").path("parts");
            StringBuilder answer = new StringBuilder();
            if (parts.isArray()) {
                for (JsonNode part : parts) {
                    // Never expose internal reasoning/thinking parts to the user.
                    if (part.path("thought").asBoolean(false)) {
                        continue;
                    }
                    String text = part.path("text").asString("");
                    if (!text.isBlank()) {
                        if (!answer.isEmpty()) {
                            answer.append('\n');
                        }
                        answer.append(text.trim());
                    }
                }
            }

            if (answer.isEmpty()) {
                return "I could not generate an answer for that question. Please try rephrasing it.";
            }
            return answer.toString();
        } catch (RuntimeException ex) {
            log.error("Failed to parse Gemini API response");
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The AI service returned an unreadable response."
            );
        }
    }
}
