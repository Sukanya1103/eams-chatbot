package com.eams.eams_chatbot.repository;

import com.eams.eams_chatbot.model.ChatbotActionConfirmation;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatbotActionConfirmationRepository extends MongoRepository<ChatbotActionConfirmation, String> {
}
