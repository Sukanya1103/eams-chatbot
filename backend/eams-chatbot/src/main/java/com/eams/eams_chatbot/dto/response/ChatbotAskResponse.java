package com.eams.eams_chatbot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotAskResponse {
    private String answer;

    /** TEXT, TABLE, BAR_CHART, PIE_CHART, LINE_CHART, ACTION_CONFIRMATION, ACTION_RESULT, SUMMARY */
    @Builder.Default
    private String responseType = "TEXT";

    private ActionConfirmationDto pendingAction;
    private ActionResultDto actionResult;
    private EditEmployeeDto editEmployee;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EditEmployeeDto {
        private String employeeId;
        private String name;
        private String email;
        private String role;
        private String designation;
        private String department;
        private String managerId;
        private String dateOfJoining;
        private String contactNumber;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionConfirmationDto {
        private String confirmationId;
        private String actionType;
        private String title;
        private String summary;
        private Map<String, String> details;
        private String confirmLabel;
        private Instant expiresAt;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionResultDto {
        private String actionType;
        private String status;
        private int succeeded;
        private int failed;
        private List<String> items;
    }
}
