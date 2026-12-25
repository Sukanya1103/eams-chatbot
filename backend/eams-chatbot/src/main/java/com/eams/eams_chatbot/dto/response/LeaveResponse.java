package com.eams.eams_chatbot.dto.response;

import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.model.LeaveRequest;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class LeaveResponse {
    private String leaveId;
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

    private String managerId;
    private String managerName;
    private String managerDecision;
    private Instant managerApprovedAt;
    private Instant managerRejectedAt;
    private String managerRemarks;

    private String hrApprovedBy;
    private String hrApprovedById;
    private Instant hrApprovedAt;
    private Instant hrRejectedAt;
    private String hrRemarks;

    private String approvedBy;
    private String reviewerComments;
    private List<LeaveRequest.AuditEntry> auditTrail;

    public static LeaveResponse from(LeaveRequest request) {
        return LeaveResponse.builder()
                .leaveId(request.getId())
                .employeeId(request.getEmployeeId())
                .employeeName(request.getEmployeeName())
                .department(request.getDepartment())
                .type(request.getType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .reason(request.getReason())
                .halfDay(request.isHalfDay())
                .status(request.getStatus())
                .submittedAt(request.getSubmittedAt())
                .managerId(request.getManagerId())
                .managerName(request.getManagerName())
                .managerDecision(request.getManagerDecision())
                .managerApprovedAt(request.getManagerApprovedAt())
                .managerRejectedAt(request.getManagerRejectedAt())
                .managerRemarks(request.getManagerRemarks())
                .hrApprovedBy(request.getHrApprovedBy())
                .hrApprovedById(request.getHrApprovedById())
                .hrApprovedAt(request.getHrApprovedAt())
                .hrRejectedAt(request.getHrRejectedAt())
                .hrRemarks(request.getHrRemarks())
                .approvedBy(request.getApprovedBy())
                .reviewerComments(request.getReviewerComments())
                .auditTrail(request.getAuditTrail() != null ? request.getAuditTrail() : List.of())
                .build();
    }
}
