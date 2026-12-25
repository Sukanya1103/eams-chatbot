package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ApplyLeaveRequest;
import com.eams.eams_chatbot.dto.response.LeaveResponse;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LeaveService {
    private final LeaveRequestRepository leaveRepository;
    private final EmployeeRepository employeeRepository;
    private final MongoTemplate mongoTemplate;

    public LeaveResponse apply(ApplyLeaveRequest request, UserPrincipal caller) {
        if (caller.getRole() != Role.EMPLOYEE || caller.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only employees can submit leave requests");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be on or after start date");
        }
        Employee employee = employeeRepository.findById(caller.getEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found"));

        String managerId = employee.getManagerId();
        String managerName = null;
        if (managerId != null && !managerId.isBlank()) {
            managerName = employeeRepository.findById(managerId)
                    .map(Employee::getName)
                    .orElse(null);
        }

        Instant now = Instant.now();
        LeaveRequest.AuditEntry submittedEntry = LeaveRequest.AuditEntry.builder()
                .action("SUBMITTED")
                .fromStatus(null)
                .toStatus(LeaveStatus.PENDING_MANAGER.name())
                .actorId(caller.getId())
                .actorEmail(caller.getEmail())
                .actorName(employee.getName())
                .actorRole(caller.getRole().name())
                .remarks(request.getReason().trim())
                .timestamp(now)
                .build();

        LeaveRequest saved = leaveRepository.save(LeaveRequest.builder()
                .employeeId(employee.getId())
                .employeeName(employee.getName())
                .department(employee.getDepartment())
                .type(request.getType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .reason(request.getReason().trim())
                .halfDay(request.isHalfDay())
                .status(LeaveStatus.PENDING_MANAGER)
                .submittedAt(now)
                .managerId(managerId)
                .managerName(managerName)
                .auditTrail(new ArrayList<>(List.of(submittedEntry)))
                .build());
        return LeaveResponse.from(saved);
    }

    public List<LeaveResponse> list(UserPrincipal caller) {
        List<LeaveRequest> requests;
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.HR) {
            requests = leaveRepository.findAllByOrderBySubmittedAtDesc();
        } else if (caller.getRole() == Role.MANAGER && caller.getEmployeeId() != null) {
            Employee manager = employeeRepository.findById(caller.getEmployeeId()).orElse(null);
            String mgrDept = manager != null ? EmployeeService.normalizeDept(manager.getDepartment()) : "";
            var teamIds = employeeRepository.findAll().stream()
                    .filter(emp -> !emp.getId().equals(caller.getEmployeeId()))
                    .filter(emp -> caller.getEmployeeId().equals(emp.getManagerId())
                            || ((emp.getManagerId() == null || emp.getManagerId().isBlank())
                                && !mgrDept.isBlank()
                                && EmployeeService.departmentsMatch(mgrDept, emp.getDepartment())))
                    .map(Employee::getId)
                    .toList();
            requests = leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(r -> teamIds.contains(r.getEmployeeId()))
                    .toList();
        } else if (caller.getRole() == Role.EMPLOYEE && caller.getEmployeeId() != null) {
            requests = leaveRepository.findByEmployeeIdOrderBySubmittedAtDesc(caller.getEmployeeId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to view leave requests");
        }
        return requests.stream().map(LeaveResponse::from).toList();
    }

    public LeaveResponse review(String id, boolean approve, UserPrincipal caller) {
        return review(id, approve, null, caller);
    }

    public LeaveResponse review(String id, boolean approve, String rawRemarks, UserPrincipal caller) {
        if (caller == null || (caller.getRole() != Role.ADMIN && caller.getRole() != Role.HR && caller.getRole() != Role.MANAGER)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only managers, HR, or admins can review leave requests");
        }

        LeaveRequest leave = leaveRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found"));

        if (caller.getEmployeeId() != null && Objects.equals(caller.getEmployeeId(), leave.getEmployeeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot approve or reject your own leave request");
        }

        String remarks = (rawRemarks == null || rawRemarks.isBlank()) ? null : rawRemarks.trim();
        LeaveStatus currentStatus = leave.getStatus();
        Instant now = Instant.now();

        if (caller.getRole() == Role.MANAGER) {
            return processManagerReview(leave, currentStatus, approve, remarks, caller, now);
        }
        return processHrReview(leave, currentStatus, approve, remarks, caller, now);
    }

    private LeaveResponse processManagerReview(
            LeaveRequest leave,
            LeaveStatus currentStatus,
            boolean approve,
            String remarks,
            UserPrincipal caller,
            Instant now
    ) {
        if (caller.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Manager employee profile is required to review leave requests");
        }
        Employee employee = employeeRepository.findById(leave.getEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found"));

        if (!caller.getEmployeeId().equals(employee.getManagerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can review only your direct reports' leave requests");
        }

        if (!currentStatus.isAwaitingManager()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This leave request is not awaiting manager approval (current status: " + currentStatus + ")"
            );
        }

        String managerName = employeeRepository.findById(caller.getEmployeeId())
                .map(Employee::getName)
                .orElse(caller.getEmail());

        LeaveStatus nextStatus = approve ? LeaveStatus.PENDING_HR : LeaveStatus.REJECTED_BY_MANAGER;
        LeaveRequest.AuditEntry audit = LeaveRequest.AuditEntry.builder()
                .action(approve ? "MANAGER_APPROVED" : "MANAGER_REJECTED")
                .fromStatus(currentStatus.name())
                .toStatus(nextStatus.name())
                .actorId(caller.getId())
                .actorEmail(caller.getEmail())
                .actorName(managerName)
                .actorRole(caller.getRole().name())
                .remarks(remarks)
                .timestamp(now)
                .build();

        Update update = new Update()
                .set("status", nextStatus)
                .set("managerId", caller.getEmployeeId())
                .set("managerName", managerName)
                .set("managerDecision", approve ? "APPROVED" : "REJECTED")
                .set("managerRemarks", remarks)
                .set("reviewerComments", remarks)
                .push("auditTrail", audit);

        if (approve) {
            update.set("managerApprovedAt", now);
        } else {
            update.set("managerRejectedAt", now);
        }

        return executeAtomicTransition(leave.getId(), currentStatus, update);
    }

    private LeaveResponse processHrReview(
            LeaveRequest leave,
            LeaveStatus currentStatus,
            boolean approve,
            String remarks,
            UserPrincipal caller,
            Instant now
    ) {
        if (currentStatus == LeaveStatus.PENDING_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "HR cannot process this request until the assigned manager approves it"
            );
        }
        if (currentStatus != LeaveStatus.PENDING_HR) {
            if (currentStatus == LeaveStatus.PENDING) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Legacy pending leave request must be approved by the manager first"
                );
            }
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This leave request has already been processed (current status: " + currentStatus + ")"
            );
        }

        String actorName = caller.getEmployeeId() != null
                ? employeeRepository.findById(caller.getEmployeeId()).map(Employee::getName).orElse(caller.getEmail())
                : caller.getEmail();

        LeaveStatus nextStatus = approve ? LeaveStatus.APPROVED : LeaveStatus.REJECTED_BY_HR;
        LeaveRequest.AuditEntry audit = LeaveRequest.AuditEntry.builder()
                .action(approve ? "HR_APPROVED" : "HR_REJECTED")
                .fromStatus(currentStatus.name())
                .toStatus(nextStatus.name())
                .actorId(caller.getId())
                .actorEmail(caller.getEmail())
                .actorName(actorName)
                .actorRole(caller.getRole().name())
                .remarks(remarks)
                .timestamp(now)
                .build();

        Update update = new Update()
                .set("status", nextStatus)
                .set("hrApprovedBy", caller.getEmail())
                .set("hrApprovedById", caller.getId())
                .set("hrRemarks", remarks)
                .set("approvedBy", caller.getEmail())
                .set("reviewerComments", remarks)
                .push("auditTrail", audit);

        if (approve) {
            update.set("hrApprovedAt", now);
        } else {
            update.set("hrRejectedAt", now);
        }

        return executeAtomicTransition(leave.getId(), currentStatus, update);
    }

    private LeaveResponse executeAtomicTransition(String id, LeaveStatus expectedStatus, Update update) {
        Query query = Query.query(Criteria.where("_id").is(id).and("status").is(expectedStatus));
        LeaveRequest updated = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                LeaveRequest.class
        );
        if (updated == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This leave request was already processed by another reviewer. Please refresh and try again."
            );
        }
        return LeaveResponse.from(updated);
    }
}
