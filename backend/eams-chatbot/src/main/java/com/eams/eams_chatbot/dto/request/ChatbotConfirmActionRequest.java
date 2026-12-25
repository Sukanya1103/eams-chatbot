package com.eams.eams_chatbot.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotConfirmActionRequest {
    @NotBlank(message = "confirmationId is required")
    private String confirmationId;

    @Size(max = 1000, message = "remarks must be 1000 characters or fewer")
    private String remarks;
}
