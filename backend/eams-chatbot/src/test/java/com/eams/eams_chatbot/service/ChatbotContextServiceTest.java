package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ChatbotAskRequest.ChatHistoryMessage;
import com.eams.eams_chatbot.enums.AttendanceStatus;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.AttendanceRecord;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.AttendanceRecordRepository;
import com.eams.eams_chatbot.repository.CompensationRequestRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.HrRecordRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotContextServiceTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserRepository userRepository;
    @Mock private AttendanceRecordRepository attendanceRepository;
    @Mock private LeaveRequestRepository leaveRepository;
    @Mock private WorkFromHomeRequestRepository wfhRepository;
    @Mock private CompensationRequestRepository compensationRepository;
    @Mock private HrRecordRepository hrRecordRepository;

    @InjectMocks private ChatbotContextService contextService;

    private Employee alice;
    private Employee bob;
    private Employee charlie;
    private Employee manager;

    @BeforeEach
    void setUp() {
        manager = Employee.builder().id("mgr-1").userId("u-mgr").name("Maya Manager").department("Engineering").build();
        alice = Employee.builder().id("emp-1").userId("u-1").name("Alice Dev").department("Engineering").managerId("mgr-1").build();
        bob = Employee.builder().id("emp-2").userId("u-2").name("Bob Dev").department("Engineering").managerId("mgr-1").build();
        charlie = Employee.builder().id("emp-3").userId("u-3").name("Charlie Sales").department("Sales").managerId("mgr-2").build();

        lenient().when(userRepository.findAll()).thenReturn(List.of(
                User.builder().id("u-mgr").employeeId("mgr-1").role(Role.MANAGER).active(true).build(),
                User.builder().id("u-1").employeeId("emp-1").role(Role.EMPLOYEE).active(true).build(),
                User.builder().id("u-2").employeeId("emp-2").role(Role.EMPLOYEE).active(true).build(),
                User.builder().id("u-3").employeeId("emp-3").role(Role.EMPLOYEE).active(true).build()
        ));
        lenient().when(attendanceRepository.findAllByOrderByDateDesc()).thenReturn(List.of(
                AttendanceRecord.builder().employeeId("emp-1").employeeName("Alice Dev").date(TODAY).status(AttendanceStatus.PRESENT).checkIn(Instant.now()).build(),
                AttendanceRecord.builder().employeeId("emp-3").employeeName("Charlie Sales").date(TODAY).status(AttendanceStatus.PRESENT).checkIn(Instant.now()).build()
        ));
        lenient().when(leaveRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(List.of(
                LeaveRequest.builder().employeeId("emp-2").employeeName("Bob Dev").type(LeaveType.SICK).startDate(TODAY).endDate(TODAY).status(LeaveStatus.PENDING_MANAGER).reason("Fever").build(),
                LeaveRequest.builder().employeeId("emp-3").employeeName("Charlie Sales").type(LeaveType.CASUAL).startDate(TODAY).endDate(TODAY).status(LeaveStatus.APPROVED).reason("Trip").build()
        ));
        lenient().when(wfhRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(List.of());
        lenient().when(hrRecordRepository.findByKindOrderByUpdatedAtDesc(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
    }

    @Test
    void employeeSeesOnlyOwnRecordsAndNeverOtherEmployees() {
        UserPrincipal caller = new UserPrincipal(User.builder()
                .id("u-1").email("alice@eams.com").role(Role.EMPLOYEE).employeeId("emp-1").active(true).build());
        when(employeeRepository.findById("emp-1")).thenReturn(Optional.of(alice));
        when(attendanceRepository.findByEmployeeIdOrderByDateDesc("emp-1")).thenReturn(List.of(
                AttendanceRecord.builder().employeeId("emp-1").employeeName("Alice Dev").date(TODAY).status(AttendanceStatus.PRESENT).build()
        ));
        when(leaveRepository.findByEmployeeIdOrderBySubmittedAtDesc("emp-1")).thenReturn(List.of());

        String ctx = contextService.buildAuthorizedContext(caller, "Show me Bob Dev and Charlie Sales attendance and leaves", List.of());

        assertTrue(ctx.contains("Alice Dev"));
        assertFalse(ctx.contains("Bob Dev"));
        assertFalse(ctx.contains("Charlie Sales"));
        assertTrue(ctx.contains("Personal records ONLY"));
    }

    @Test
    void managerSeesOnlyDirectReports() {
        UserPrincipal caller = new UserPrincipal(User.builder()
                .id("u-mgr").email("maya@eams.com").role(Role.MANAGER).employeeId("mgr-1").active(true).build());
        when(employeeRepository.findById("mgr-1")).thenReturn(Optional.of(manager));
        when(employeeRepository.findByManagerId("mgr-1")).thenReturn(List.of(alice, bob));

        String ctx = contextService.buildAuthorizedContext(caller, "Who from my team is absent or on leave today?", List.of());

        assertTrue(ctx.contains("Alice Dev"));
        assertTrue(ctx.contains("Bob Dev"));
        assertFalse(ctx.contains("Charlie Sales"));
    }

    @Test
    void adminSeesOrganizationWideData() {
        UserPrincipal caller = new UserPrincipal(User.builder()
                .id("u-admin").email("admin@eams.com").role(Role.ADMIN).active(true).build());
        when(employeeRepository.findAll()).thenReturn(List.of(manager, alice, bob, charlie));

        String ctx = contextService.buildAuthorizedContext(caller, "Show total employees by department and who is absent today", List.of());

        assertTrue(ctx.contains("Total: 4"));
        assertTrue(ctx.contains("Engineering: 3"));
        assertTrue(ctx.contains("Sales: 1"));
        assertTrue(ctx.contains("Bob Dev"));
        assertTrue(ctx.contains("Charlie Sales"));
    }

    @Test
    void salaryQuestionExplicitlyReportsModuleNotImplemented() {
        UserPrincipal caller = new UserPrincipal(User.builder()
                .id("u-1").email("alice@eams.com").role(Role.EMPLOYEE).employeeId("emp-1").active(true).build());
        when(employeeRepository.findById("emp-1")).thenReturn(Optional.of(alice));

        String ctx = contextService.buildAuthorizedContext(caller, "What is my salary this month?", List.of());

        assertTrue(ctx.contains("NOT IMPLEMENTED"));
    }

    @Test
    void followUpQuestionUsesYesterdayAndPreviousIntent() {
        UserPrincipal caller = new UserPrincipal(User.builder()
                .id("u-admin").email("admin@eams.com").role(Role.ADMIN).active(true).build());
        when(employeeRepository.findAll()).thenReturn(List.of(alice, bob));
        List<ChatHistoryMessage> history = List.of(
                new ChatHistoryMessage("user", "Who is absent today?"),
                new ChatHistoryMessage("assistant", "Bob Dev is absent today.")
        );

        String ctx = contextService.buildAuthorizedContext(caller, "What about yesterday?", history);

        assertTrue(ctx.contains("yesterday"));
        assertTrue(ctx.contains(TODAY.minusDays(1).toString()));
        assertTrue(ctx.contains("[Attendance:"));
    }
}
