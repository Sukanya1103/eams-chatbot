package com.eams.eams_chatbot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "password_reset_tokens")
public class PasswordResetToken {
    @Id private String id;
    private String userId;
    private String email;

    /** SHA-256 hex digest of the raw URL-safe token (raw token is never stored). */
    @Indexed(unique = true)
    private String tokenHash;

    /** ONBOARDING or FORGOT_PASSWORD */
    private String purpose;

    private Instant expiresAt;
    private boolean used;
    private Instant createdAt;
    private Instant usedAt;
}
