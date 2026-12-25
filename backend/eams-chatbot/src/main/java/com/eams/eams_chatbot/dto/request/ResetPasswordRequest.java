package com.eams.eams_chatbot.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    @NotBlank(message = "token is required")
    private String token;

    @NotBlank(message = "new password is required")
    @Size(min = 8, max = 128, message = "must be between 8 and 128 characters")
    private String newPassword;
}
