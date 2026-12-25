package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ChatbotAskRequest;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse;
import com.eams.eams_chatbot.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotService {

    private final ChatbotActionService actionService;
    private final ChatbotContextService contextService;
    private final GeminiService geminiService;

    public ChatbotAskResponse ask(ChatbotAskRequest request, UserPrincipal caller) {
        long startNs = System.nanoTime();
        String question = request.getQuery().trim();

        // 1. Check controlled action registry first (RBAC-enforced, requires explicit confirmation).
        Optional<ChatbotAskResponse> actionProposal = actionService.tryProposeAction(caller, question);
        if (actionProposal.isPresent()) {
            long totalMs = (System.nanoTime() - startNs) / 1_000_000L;
            log.info("Chatbot action handled: role={}, type={}, totalMs={}",
                    caller.getRole(), actionProposal.get().getResponseType(), totalMs);
            return actionProposal.get();
        }

        // 2. Otherwise retrieve compact, pre-aggregated, role-scoped MongoDB context and make ONE call to Gemini.
        long ctxStartNs = System.nanoTime();
        String authorizedContext = contextService.buildAuthorizedContext(caller, question, request.getHistory());
        long ctxMs = (System.nanoTime() - ctxStartNs) / 1_000_000L;

        long geminiStartNs = System.nanoTime();
        String answer = geminiService.generateAnswer(question, authorizedContext, request.getHistory());
        long geminiMs = (System.nanoTime() - geminiStartNs) / 1_000_000L;

        String responseType = detectResponseType(answer);
        long totalMs = (System.nanoTime() - startNs) / 1_000_000L;
        log.info("Chatbot ask completed: role={}, type={}, contextMs={}, geminiMs={}, totalMs={}, contextChars={}",
                caller.getRole(), responseType, ctxMs, geminiMs, totalMs, authorizedContext.length());

        return ChatbotAskResponse.builder()
                .answer(answer)
                .responseType(responseType)
                .build();
    }

    public ChatbotAskResponse confirmAction(String confirmationId, String remarks, UserPrincipal caller) {
        return actionService.confirmAction(confirmationId, remarks, caller);
    }

    public ChatbotAskResponse cancelAction(String confirmationId, UserPrincipal caller) {
        return actionService.cancelAction(confirmationId, caller);
    }

    private String detectResponseType(String answer) {
        if (answer == null) return "TEXT";
        String lower = answer.toLowerCase(Locale.ROOT);
        if (lower.contains("```chart")) {
            if (lower.contains("\"pie\"")) return "PIE_CHART";
            if (lower.contains("\"line\"")) return "LINE_CHART";
            return "BAR_CHART";
        }
        if (answer.contains("|") && answer.contains("---")) {
            return "TABLE";
        }
        return "TEXT";
    }
}
