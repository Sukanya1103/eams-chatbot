package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.response.LeaveResponse;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.ChatbotActionConfirmation;
import com.eams.eams_chatbot.model.ChatbotAuditLog;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.ChatbotActionConfirmationRepository;
import com.eams.eams_chatbot.repository.ChatbotAuditLogRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ChatbotActionServiceTest {

    private ChatbotActionConfirmationRepository confirmationRepository;
    private ChatbotAuditLogRepository auditLogRepository;
    private LeaveRequestRepository leaveRepository;
    private WorkFromHomeRequestRepository wfhRepository;
    private EmployeeRepository employeeRepository;
    private LeaveService leaveService;
    private WorkFromHomeService wfhService;
    private MongoTemplate mongoTemplate;
    private ChatbotActionService service;

    private UserPrincipal employee;
    private UserPrincipal manager;
    private UserPrincipal hr;

    @BeforeEach
    void setUp() {
        confirmationRepository = mock(ChatbotActionConfirmationRepository.class);
        auditLogRepository = mock(ChatbotAuditLogRepository.class);
        leaveRepository = mock(LeaveRequestRepository.class);
        wfhRepository = mock(WorkFromHomeRequestRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        leaveService = mock(LeaveService.class);
        wfhService = mock(WorkFromHomeService.class);
        mongoTemplate = mock(MongoTemplate.class);

        service = new ChatbotActionService(
                confirmationRepository, auditLogRepository, leaveRepository,
                wfhRepository, employeeRepository, mock(UserRepository.class),
                leaveService, wfhService, mongoTemplate
        );

        employee = new UserPrincipal(User.builder().id("u-emp").email("emp@eams.com")
                .role(Role.EMPLOYEE).employeeId("emp-1").active(true).build());
        manager = new UserPrincipal(User.builder().id("u-mgr").email("mgr@eams.com")
                .role(Role.MANAGER).employeeId("mgr-1").active(true).build());
        hr = new UserPrincipal(User.builder().id("u-hr").email("hr@eams.com")
                .role(Role.HR).employeeId("hr-1").active(true).build());
    }

    @Test
    void employeeCannotApproveLeave() {
        var res = service.tryProposeAction(employee, "Approve Rahul's leave request");
        assertTrue(res.isPresent());
        assertEquals("TEXT", res.get().getResponseType());
        assertNull(res.get().getPendingAction());
        assertTrue(res.get().getAnswer().toLowerCase().contains("don't have permission"));
    }

    @Test
    void managerApprovalProposalRequiresConfirmation() {
        when(employeeRepository.findByManagerId("mgr-1")).thenReturn(List.of(
                Employee.builder().id("emp-rahul").name("Rahul Sharma").department("Engineering").managerId("mgr-1").build()
        ));
        when(leaveRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(List.of(
                LeaveRequest.builder().id("leave-1").employeeId("emp-rahul").employeeName("Rahul Sharma")
                        .department("Engineering").type(LeaveType.CASUAL)
                        .startDate(LocalDate.of(2026, 12, 28)).endDate(LocalDate.of(2026, 12, 29))
                        .status(LeaveStatus.PENDING_MANAGER).build()
        ));
        when(confirmationRepository.save(any(ChatbotActionConfirmation.class))).thenAnswer(inv -> {
            ChatbotActionConfirmation c = inv.getArgument(0);
            c.setId("conf-1");
            return c;
        });

        var res = service.tryProposeAction(manager, "Approve Rahul's leave request for 28 December");
        assertTrue(res.isPresent());
        assertEquals("ACTION_CONFIRMATION", res.get().getResponseType());
        assertNotNull(res.get().getPendingAction());
        assertEquals("APPROVE_MANAGER_LEAVE", res.get().getPendingAction().getActionType());
        assertEquals("Pending HR Approval", res.get().getPendingAction().getDetails().get("Next Status"));
    }

    @Test
    void hrCannotBypassPendingManagerLeave() {
        when(leaveRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(List.of(
                LeaveRequest.builder().id("leave-1").employeeId("emp-rahul").employeeName("Rahul Sharma")
                        .type(LeaveType.CASUAL).startDate(LocalDate.of(2026, 12, 28)).endDate(LocalDate.of(2026, 12, 28))
                        .status(LeaveStatus.PENDING_MANAGER).build()
        ));

        var res = service.tryProposeAction(hr, "Approve Rahul's leave");
        assertTrue(res.isPresent());
        assertEquals("TEXT", res.get().getResponseType());
        assertTrue(res.get().getAnswer().contains("Pending Manager Approval"));
        verify(confirmationRepository, never()).save(any());
    }

    @Test
    void hrBulkApprovalRequiresExplicitConfirmation() {
        when(leaveRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(List.of(
                LeaveRequest.builder().id("l-1").employeeName("Rahul Sharma").type(LeaveType.CASUAL)
                        .startDate(LocalDate.of(2026, 12, 28)).endDate(LocalDate.of(2026, 12, 28))
                        .status(LeaveStatus.PENDING_HR).build(),
                LeaveRequest.builder().id("l-2").employeeName("Priya Verma").type(LeaveType.SICK)
                        .startDate(LocalDate.of(2026, 12, 29)).endDate(LocalDate.of(2026, 12, 29))
                        .status(LeaveStatus.PENDING_HR).build()
        ));
        when(confirmationRepository.save(any(ChatbotActionConfirmation.class))).thenAnswer(inv -> {
            ChatbotActionConfirmation c = inv.getArgument(0);
            c.setId("conf-bulk");
            return c;
        });

        var res = service.tryProposeAction(hr, "Approve all leave requests pending HR approval");
        assertTrue(res.isPresent());
        assertEquals("ACTION_CONFIRMATION", res.get().getResponseType());
        assertEquals("APPROVE_ALL_PENDING_HR_LEAVES", res.get().getPendingAction().getActionType());
        assertEquals("2", res.get().getPendingAction().getDetails().get("Requests Count"));
    }

    @Test
    void employeeIsAnswerOnlyAndCannotApplyLeaveViaChatbot() {
        var res = service.tryProposeAction(employee, "Apply for two days of casual leave from 29 December");
        assertTrue(res.isPresent());
        assertEquals("TEXT", res.get().getResponseType());
        assertNull(res.get().getPendingAction());
        assertTrue(res.get().getAnswer().toLowerCase().contains("answer-only"));
        verify(confirmationRepository, never()).save(any());
    }

    @Test
    void confirmReplaysAreRejected() {
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(ChatbotActionConfirmation.class)))
                .thenReturn(null);
        when(confirmationRepository.findById("conf-1")).thenReturn(Optional.of(
                ChatbotActionConfirmation.builder().id("conf-1").userId("u-mgr").status("EXECUTED")
                        .expiresAt(Instant.now().plusSeconds(300)).build()
        ));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.confirmAction("conf-1", null, manager)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void confirmManagerApprovalDelegatesToLeaveServiceAndAudits() {
        ChatbotActionConfirmation claimed = ChatbotActionConfirmation.builder()
                .id("conf-1").userId("u-mgr").actionType("APPROVE_MANAGER_LEAVE")
                .targetIds(List.of("leave-1")).status("EXECUTED").build();
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(ChatbotActionConfirmation.class)))
                .thenReturn(claimed);
        when(leaveRepository.findById("leave-1")).thenReturn(Optional.of(
                LeaveRequest.builder().id("leave-1").status(LeaveStatus.PENDING_MANAGER).build()
        ));
        when(leaveService.review("leave-1", true, "Looks fine", manager)).thenReturn(
                LeaveResponse.builder().leaveId("leave-1").employeeName("Rahul Sharma").status(LeaveStatus.PENDING_HR).build()
        );

        var result = service.confirmAction("conf-1", "Looks fine", manager);

        assertEquals("ACTION_RESULT", result.getResponseType());
        assertTrue(result.getAnswer().contains("forwarded to HR"));
        verify(auditLogRepository).save(any(ChatbotAuditLog.class));
    }
}
