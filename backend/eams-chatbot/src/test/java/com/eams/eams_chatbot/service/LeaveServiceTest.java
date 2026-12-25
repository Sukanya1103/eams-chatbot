package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ApplyLeaveRequest;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class LeaveServiceTest {
    private LeaveRequestRepository leaveRepository;
    private EmployeeRepository employeeRepository;
    private MongoTemplate mongoTemplate;
    private LeaveService service;

    private UserPrincipal employeePrincipal;
    private UserPrincipal managerPrincipal;
    private UserPrincipal otherManagerPrincipal;
    private UserPrincipal hrPrincipal;

    private Employee employee;
    private Employee manager;

    @BeforeEach
    void setUp() {
        leaveRepository = mock(LeaveRequestRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        service = new LeaveService(leaveRepository, employeeRepository, mongoTemplate);

        employeePrincipal = new UserPrincipal(User.builder().id("user-1").email("employee@example.com")
                .role(Role.EMPLOYEE).employeeId("employee-1").active(true).build());
        managerPrincipal = new UserPrincipal(User.builder().id("user-mgr").email("manager@example.com")
                .role(Role.MANAGER).employeeId("mgr-1").active(true).build());
        otherManagerPrincipal = new UserPrincipal(User.builder().id("user-mgr-2").email("other@example.com")
                .role(Role.MANAGER).employeeId("mgr-2").active(true).build());
        hrPrincipal = new UserPrincipal(User.builder().id("user-hr").email("hr@example.com")
                .role(Role.HR).employeeId("hr-1").active(true).build());

        manager = Employee.builder().id("mgr-1").name("Maya Manager").department("Engineering").build();
        employee = Employee.builder().id("employee-1").name("Asha Employee").department("Engineering").managerId("mgr-1").build();
    }

    @Test
    void applyCreatesPendingManagerRequestWithAuditTrail() {
        when(employeeRepository.findById("employee-1")).thenReturn(Optional.of(employee));
        when(employeeRepository.findById("mgr-1")).thenReturn(Optional.of(manager));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> {
            LeaveRequest request = invocation.getArgument(0);
            request.setId("leave-1");
            return request;
        });

        var response = service.apply(request(LocalDate.parse("2026-10-26"), LocalDate.parse("2026-10-27")), employeePrincipal);

        assertEquals("leave-1", response.getLeaveId());
        assertEquals("employee-1", response.getEmployeeId());
        assertEquals("Engineering", response.getDepartment());
        assertEquals("mgr-1", response.getManagerId());
        assertEquals("Maya Manager", response.getManagerName());
        assertEquals(LeaveStatus.PENDING_MANAGER, response.getStatus());
        assertEquals(1, response.getAuditTrail().size());
        assertEquals("SUBMITTED", response.getAuditTrail().getFirst().getAction());
    }

    @Test
    void managerApproveMovesRequestToPendingHrNotApproved() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_MANAGER).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("employee-1")).thenReturn(Optional.of(employee));
        when(employeeRepository.findById("mgr-1")).thenReturn(Optional.of(manager));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(LeaveRequest.class)))
                .thenReturn(LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                        .status(LeaveStatus.PENDING_HR).managerId("mgr-1").managerName("Maya Manager")
                        .managerDecision("APPROVED").managerRemarks("Approved by manager").build());

        var response = service.review("leave-1", true, "Approved by manager", managerPrincipal);

        assertEquals(LeaveStatus.PENDING_HR, response.getStatus());
        assertEquals("APPROVED", response.getManagerDecision());
        assertEquals("Approved by manager", response.getManagerRemarks());
    }

    @Test
    void managerRejectMovesRequestToRejectedByManager() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_MANAGER).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("employee-1")).thenReturn(Optional.of(employee));
        when(employeeRepository.findById("mgr-1")).thenReturn(Optional.of(manager));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(LeaveRequest.class)))
                .thenReturn(LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                        .status(LeaveStatus.REJECTED_BY_MANAGER).managerDecision("REJECTED").build());

        var response = service.review("leave-1", false, "Sprint deadline", managerPrincipal);

        assertEquals(LeaveStatus.REJECTED_BY_MANAGER, response.getStatus());
    }

    @Test
    void hrCannotApprovePendingManagerRequest() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_MANAGER).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review("leave-1", true, "Looks good", hrPrincipal)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(mongoTemplate, never()).findAndModify(any(), any(), any(), eq(LeaveRequest.class));
    }

    @Test
    void hrApprovesPendingHrRequestToApproved() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_HR).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("hr-1")).thenReturn(Optional.of(Employee.builder().id("hr-1").name("HR Admin").build()));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(LeaveRequest.class)))
                .thenReturn(LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                        .status(LeaveStatus.APPROVED).hrApprovedBy("hr@example.com").hrRemarks("Enjoy!").build());

        var response = service.review("leave-1", true, "Enjoy!", hrPrincipal);

        assertEquals(LeaveStatus.APPROVED, response.getStatus());
        assertEquals("hr@example.com", response.getHrApprovedBy());
    }

    @Test
    void hrRejectsPendingHrRequestToRejectedByHr() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_HR).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("hr-1")).thenReturn(Optional.of(Employee.builder().id("hr-1").name("HR Admin").build()));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(LeaveRequest.class)))
                .thenReturn(LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                        .status(LeaveStatus.REJECTED_BY_HR).hrRemarks("Policy conflict").build());

        var response = service.review("leave-1", false, "Policy conflict", hrPrincipal);

        assertEquals(LeaveStatus.REJECTED_BY_HR, response.getStatus());
    }

    @Test
    void unrelatedManagerCannotApproveRequest() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_MANAGER).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("employee-1")).thenReturn(Optional.of(employee));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review("leave-1", true, null, otherManagerPrincipal)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void employeeCannotApproveOwnRequest() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review("leave-1", true, null, employeePrincipal)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void concurrentDuplicateApprovalReturnsConflict() {
        LeaveRequest leave = LeaveRequest.builder().id("leave-1").employeeId("employee-1")
                .status(LeaveStatus.PENDING_HR).build();
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(leave));
        when(employeeRepository.findById("hr-1")).thenReturn(Optional.of(Employee.builder().id("hr-1").name("HR Admin").build()));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(LeaveRequest.class)))
                .thenReturn(null);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review("leave-1", true, null, hrPrincipal)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void rejectsEndDateBeforeStartDateWithoutSaving() {
        ApplyLeaveRequest request = request(LocalDate.parse("2026-10-27"), LocalDate.parse("2026-10-26"));
        assertThrows(ResponseStatusException.class, () -> service.apply(request, employeePrincipal));
        verify(leaveRepository, never()).save(any());
    }

    @Test
    void employeeHistoryQueryUsesPrincipalEmployeeId() {
        when(leaveRepository.findByEmployeeIdOrderBySubmittedAtDesc("employee-1")).thenReturn(List.of());
        service.list(employeePrincipal);
        verify(leaveRepository).findByEmployeeIdOrderBySubmittedAtDesc("employee-1");
        verify(leaveRepository, never()).findAllByOrderBySubmittedAtDesc();
    }

    private ApplyLeaveRequest request(LocalDate start, LocalDate end) {
        ApplyLeaveRequest request = new ApplyLeaveRequest();
        request.setType(LeaveType.CASUAL);
        request.setStartDate(start);
        request.setEndDate(end);
        request.setReason("Family event");
        return request;
    }
}
