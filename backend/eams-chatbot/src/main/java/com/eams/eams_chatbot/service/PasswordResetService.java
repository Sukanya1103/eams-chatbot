package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.PasswordResetToken;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.PasswordResetTokenRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration ONBOARDING_TTL = Duration.ofHours(24);
    private static final Duration FORGOT_PASSWORD_TTL = Duration.ofMinutes(30);

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final MongoTemplate mongoTemplate;

    public void createAndSendToken(User user, String recipientName, String purpose) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = sha256Hex(rawToken);
        Instant now = Instant.now();
        Duration ttl = "ONBOARDING".equalsIgnoreCase(purpose) ? ONBOARDING_TTL : FORGOT_PASSWORD_TTL;

        tokenRepository.save(PasswordResetToken.builder()
                .userId(user.getId())
                .email(user.getEmail().trim().toLowerCase())
                .tokenHash(tokenHash)
                .purpose(purpose)
                .used(false)
                .createdAt(now)
                .expiresAt(now.plus(ttl))
                .build());

        emailService.sendPasswordResetEmail(user.getEmail(), recipientName, rawToken, purpose);
    }

    public void requestForgotPassword(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) return;
        String email = rawEmail.trim();
        User user = userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.findAll().stream()
                        .filter(u -> u.getEmail() != null && u.getEmail().equalsIgnoreCase(email))
                        .findFirst()
                        .orElse(null));

        // Always return cleanly without revealing whether an email exists.
        if (user == null || !user.isActive()) {
            log.info("Forgot-password requested for unknown/inactive email");
            return;
        }

        String name = user.getEmployeeId() != null
                ? employeeRepository.findById(user.getEmployeeId()).map(Employee::getName).orElse(user.getEmail())
                : user.getEmail();

        createAndSendToken(user, name, "FORGOT_PASSWORD");
    }

    public void resetPassword(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset token is required.");
        }
        String tokenHash = sha256Hex(rawToken.trim());
        Instant now = Instant.now();

        // Atomic single-use token claim prevents replay attacks.
        Query query = Query.query(Criteria.where("tokenHash").is(tokenHash)
                .and("used").is(false)
                .and("expiresAt").gt(now));
        Update update = new Update()
                .set("used", true)
                .set("usedAt", now);

        PasswordResetToken claimed = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                PasswordResetToken.class
        );

        if (claimed == null) {
            PasswordResetToken existing = tokenRepository.findByTokenHash(tokenHash).orElse(null);
            if (existing == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset link.");
            }
            if (existing.isUsed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This reset link has already been used. Please request a new one.");
            }
            throw new ResponseStatusException(HttpStatus.GONE, "This reset link has expired. Please request a new one.");
        }

        User user = userRepository.findById(claimed.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User account not found."));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        log.info("Password updated via {} reset token for userId={}", claimed.getPurpose(), user.getId());
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }
}
