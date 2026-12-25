package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ApplyLeaveRequest;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse.ActionConfirmationDto;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse.ActionResultDto;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse.EditEmployeeDto;
import com.eams.eams_chatbot.dto.response.LeaveResponse;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.ChatbotActionConfirmation;
import com.eams.eams_chatbot.model.ChatbotAuditLog;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.model.WorkFromHomeRequest;
import com.eams.eams_chatbot.repository.ChatbotActionConfirmationRepository;
import com.eams.eams_chatbot.repository.ChatbotAuditLogRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotActionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Duration CONFIRMATION_TTL = Duration.ofMinutes(10);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    private static final Pattern ISO_DATE = Pattern.compile("\\b(20\\d{2}-\\d{2}-\\d{2})\\b");
    private static final Pattern DAY_MONTH = Pattern.compile(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DURATION_DAYS = Pattern.compile(
            "\\b(\\d+|one|two|three|four|five|six|seven)\\s+days?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final ChatbotActionConfirmationRepository confirmationRepository;
    private final ChatbotAuditLogRepository auditLogRepository;
    private final LeaveRequestRepository leaveRepository;
    private final WorkFromHomeRequestRepository wfhRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final LeaveService leaveService;
    private final WorkFromHomeService wfhService;
    private final MongoTemplate mongoTemplate;

    /**
     * Checks whether the user's message is an actionable command (approve/reject leave or WFH, apply leave).
     * Returns an Optional response if handled (confirmation card, clarification, or permission refusal).
     * Returns Optional.empty() for normal informational questions so Gemini answers them with scoped data.
     */
    public Optional<ChatbotAskResponse> tryProposeAction(UserPrincipal caller, String rawQuery) {
        String lower = rawQuery.trim().toLowerCase(Locale.ROOT);

        // Ignore pure questions asking about approvals rather than commanding one.
        boolean looksLikeCommand = startsOrContainsActionVerb(lower);
        if (!looksLikeCommand) {
            return Optional.empty();
        }

        boolean mentionsLeave = lower.contains("leave");
        boolean mentionsWfh = lower.contains("wfh") || lower.contains("work from home") || lower.contains("work-from-home");
        boolean mentionsComp = lower.contains("comp-off") || lower.contains("comp off") || lower.contains("compoff") || lower.contains("compensation");
        boolean mentionsRegisterEmployee = matches(lower,
                "register employee", "register a employee", "register the employee", "register new employee", "register the new employee", "register a new employee",
                "add employee", "add new employee", "add the new employee", "add a new employee",
                "create employee", "create new employee", "create a new employee",
                "onboard employee", "onboard new employee", "onboard a new employee", "hire employee", "new employee form");
        boolean isApply = matches(lower, "apply ", "request ", "submit ", "take ", "need ");
        boolean isApprove = matches(lower, "approve ", "accept ", "grant ", "allow ");
        boolean isReject = matches(lower, "reject ", "decline ", "deny ", "refuse ");

        boolean isEditEmployee = matches(lower, "edit ", "update ", "change ", "modify ")
                && !mentionsLeave && !mentionsWfh && !mentionsComp
                && matches(lower, "employee", "department", "designation", "role", "email", "contact", "phone", "manager", "profile", "joining");

        if (isEditEmployee) {
            return Optional.of(proposeEditEmployee(caller, rawQuery, lower));
        }

        if (mentionsRegisterEmployee) {
            if (caller.getRole() != Role.HR && caller.getRole() != Role.ADMIN) {
                return Optional.of(textResponse(
                        "Only **HR** or **Admin** accounts can register new employees in EAMS."
                ));
            }
            return Optional.of(ChatbotAskResponse.builder()
                    .responseType("REGISTER_EMPLOYEE_FORM")
                    .answer("Sure! Fill out the form below and I'll register the new employee directly in EAMS and generate their temporary login password.")
                    .build());
        }

        // Employees may prepare personal leave requests, but cannot approve or reject requests.
        if (caller.getRole() == Role.EMPLOYEE) {
            if ((isApprove || isReject) && (mentionsLeave || mentionsWfh || mentionsComp)) {
                return Optional.of(textResponse(
                        "You don't have permission to approve or reject workplace requests as an **Employee**. "
                                + "I can still answer questions about your personal records."
                ));
            }
            if (isApply && (mentionsLeave || mentionsWfh)) {
                if (mentionsLeave && !mentionsWfh) {
                    return Optional.of(proposeApplyLeave(caller, rawQuery, lower));
                }
                return Optional.of(textResponse(
                    "As an **Employee**, the assistant cannot submit work-from-home requests directly. "
                        + "Please submit your request from the **Work From Home** page in the sidebar."
                ));
            }
            return Optional.empty();
        }

        if ((isApprove || isReject) && mentionsWfh && !mentionsLeave) {
            return Optional.of(proposeWfhDecision(caller, rawQuery, lower, isApprove));
        }
        if ((isApprove || isReject) && mentionsLeave) {
            boolean isBulk = lower.contains("all ");
            if (isBulk && isApprove) {
                return Optional.of(proposeBulkApproveHrLeaves(caller));
            }
            return Optional.of(proposeLeaveDecision(caller, rawQuery, lower, isApprove));
        }

        return Optional.empty();
    }

    public ChatbotAskResponse confirmAction(String confirmationId, String remarks, UserPrincipal caller) {
        Instant now = Instant.now();

        // Atomic transition: binds to exact confirmationId, caller userId, PENDING status, and unexpired TTL.
        Query query = Query.query(Criteria.where("_id").is(confirmationId)
                .and("userId").is(caller.getId())
                .and("status").is("PENDING")
                .and("expiresAt").gt(now));
        Update claim = new Update()
                .set("status", "EXECUTED")
                .set("executedAt", now);

        ChatbotActionConfirmation confirmation = mongoTemplate.findAndModify(
                query,
                claim,
                FindAndModifyOptions.options().returnNew(true),
                ChatbotActionConfirmation.class
        );

        if (confirmation == null) {
            ChatbotActionConfirmation existing = confirmationRepository.findById(confirmationId).orElse(null);
            if (existing == null || !caller.getId().equals(existing.getUserId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Action confirmation not found for your account.");
            }
            if ("EXECUTED".equals(existing.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This action has already been executed.");
            }
            if ("CANCELLED".equals(existing.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This action was already cancelled.");
            }
            if (existing.getExpiresAt() != null && !existing.getExpiresAt().isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.GONE, "This confirmation has expired. Please ask again.");
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This confirmation is no longer valid.");
        }

        String effectiveRemarks = (remarks != null && !remarks.isBlank())
                ? remarks.trim()
                : stringVal(confirmation.getPayload(), "remarks");

        return switch (confirmation.getActionType()) {
            case "APPROVE_MANAGER_LEAVE" -> executeSingleLeaveDecision(confirmation, true, effectiveRemarks, caller, now, "PENDING_HR");
            case "REJECT_MANAGER_LEAVE" -> executeSingleLeaveDecision(confirmation, false, effectiveRemarks, caller, now, "REJECTED_BY_MANAGER");
            case "APPROVE_HR_LEAVE" -> executeSingleLeaveDecision(confirmation, true, effectiveRemarks, caller, now, "APPROVED");
            case "REJECT_HR_LEAVE" -> executeSingleLeaveDecision(confirmation, false, effectiveRemarks, caller, now, "REJECTED_BY_HR");
            case "APPROVE_ALL_PENDING_HR_LEAVES" -> executeBulkHrApprove(confirmation, effectiveRemarks, caller, now);
            case "APPLY_LEAVE" -> executeApplyLeave(confirmation, caller, now);
            case "APPROVE_WFH" -> executeWfhDecision(confirmation, true, effectiveRemarks, caller, now);
            case "REJECT_WFH" -> executeWfhDecision(confirmation, false, effectiveRemarks, caller, now);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action type.");
        };
    }

    public ChatbotAskResponse cancelAction(String confirmationId, UserPrincipal caller) {
        Query query = Query.query(Criteria.where("_id").is(confirmationId)
                .and("userId").is(caller.getId())
                .and("status").is("PENDING"));
        Update update = new Update()
                .set("status", "CANCELLED")
                .set("executedAt", Instant.now())
                .set("executionResult", "Cancelled by user");

        ChatbotActionConfirmation cancelled = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                ChatbotActionConfirmation.class
        );
        if (cancelled == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Action is already completed, cancelled, or expired.");
        }

        writeAudit(caller, cancelled.getActionType(), joinIds(cancelled.getTargetIds()),
                "PENDING", "CANCELLED", cancelled.getId(), "SUCCESS", "User cancelled confirmation");

        return ChatbotAskResponse.builder()
                .responseType("ACTION_RESULT")
                .answer("No problem — I cancelled that request and no changes were made.")
                .actionResult(ActionResultDto.builder()
                        .actionType(cancelled.getActionType())
                        .status("CANCELLED")
                        .succeeded(0)
                        .failed(0)
                        .items(List.of("Cancelled without modifying any records."))
                        .build())
                .build();
    }

    // ---------- Proposal Builders ----------

    private ChatbotAskResponse proposeEditEmployee(UserPrincipal caller, String rawQuery, String lower) {
        if (caller.getRole() != Role.HR && caller.getRole() != Role.ADMIN) {
            return textResponse("Only **HR** or **Admin** accounts can edit employee details.");
        }

        List<Employee> matches = employeeRepository.findAll().stream()
                .filter(e -> nameMatches(e.getName(), lower))
                .toList();

        if (matches.isEmpty()) {
            return textResponse("I couldn't find an employee matching that name. Please share the employee's full name to open their edit form.");
        }
        if (matches.size() > 1) {
            String list = matches.stream().limit(6)
                    .map(e -> "- " + e.getName() + " (" + e.getDepartment() + ", " + e.getEmail() + ")")
                    .collect(Collectors.joining("\n"));
            return textResponse("I found multiple matching employees. Please specify the full name:\n" + list);
        }

        Employee emp = matches.getFirst();
        String role = userRepository.findByEmployeeId(emp.getId())
                .map(User::getRole)
                .map(Role::name)
                .orElse("EMPLOYEE");

        String suggestedDepartment = emp.getDepartment();
        String suggestedDesignation = emp.getDesignation();
        Matcher toMatcher = Pattern.compile("(?i)\\bto\\s+([A-Za-z0-9&\\s/-]{2,40})\\s*$").matcher(rawQuery.trim());
        if (toMatcher.find()) {
            String newValue = toMatcher.group(1).trim();
            if (!newValue.isBlank()) {
                if (lower.contains("department")) {
                    suggestedDepartment = capitalizeWords(newValue);
                } else if (lower.contains("designation") || lower.contains("title")) {
                    suggestedDesignation = capitalizeWords(newValue);
                }
            }
        }

        return ChatbotAskResponse.builder()
                .responseType("EDIT_EMPLOYEE_FORM")
                .answer("Sure! Here is **" + emp.getName() + "**'s profile pre-filled for editing. Review the details below and click **Save Changes** to update MongoDB.")
                .editEmployee(EditEmployeeDto.builder()
                        .employeeId(emp.getId())
                        .name(emp.getName())
                        .email(emp.getEmail())
                        .role(role)
                        .designation(suggestedDesignation)
                        .department(suggestedDepartment)
                        .managerId(emp.getManagerId())
                        .dateOfJoining(emp.getDateOfJoining() != null ? emp.getDateOfJoining().toString() : null)
                        .contactNumber(emp.getContactNumber())
                        .build())
                .build();
    }

    private String capitalizeWords(String value) {
        String[] parts = value.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty()) {
                if (!sb.isEmpty()) sb.append(' ');
                sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
            }
        }
        return sb.toString();
    }

    private ChatbotAskResponse proposeApplyLeave(UserPrincipal caller, String rawQuery, String lower) {
        if (caller.getRole() != Role.EMPLOYEE || caller.getEmployeeId() == null) {
            return textResponse("Only employee accounts can submit personal leave requests through the assistant.");
        }

        LeaveType leaveType = parseLeaveType(lower);
        LocalDate startDate = parseStartDate(lower);
        int days = parseDurationDays(lower);
        boolean halfDay = lower.contains("half day") || lower.contains("half-day");

        if (leaveType == null || startDate == null) {
            List<String> missing = new ArrayList<>();
            if (leaveType == null) missing.add("leave type (e.g., Casual, Sick, Earned, Unpaid)");
            if (startDate == null) missing.add("start date (e.g., 29 December or 2026-12-29)");
            return textResponse("I'd be happy to submit that leave request! Please share the missing detail(s): "
                    + String.join(" and ", missing) + ".");
        }

        LocalDate endDate = halfDay ? startDate : startDate.plusDays(Math.max(0, days - 1));
        String reason = extractReason(rawQuery, leaveType);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("leaveType", leaveType.name());
        payload.put("startDate", startDate.toString());
        payload.put("endDate", endDate.toString());
        payload.put("halfDay", halfDay);
        payload.put("reason", reason);

        Map<String, String> details = new LinkedHashMap<>();
        details.put("Leave Type", leaveType.name());
        details.put("Dates", startDate.equals(endDate) ? startDate.format(SHORT_DATE) : startDate.format(SHORT_DATE) + " → " + endDate.format(SHORT_DATE));
        details.put("Duration", halfDay ? "Half day" : days + (days == 1 ? " day" : " days"));
        details.put("Reason", reason);
        details.put("Initial Status", "Pending Manager Approval");

        ChatbotActionConfirmation saved = saveConfirmation(
                caller, "APPLY_LEAVE", List.of(caller.getEmployeeId()), payload,
                "Submit Leave Request",
                "Your request will be sent to your reporting manager for approval, then forwarded to HR for final approval.",
                details, "Submit Leave"
        );

        return confirmationResponse(
                "I've prepared your **" + leaveType.name().toLowerCase(Locale.ROOT) + " leave** request for **"
                        + details.get("Dates") + "**. Please confirm if you'd like me to submit it.",
                saved
        );
    }

    private ChatbotAskResponse proposeLeaveDecision(UserPrincipal caller, String rawQuery, String lower, boolean approve) {
        Role role = caller.getRole();
        if (role == Role.EMPLOYEE) {
            return textResponse("You don't have permission to approve or reject leave requests. Employees can only view and apply for their own leave.");
        }

        String verb = approve ? "approve" : "reject";
        List<LeaveRequest> pool = loadScopedLeaves(caller);
        LocalDate mentionedDate = parseStartDate(lower);

        // Find matching employee name from authorized pool (or check full org to give clear unauthorized message for Manager).
        List<LeaveRequest> candidates = pool.stream()
                .filter(l -> nameMatches(l.getEmployeeName(), lower))
                .filter(l -> mentionedDate == null || (!mentionedDate.isBefore(l.getStartDate()) && !mentionedDate.isAfter(l.getEndDate())))
                .toList();

        if (candidates.isEmpty()) {
            // Check if a Manager asked about an employee outside their direct reporting scope.
            if (role == Role.MANAGER) {
                boolean existsElsewhere = leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                        .anyMatch(l -> nameMatches(l.getEmployeeName(), lower));
                if (existsElsewhere) {
                    return textResponse("I can't " + verb + " that request because that employee is not in your direct reporting team.");
                }
            }
            return textResponse("I couldn't find a matching leave request"
                    + (mentionedDate != null ? " for " + mentionedDate.format(SHORT_DATE) : "")
                    + " in your authorized scope. Please double-check the employee's full name or date.");
        }

        // Narrow to actionable status for this role.
        List<LeaveRequest> actionable = candidates.stream()
                .filter(l -> role == Role.MANAGER ? l.getStatus().isAwaitingManager() : l.getStatus() == LeaveStatus.PENDING_HR)
                .toList();

        if (actionable.isEmpty()) {
            LeaveRequest sample = candidates.getFirst();
            if ((role == Role.HR || role == Role.ADMIN) && sample.getStatus().isAwaitingManager()) {
                return textResponse("I can't " + verb + " **" + sample.getEmployeeName() + "**'s leave request yet because it is still **Pending Manager Approval**. "
                        + "Under the two-level workflow, the reporting manager must approve it before HR can act.");
            }
            return textResponse("I couldn't " + verb + " **" + sample.getEmployeeName()
                    + "**'s leave request because its current status is **" + humanStatus(sample.getStatus()) + "**.");
        }

        if (actionable.size() > 1) {
            String list = actionable.stream().limit(5)
                    .map(l -> "- " + l.getEmployeeName() + " (" + l.getType() + ", " + l.getStartDate() + " → " + l.getEndDate() + ")")
                    .collect(Collectors.joining("\n"));
            return textResponse("I found multiple matching leave requests. Please specify which one (with full name and date):\n" + list);
        }

        LeaveRequest target = actionable.getFirst();
        String actionType = role == Role.MANAGER
                ? (approve ? "APPROVE_MANAGER_LEAVE" : "REJECT_MANAGER_LEAVE")
                : (approve ? "APPROVE_HR_LEAVE" : "REJECT_HR_LEAVE");

        Map<String, String> details = new LinkedHashMap<>();
        details.put("Employee", target.getEmployeeName());
        if (target.getDepartment() != null && !target.getDepartment().isBlank()) {
            details.put("Department", target.getDepartment());
        }
        details.put("Leave Type", String.valueOf(target.getType()));
        details.put("Dates", target.getStartDate() + " → " + target.getEndDate());
        details.put("Current Status", humanStatus(target.getStatus()));
        details.put("Next Status", approve
                ? (role == Role.MANAGER ? "Pending HR Approval" : "Approved (Final)")
                : (role == Role.MANAGER ? "Rejected by Manager" : "Rejected by HR"));
        if (role != Role.MANAGER && target.getManagerName() != null) {
            details.put("Manager Approved By", target.getManagerName());
        }

        String summary = role == Role.MANAGER
                ? (approve ? "Manager approval will forward this request to HR for final approval." : "This will reject the request at the Manager level.")
                : (approve ? "This will grant final HR approval for the leave request." : "This will reject the request at the HR level.");

        ChatbotActionConfirmation saved = saveConfirmation(
                caller, actionType, List.of(target.getId()), new LinkedHashMap<>(),
                (approve ? "Approve" : "Reject") + " Leave Request",
                summary,
                details,
                approve ? "Approve Leave" : "Reject Leave"
        );

        return confirmationResponse(
                "I found **" + target.getEmployeeName() + "**'s " + target.getType().name().toLowerCase(Locale.ROOT)
                        + " leave request for **" + target.getStartDate() + " → " + target.getEndDate()
                        + "**.\n\n" + summary + "\n\nWould you like me to proceed?",
                saved
        );
    }

    private ChatbotAskResponse proposeBulkApproveHrLeaves(UserPrincipal caller) {
        if (caller.getRole() != Role.HR && caller.getRole() != Role.ADMIN) {
            return textResponse("Only HR or Admin users can bulk-approve requests awaiting HR final approval.");
        }

        List<LeaveRequest> pendingHr = leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                .filter(l -> l.getStatus() == LeaveStatus.PENDING_HR)
                .toList();

        if (pendingHr.isEmpty()) {
            return textResponse("There are currently no manager-approved leave requests waiting for HR final approval.");
        }

        List<String> targetIds = pendingHr.stream().map(LeaveRequest::getId).toList();
        String preview = pendingHr.stream().limit(8)
                .map(l -> l.getEmployeeName() + " (" + l.getType() + ", " + l.getStartDate() + " → " + l.getEndDate() + ")")
                .collect(Collectors.joining("; "));
        if (pendingHr.size() > 8) {
            preview += "; +" + (pendingHr.size() - 8) + " more";
        }

        Map<String, String> details = new LinkedHashMap<>();
        details.put("Requests Count", String.valueOf(pendingHr.size()));
        details.put("Current Status", "Pending HR Approval");
        details.put("Next Status", "Approved (Final)");
        details.put("Employees", preview);

        ChatbotActionConfirmation saved = saveConfirmation(
                caller, "APPROVE_ALL_PENDING_HR_LEAVES", targetIds, new LinkedHashMap<>(),
                "Bulk Approve HR Leave Requests",
                "This will grant final approval to all " + pendingHr.size() + " manager-approved leave request(s) listed below.",
                details,
                "Approve All (" + pendingHr.size() + ")"
        );

        return confirmationResponse(
                "I found **" + pendingHr.size() + "** manager-approved leave request(s) waiting for HR final approval. "
                        + "Please review and confirm before I approve them.",
                saved
        );
    }

    private ChatbotAskResponse proposeWfhDecision(UserPrincipal caller, String rawQuery, String lower, boolean approve) {
        if (caller.getRole() != Role.HR && caller.getRole() != Role.ADMIN) {
            return textResponse("Only HR or Admin users can approve or reject work-from-home requests.");
        }

        List<WorkFromHomeRequest> pending = wfhRepository.findAllByOrderBySubmittedAtDesc().stream()
                .filter(w -> "PENDING".equalsIgnoreCase(w.getStatus()))
                .filter(w -> nameMatches(w.getEmployeeName(), lower))
                .toList();

        if (pending.isEmpty()) {
            return textResponse("I couldn't find a pending WFH request matching that employee name.");
        }
        if (pending.size() > 1) {
            return textResponse("Multiple pending WFH requests matched that name. Please specify the employee's full name.");
        }

        WorkFromHomeRequest target = pending.getFirst();
        Map<String, String> details = new LinkedHashMap<>();
        details.put("Employee", target.getEmployeeName());
        details.put("Dates", target.getStartDate() + " → " + target.getEndDate());
        details.put("Reason", target.getReason());
        details.put("Current Status", "Pending");
        details.put("Next Status", approve ? "Approved" : "Rejected");

        ChatbotActionConfirmation saved = saveConfirmation(
                caller, approve ? "APPROVE_WFH" : "REJECT_WFH", List.of(target.getId()), new LinkedHashMap<>(),
                (approve ? "Approve" : "Reject") + " WFH Request",
                "This will update the employee's work-from-home request immediately.",
                details,
                approve ? "Approve WFH" : "Reject WFH"
        );

        return confirmationResponse(
                "I found **" + target.getEmployeeName() + "**'s pending WFH request for **"
                        + target.getStartDate() + " → " + target.getEndDate() + "**. Would you like me to proceed?",
                saved
        );
    }

    // ---------- Execution Handlers (delegate to existing business services!) ----------

    private ChatbotAskResponse executeSingleLeaveDecision(
            ChatbotActionConfirmation confirmation,
            boolean approve,
            String remarks,
            UserPrincipal caller,
            Instant now,
            String expectedNewStatus
    ) {
        String leaveId = confirmation.getTargetIds().getFirst();
        LeaveRequest before = leaveRepository.findById(leaveId).orElse(null);
        String prevStatus = before != null && before.getStatus() != null ? before.getStatus().name() : "UNKNOWN";

        try {
            LeaveResponse result = leaveService.review(leaveId, approve, remarks, caller);
            writeAudit(caller, confirmation.getActionType(), leaveId, prevStatus, result.getStatus().name(),
                    confirmation.getId(), "SUCCESS", "Remarks: " + (remarks == null ? "-" : remarks));

            String message = switch (result.getStatus()) {
                case PENDING_HR -> "Done! **" + result.getEmployeeName()
                        + "**'s leave request has been approved at the Manager level and forwarded to HR for final approval.";
                case APPROVED -> "Done! **" + result.getEmployeeName()
                        + "**'s leave request has received final HR approval.";
                case REJECTED_BY_MANAGER -> "Done. **" + result.getEmployeeName()
                        + "**'s leave request has been rejected at the Manager level.";
                case REJECTED_BY_HR -> "Done. **" + result.getEmployeeName()
                        + "**'s leave request has been rejected by HR.";
                default -> "Leave request updated to " + result.getStatus() + ".";
            };

            return ChatbotAskResponse.builder()
                    .responseType("ACTION_RESULT")
                    .answer(message)
                    .actionResult(ActionResultDto.builder()
                            .actionType(confirmation.getActionType())
                            .status("SUCCESS")
                            .succeeded(1)
                            .failed(0)
                            .items(List.of(result.getEmployeeName() + ": " + humanStatus(result.getStatus())))
                            .build())
                    .build();
        } catch (ResponseStatusException ex) {
            writeAudit(caller, confirmation.getActionType(), leaveId, prevStatus, prevStatus,
                    confirmation.getId(), "FAILED", ex.getReason());
            return ChatbotAskResponse.builder()
                    .responseType("ACTION_RESULT")
                    .answer("I couldn't complete that action: " + ex.getReason())
                    .actionResult(ActionResultDto.builder()
                            .actionType(confirmation.getActionType())
                            .status("FAILED")
                            .succeeded(0)
                            .failed(1)
                            .items(List.of(ex.getReason() != null ? ex.getReason() : "Action failed"))
                            .build())
                    .build();
        }
    }

    private ChatbotAskResponse executeBulkHrApprove(
            ChatbotActionConfirmation confirmation,
            String remarks,
            UserPrincipal caller,
            Instant now
    ) {
        int succeeded = 0;
        int failed = 0;
        List<String> items = new ArrayList<>();

        for (String leaveId : confirmation.getTargetIds()) {
            LeaveRequest before = leaveRepository.findById(leaveId).orElse(null);
            String name = before != null ? before.getEmployeeName() : leaveId;
            String prevStatus = before != null && before.getStatus() != null ? before.getStatus().name() : "UNKNOWN";
            try {
                LeaveResponse updated = leaveService.review(leaveId, true, remarks, caller);
                succeeded++;
                items.add(updated.getEmployeeName() + ": Approved");
                writeAudit(caller, confirmation.getActionType(), leaveId, prevStatus, updated.getStatus().name(),
                        confirmation.getId(), "SUCCESS", "Bulk HR approval");
            } catch (ResponseStatusException ex) {
                failed++;
                items.add(name + ": Skipped (" + ex.getReason() + ")");
                writeAudit(caller, confirmation.getActionType(), leaveId, prevStatus, prevStatus,
                        confirmation.getId(), "FAILED", ex.getReason());
            }
        }

        String summary = "Bulk approval finished: **" + succeeded + " approved**"
                + (failed > 0 ? ", **" + failed + " skipped**" : "") + ".\n\n"
                + items.stream().map(i -> "- " + i).collect(Collectors.joining("\n"));

        return ChatbotAskResponse.builder()
                .responseType("ACTION_RESULT")
                .answer(summary)
                .actionResult(ActionResultDto.builder()
                        .actionType(confirmation.getActionType())
                        .status(failed == 0 ? "SUCCESS" : "PARTIAL")
                        .succeeded(succeeded)
                        .failed(failed)
                        .items(items)
                        .build())
                .build();
    }

    private ChatbotAskResponse executeApplyLeave(ChatbotActionConfirmation confirmation, UserPrincipal caller, Instant now) {
        Map<String, Object> payload = confirmation.getPayload();
        ApplyLeaveRequest req = new ApplyLeaveRequest();
        req.setType(LeaveType.valueOf(String.valueOf(payload.get("leaveType"))));
        req.setStartDate(LocalDate.parse(String.valueOf(payload.get("startDate"))));
        req.setEndDate(LocalDate.parse(String.valueOf(payload.get("endDate"))));
        req.setHalfDay(Boolean.TRUE.equals(payload.get("halfDay")));
        req.setReason(String.valueOf(payload.getOrDefault("reason", "Personal leave")));

        try {
            LeaveResponse created = leaveService.apply(req, caller);
            writeAudit(caller, "APPLY_LEAVE", created.getLeaveId(), "NONE", created.getStatus().name(),
                    confirmation.getId(), "SUCCESS", created.getStartDate() + " to " + created.getEndDate());
            return ChatbotAskResponse.builder()
                    .responseType("ACTION_RESULT")
                    .answer("Your **" + created.getType().name().toLowerCase(Locale.ROOT) + " leave** request for **"
                            + created.getStartDate() + " → " + created.getEndDate()
                            + "** has been submitted! Its current status is **Pending Manager Approval**.")
                    .actionResult(ActionResultDto.builder()
                            .actionType("APPLY_LEAVE")
                            .status("SUCCESS")
                            .succeeded(1)
                            .failed(0)
                            .items(List.of("Request ID: " + created.getLeaveId() + " (Pending Manager Approval)"))
                            .build())
                    .build();
        } catch (ResponseStatusException ex) {
            writeAudit(caller, "APPLY_LEAVE", null, "NONE", "FAILED", confirmation.getId(), "FAILED", ex.getReason());
            return textResponse("I couldn't submit your leave request: " + ex.getReason());
        }
    }

    private ChatbotAskResponse executeWfhDecision(
            ChatbotActionConfirmation confirmation,
            boolean approve,
            String remarks,
            UserPrincipal caller,
            Instant now
    ) {
        String id = confirmation.getTargetIds().getFirst();
        try {
            WorkFromHomeRequest updated = wfhService.review(id, approve, remarks, caller);
            writeAudit(caller, confirmation.getActionType(), id, "PENDING", updated.getStatus(),
                    confirmation.getId(), "SUCCESS", "WFH reviewed via chatbot");
            return ChatbotAskResponse.builder()
                    .responseType("ACTION_RESULT")
                    .answer("Done! **" + updated.getEmployeeName() + "**'s WFH request has been **" + updated.getStatus().toLowerCase(Locale.ROOT) + "**.")
                    .actionResult(ActionResultDto.builder()
                            .actionType(confirmation.getActionType())
                            .status("SUCCESS")
                            .succeeded(1)
                            .failed(0)
                            .items(List.of(updated.getEmployeeName() + ": " + updated.getStatus()))
                            .build())
                    .build();
        } catch (ResponseStatusException ex) {
            writeAudit(caller, confirmation.getActionType(), id, "PENDING", "FAILED", confirmation.getId(), "FAILED", ex.getReason());
            return textResponse("I couldn't process that WFH request: " + ex.getReason());
        }
    }

    // ---------- Helpers ----------

    private List<LeaveRequest> loadScopedLeaves(UserPrincipal caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.HR) {
            return leaveRepository.findAllByOrderBySubmittedAtDesc();
        }
        if (caller.getRole() == Role.MANAGER && caller.getEmployeeId() != null) {
            Set<String> teamIds = employeeRepository.findByManagerId(caller.getEmployeeId()).stream()
                    .map(Employee::getId)
                    .collect(Collectors.toSet());
            return leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(l -> teamIds.contains(l.getEmployeeId()))
                    .toList();
        }
        return List.of();
    }

    private ChatbotActionConfirmation saveConfirmation(
            UserPrincipal caller,
            String actionType,
            List<String> targetIds,
            Map<String, Object> payload,
            String title,
            String summary,
            Map<String, String> details,
            String confirmLabel
    ) {
        Instant now = Instant.now();
        return confirmationRepository.save(ChatbotActionConfirmation.builder()
                .userId(caller.getId())
                .userEmail(caller.getEmail())
                .userRole(caller.getRole().name())
                .employeeId(caller.getEmployeeId())
                .actionType(actionType)
                .targetIds(targetIds)
                .payload(payload)
                .status("PENDING")
                .title(title)
                .summary(summary)
                .details(details)
                .confirmLabel(confirmLabel)
                .createdAt(now)
                .expiresAt(now.plus(CONFIRMATION_TTL))
                .build());
    }

    private ChatbotAskResponse confirmationResponse(String answer, ChatbotActionConfirmation saved) {
        return ChatbotAskResponse.builder()
                .responseType("ACTION_CONFIRMATION")
                .answer(answer)
                .pendingAction(ActionConfirmationDto.builder()
                        .confirmationId(saved.getId())
                        .actionType(saved.getActionType())
                        .title(saved.getTitle())
                        .summary(saved.getSummary())
                        .details(saved.getDetails())
                        .confirmLabel(saved.getConfirmLabel())
                        .expiresAt(saved.getExpiresAt())
                        .status(saved.getStatus())
                        .build())
                .build();
    }

    private void writeAudit(
            UserPrincipal caller,
            String actionType,
            String targetRecordId,
            String previousStatus,
            String newStatus,
            String confirmationId,
            String result,
            String details
    ) {
        try {
            auditLogRepository.save(ChatbotAuditLog.builder()
                    .userId(caller.getId())
                    .userEmail(caller.getEmail())
                    .role(caller.getRole().name())
                    .actionType(actionType)
                    .targetRecordId(targetRecordId)
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .source("CHATBOT")
                    .confirmationId(confirmationId)
                    .result(result)
                    .details(details)
                    .timestamp(Instant.now())
                    .build());
        } catch (RuntimeException ex) {
            log.warn("Failed to persist chatbot audit log for action={}", actionType);
        }
    }

    private ChatbotAskResponse textResponse(String message) {
        return ChatbotAskResponse.builder()
                .responseType("TEXT")
                .answer(message)
                .build();
    }

    private boolean startsOrContainsActionVerb(String lower) {
        return matches(lower,
                "approve ", "accept ", "grant ", "allow ",
                "reject ", "decline ", "deny ", "refuse ",
                "apply for ", "apply leave", "submit leave", "request leave", "take leave",
                "apply wfh", "request wfh",
                "register ", "add new employee", "add a new employee", "add the new employee", "add employee",
                "create new employee", "create a new employee", "create employee",
                "onboard ", "hire employee", "new employee form",
                "edit ", "update ", "change ", "modify ");
    }

    private boolean matches(String text, String... terms) {
        for (String t : terms) {
            if (text.contains(t)) return true;
        }
        return false;
    }

    private boolean nameMatches(String employeeName, String lowerQuery) {
        if (employeeName == null || employeeName.isBlank()) return false;
        String lowerName = employeeName.trim().toLowerCase(Locale.ROOT);
        if (lowerQuery.contains(lowerName)) return true;
        String first = lowerName.split("\\s+")[0];
        return first.length() >= 3 && Pattern.compile("\\b" + Pattern.quote(first) + "\\b").matcher(lowerQuery).find();
    }

    private LeaveType parseLeaveType(String lower) {
        if (lower.contains("sick")) return LeaveType.SICK;
        if (lower.contains("casual")) return LeaveType.CASUAL;
        if (lower.contains("earned")) return LeaveType.EARNED;
        if (lower.contains("unpaid")) return LeaveType.UNPAID;
        if (lower.contains("other")) return LeaveType.OTHER;
        return null;
    }

    private LocalDate parseStartDate(String lower) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        Matcher iso = ISO_DATE.matcher(lower);
        if (iso.find()) {
            try {
                return LocalDate.parse(iso.group(1));
            } catch (DateTimeParseException ignored) {
                // fall through
            }
        }
        if (lower.contains("tomorrow")) return today.plusDays(1);
        if (lower.contains("today")) return today;

        Matcher dm = DAY_MONTH.matcher(lower);
        if (dm.find()) {
            int day = Integer.parseInt(dm.group(1));
            Month month = parseMonth(dm.group(2));
            if (month != null && day >= 1 && day <= 31) {
                int year = today.getYear();
                try {
                    return LocalDate.of(year, month, day);
                } catch (RuntimeException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private Month parseMonth(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT).substring(0, 3)) {
            case "jan" -> Month.JANUARY;
            case "feb" -> Month.FEBRUARY;
            case "mar" -> Month.MARCH;
            case "apr" -> Month.APRIL;
            case "may" -> Month.MAY;
            case "jun" -> Month.JUNE;
            case "jul" -> Month.JULY;
            case "aug" -> Month.AUGUST;
            case "sep" -> Month.SEPTEMBER;
            case "oct" -> Month.OCTOBER;
            case "nov" -> Month.NOVEMBER;
            case "dec" -> Month.DECEMBER;
            default -> null;
        };
    }

    private int parseDurationDays(String lower) {
        Matcher m = DURATION_DAYS.matcher(lower);
        if (!m.find()) return 1;
        return switch (m.group(1).toLowerCase(Locale.ROOT)) {
            case "one" -> 1;
            case "two" -> 2;
            case "three" -> 3;
            case "four" -> 4;
            case "five" -> 5;
            case "six" -> 6;
            case "seven" -> 7;
            default -> {
                try {
                    yield Math.max(1, Math.min(30, Integer.parseInt(m.group(1))));
                } catch (NumberFormatException ex) {
                    yield 1;
                }
            }
        };
    }

    private String extractReason(String rawQuery, LeaveType type) {
        Matcher reasonMatcher = Pattern.compile("(?i)\\b(?:because|reason[:\\s]+|for\\s+)(.+)$").matcher(rawQuery.trim());
        if (rawQuery.toLowerCase(Locale.ROOT).contains("because") && reasonMatcher.find()) {
            return reasonMatcher.group(1).trim();
        }
        return type.name().charAt(0) + type.name().substring(1).toLowerCase(Locale.ROOT) + " leave requested via EAMS Assistant";
    }

    private String humanStatus(LeaveStatus status) {
        if (status == null) return "Unknown";
        if ("REJECTED".equals(status.name())) return "Rejected";
        return switch (status) {
            case PENDING_MANAGER -> "Pending Manager Approval";
            case PENDING_HR -> "Pending HR Approval";
            case APPROVED -> "Approved";
            case REJECTED_BY_MANAGER -> "Rejected by Manager";
            case REJECTED_BY_HR -> "Rejected by HR";
            default -> "Unknown";
        };
    }

    private String stringVal(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return null;
        String val = String.valueOf(map.get(key)).trim();
        return val.isBlank() ? null : val;
    }

    private String joinIds(List<String> ids) {
        return ids == null || ids.isEmpty() ? null : String.join(",", ids);
    }
}
