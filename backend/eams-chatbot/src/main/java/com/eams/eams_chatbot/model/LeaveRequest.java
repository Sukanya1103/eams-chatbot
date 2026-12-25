package com.eams.eams_chatbot.model;

import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "leave_requests")
public class LeaveRequest {
    @Id private String id;
    private String employeeId;
    private String employeeName;
    private String department;
    private LeaveType type;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    private boolean halfDay;
    private LeaveStatus status;
    private Instant submittedAt;

    // Level 1: Manager approval fields
    private String managerId;
    private String managerName;
    private String managerDecision; // APPROVED or REJECTED
    private Instant managerApprovedAt;
    private Instant managerRejectedAt;
    private String managerRemarks;

    // Level 2: HR final approval fields
    private String hrApprovedBy;
    private String hrApprovedById;
    private Instant hrApprovedAt;
    private Instant hrRejectedAt;
    private String hrRemarks;

    // Legacy compatibility fields
    private String approvedBy;
    private String reviewerComments;

    @Builder.Default
    private List<AuditEntry> auditTrail = new ArrayList<>();

    @Version
    @JsonIgnore
    private Long version;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditEntry {
        private String action;
        private String fromStatus;
        private String toStatus;
        private String actorId;
        private String actorEmail;
        private String actorName;
        private String actorRole;
        private String remarks;
        private Instant timestamp;
    }
}
