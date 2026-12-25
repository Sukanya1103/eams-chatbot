package com.eams.eams_chatbot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "chatbot_audit_logs")
public class ChatbotAuditLog {
    @Id private String id;
    private String userId;
    private String userEmail;
    private String role;
    private String actionType;
    private String targetRecordId;
    private String previousStatus;
    private String newStatus;
    private String source; // CHATBOT
    private String confirmationId;
    private String result; // SUCCESS / FAILED
    private String details;
    private Instant timestamp;
}
