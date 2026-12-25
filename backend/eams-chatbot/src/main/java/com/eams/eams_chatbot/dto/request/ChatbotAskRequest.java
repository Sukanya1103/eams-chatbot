package com.eams.eams_chatbot.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Intentionally contains NO role, employeeId, or access scope fields.
 * The caller's identity and permissions always come from the verified JWT SecurityContext.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotAskRequest {

    @NotBlank(message = "must not be empty")
    @Size(max = 2000, message = "must be 2000 characters or fewer")
    private String query;

    @Size(max = 20, message = "cannot contain more than 20 messages")
    private List<@Valid ChatHistoryMessage> history;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatHistoryMessage {
        @NotBlank(message = "role must not be empty")
        private String role;

        @NotBlank(message = "content must not be empty")
        @Size(max = 2000, message = "must be 2000 characters or fewer")
        private String content;
    }
}
