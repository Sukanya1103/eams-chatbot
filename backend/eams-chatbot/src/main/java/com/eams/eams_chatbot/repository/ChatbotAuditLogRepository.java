package com.eams.eams_chatbot.repository;

import com.eams.eams_chatbot.model.ChatbotAuditLog;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ChatbotAuditLogRepository extends MongoRepository<ChatbotAuditLog, String> {
    List<ChatbotAuditLog> findByUserIdOrderByTimestampDesc(String userId);
}
