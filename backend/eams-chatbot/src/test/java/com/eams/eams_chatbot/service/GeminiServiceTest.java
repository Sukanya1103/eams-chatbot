package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.config.GeminiProperties;
import com.eams.eams_chatbot.dto.request.ChatbotAskRequest.ChatHistoryMessage;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeminiServiceTest {

    @Test
    void missingApiKeyThrowsServiceUnavailable() {
        GeminiProperties properties = new GeminiProperties();
        properties.getApi().setKey("");
        GeminiService service = new GeminiService(properties);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateAnswer("Who is absent today?", "context", List.of())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertTrue(ex.getReason().contains("GEMINI_API_KEY"));
    }

    @Test
    void buildRequestPayloadCapsHistoryAndIncludesContext() {
        GeminiProperties properties = new GeminiProperties();
        properties.setMaxOutputTokens(512);
        GeminiService service = new GeminiService(properties);

        List<ChatHistoryMessage> history = List.of(
                new ChatHistoryMessage("user", "m1"),
                new ChatHistoryMessage("assistant", "m2"),
                new ChatHistoryMessage("user", "m3"),
                new ChatHistoryMessage("assistant", "m4"),
                new ChatHistoryMessage("user", "m5"),
                new ChatHistoryMessage("assistant", "m6"),
                new ChatHistoryMessage("user", "m7"),
                new ChatHistoryMessage("assistant", "m8")
        );

        String payload = service.buildRequestPayload("What about yesterday?", "Scoped Data", history);

        assertFalse(payload.contains("\"m1\""));
        assertFalse(payload.contains("\"m2\""));
        assertTrue(payload.contains("\"m3\""));
        assertTrue(payload.contains("\"m8\""));
        assertTrue(payload.contains("\"model\""));
        assertTrue(payload.contains("Scoped Data"));
        assertTrue(payload.contains("What about yesterday?"));
        assertTrue(payload.contains("\"maxOutputTokens\":512"));
    }

    @Test
    void extractAnswerTextReadsCandidateTextAndHandlesEmpty() {
        GeminiService service = new GeminiService(new GeminiProperties());

        String validJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "thought": true, "text": "Internal reasoning draft..." },
                          { "text": "2 employees are absent today." }
                        ]
                      }
                    }
                  ]
                }
                """;
        assertEquals("2 employees are absent today.", service.extractAnswerText(validJson));

        String blockedJson = """
                { "promptFeedback": { "blockReason": "SAFETY" } }
                """;
        assertTrue(service.extractAnswerText(blockedJson).toLowerCase().contains("safety"));

        String emptyJson = """
                { "candidates": [] }
                """;
        assertTrue(service.extractAnswerText(emptyJson).toLowerCase().contains("rephrasing"));
    }
}
