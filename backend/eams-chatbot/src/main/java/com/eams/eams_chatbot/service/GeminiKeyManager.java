package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.config.GeminiProperties;
import com.eams.eams_chatbot.config.GeminiProperties.KeySlot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages ordered Gemini API keys (1 -> 2 -> 3 -> 4) and project-level quota cooldowns.
 * Never logs or exposes raw API keys.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiKeyManager {

    private final GeminiProperties properties;
    private final ConcurrentHashMap<String, Instant> keyCooldownUntil = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> projectCooldownUntil = new ConcurrentHashMap<>();

    public List<KeySlot> getConfiguredKeys() {
        return properties.getConfiguredKeys();
    }

    /**
     * Returns configured keys in priority order (1 -> 4), skipping keys and Google Cloud projects
     * that are currently in cooldown.
     */
    public List<KeySlot> getEligibleKeys(Instant now) {
        return properties.getConfiguredKeys().stream()
                .filter(slot -> !isInCooldown(keyCooldownUntil.get(slot.label()), now))
                .filter(slot -> !isInCooldown(projectCooldownUntil.get(slot.projectId()), now))
                .toList();
    }

    public void markKeyCooldown(KeySlot slot, String reason, Duration duration) {
        Instant until = Instant.now().plus(duration);
        keyCooldownUntil.put(slot.label(), until);
        log.warn("Gemini {} placed in cooldown for {}s (reason={})", slot.label(), duration.toSeconds(), reason);
    }

    /**
     * Marks an entire Google Cloud project pool as rate-limited so sibling keys sharing that project
     * are skipped automatically until the cooldown expires.
     */
    public void markProjectCooldown(KeySlot slot, String reason, Duration duration) {
        Instant until = Instant.now().plus(duration);
        projectCooldownUntil.put(slot.projectId(), until);
        keyCooldownUntil.put(slot.label(), until);
        log.warn("Gemini project '{}' (triggered by {}) placed in cooldown for {}s (reason={})",
                slot.projectId(), slot.label(), duration.toSeconds(), reason);
    }

    public Duration defaultCooldown() {
        return Duration.ofSeconds(properties.getResolvedCooldownSeconds());
    }

    public boolean isProjectCoolingDown(String projectId, Instant now) {
        return isInCooldown(projectCooldownUntil.get(projectId), now);
    }

    public void clearCooldowns() {
        keyCooldownUntil.clear();
        projectCooldownUntil.clear();
    }

    private boolean isInCooldown(Instant until, Instant now) {
        return until != null && until.isAfter(now);
    }
}
