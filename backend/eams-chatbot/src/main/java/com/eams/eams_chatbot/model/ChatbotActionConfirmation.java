package com.eams.eams_chatbot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "chatbot_action_confirmations")
public class ChatbotActionConfirmation {
    @Id private String id;
    private String userId;
    private String userEmail;
    private String userRole;
    private String employeeId;

    private String actionType;
    private List<String> targetIds;
    private Map<String, Object> payload;

    /** PENDING, EXECUTED, CANCELLED, EXPIRED */
    private String status;

    private String title;
    private String summary;
    private Map<String, String> details;
    private String confirmLabel;

    private Instant createdAt;
    private Instant expiresAt;
    private Instant executedAt;
    private String executionResult;
}
