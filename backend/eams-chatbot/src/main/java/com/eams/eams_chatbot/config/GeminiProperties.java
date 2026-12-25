package com.eams.eams_chatbot.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "gemini")
public class GeminiProperties {
    private Api api = new Api();
    private List<KeyEntry> keys = new ArrayList<>();
    private String model = "gemini-3.5-flash";
    private int timeoutSeconds = 35;
    private int maxOutputTokens = 2048;
    private int cooldownSeconds = 60;

    @Data
    public static class Api {
        @ToString.Exclude
        private String key = "";
    }

    @Data
    public static class KeyEntry {
        @ToString.Exclude
        private String key = "";
        private String project = "";
    }

    /** Immutable representation of a configured key slot (never logs raw key). */
    public record KeySlot(int slotNumber, String label, String projectId, @ToString.Exclude String apiKey) {
        @Override
        public String toString() {
            return "KeySlot{label='" + label + "', projectId='" + projectId + "'}";
        }
    }

    public List<KeySlot> getConfiguredKeys() {
        List<KeySlot> result = new ArrayList<>();
        if (keys != null) {
            for (int i = 0; i < keys.size(); i++) {
                KeyEntry entry = keys.get(i);
                String val = entry != null && entry.getKey() != null ? entry.getKey().trim() : "";
                if (i == 0 && val.isBlank() && api != null && api.getKey() != null) {
                    val = api.getKey().trim();
                }
                if (!val.isBlank()) {
                    String proj = entry != null && entry.getProject() != null && !entry.getProject().isBlank()
                            ? entry.getProject().trim()
                            : "project-" + (i + 1);
                    result.add(new KeySlot(i + 1, "key#" + (i + 1), proj, val));
                }
            }
        }
        // Fallback when `keys` list wasn't bound at all (e.g. legacy tests or single GEMINI_API_KEY).
        if (result.isEmpty() && api != null && api.getKey() != null && !api.getKey().isBlank()) {
            result.add(new KeySlot(1, "key#1", "project-1", api.getKey().trim()));
        }
        return result;
    }

    public boolean isConfigured() {
        return !getConfiguredKeys().isEmpty();
    }

    public String getResolvedModel() {
        return (model == null || model.isBlank()) ? "gemini-3.5-flash" : model.trim();
    }

    public int getResolvedTimeoutSeconds() {
        return timeoutSeconds > 0 ? Math.min(timeoutSeconds, 60) : 35;
    }

    public int getResolvedMaxOutputTokens() {
        return maxOutputTokens > 0 ? Math.min(maxOutputTokens, 4096) : 2048;
    }

    public int getResolvedCooldownSeconds() {
        return cooldownSeconds > 0 ? Math.min(cooldownSeconds, 600) : 60;
    }
}
