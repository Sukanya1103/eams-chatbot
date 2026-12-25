package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.config.GeminiProperties;
import com.eams.eams_chatbot.config.GeminiProperties.KeyEntry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeminiFailoverTest {

    private static final String OK_BODY = """
            { "candidates": [ { "content": { "parts": [ { "text": "Success from Gemini" } ] } } ] }
            """;

    private GeminiProperties fourKeyProps(String p1, String p2, String p3, String p4) {
        GeminiProperties props = new GeminiProperties();
        props.setCooldownSeconds(60);
        props.setKeys(List.of(
                entry("k1", p1),
                entry("k2", p2),
                entry("k3", p3),
                entry("k4", p4)
        ));
        return props;
    }

    private KeyEntry entry(String key, String project) {
        KeyEntry e = new KeyEntry();
        e.setKey(key);
        e.setProject(project);
        return e;
    }

    @Test
    void key1SucceedsWithoutCallingOtherKeys() {
        GeminiProperties props = fourKeyProps("p1", "p2", "p3", "p4");
        List<String> called = new ArrayList<>();
        GeminiService service = new GeminiService(props, new GeminiKeyManager(props), (uri, key, payload, timeout) -> {
            called.add(key);
            return new GeminiService.TransportResponse(200, OK_BODY);
        });

        String answer = service.generateAnswer("Hello", "ctx", List.of());
        assertEquals("Success from Gemini", answer);
        assertEquals(List.of("k1"), called);
    }

    @Test
    void key1RateLimited429FallsBackToKey2() {
        GeminiProperties props = fourKeyProps("p1", "p2", "p3", "p4");
        List<String> called = new ArrayList<>();
        GeminiService service = new GeminiService(props, new GeminiKeyManager(props), (uri, key, payload, timeout) -> {
            called.add(key);
            if ("k1".equals(key)) return new GeminiService.TransportResponse(429, "{\"error\":{\"message\":\"quota\"}}");
            return new GeminiService.TransportResponse(200, OK_BODY);
        });

        String answer = service.generateAnswer("Hello", "ctx", List.of());
        assertEquals("Success from Gemini", answer);
        assertEquals(List.of("k1", "k2"), called);
    }

    @Test
    void sharedExhaustedProjectSkipsSiblingKeyAndUsesNextProject() {
        // k1 and k2 share project "shared-alpha"; k3 is in independent "proj-beta".
        GeminiProperties props = fourKeyProps("shared-alpha", "shared-alpha", "proj-beta", "proj-gamma");
        List<String> called = new ArrayList<>();
        GeminiKeyManager manager = new GeminiKeyManager(props);
        GeminiService service = new GeminiService(props, manager, (uri, key, payload, timeout) -> {
            called.add(key);
            if ("k1".equals(key)) return new GeminiService.TransportResponse(429, "{\"error\":{\"message\":\"quota\"}}");
            return new GeminiService.TransportResponse(200, OK_BODY);
        });

        String answer = service.generateAnswer("Hello", "ctx", List.of());
        assertEquals("Success from Gemini", answer);
        // k2 MUST be skipped because it shares the exhausted project "shared-alpha" with k1!
        assertEquals(List.of("k1", "k3"), called);
    }

    @Test
    void allKeysFailThrowsCleanErrorWithoutExposingKeys() {
        GeminiProperties props = fourKeyProps("p1", "p2", "p3", "p4");
        List<String> called = new ArrayList<>();
        GeminiService service = new GeminiService(props, new GeminiKeyManager(props), (uri, key, payload, timeout) -> {
            called.add(key);
            return new GeminiService.TransportResponse(503, "{\"error\":{\"message\":\"overloaded\"}}");
        });

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.generateAnswer("Hello", "ctx", List.of())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertEquals(List.of("k1", "k2", "k3", "k4"), called);
        assertFalse(ex.getReason().contains("k1"));
        assertFalse(ex.getReason().contains("k2"));
    }

    @Test
    void temporaryTimeoutFallsBackToNextKey() {
        GeminiProperties props = fourKeyProps("p1", "p2", "p3", "p4");
        List<String> called = new ArrayList<>();
        GeminiService service = new GeminiService(props, new GeminiKeyManager(props), (uri, key, payload, timeout) -> {
            called.add(key);
            if ("k1".equals(key)) throw new HttpTimeoutException("request timed out");
            return new GeminiService.TransportResponse(200, OK_BODY);
        });

        String answer = service.generateAnswer("Hello", "ctx", List.of());
        assertEquals("Success from Gemini", answer);
        assertEquals(List.of("k1", "k2"), called);
    }
}
