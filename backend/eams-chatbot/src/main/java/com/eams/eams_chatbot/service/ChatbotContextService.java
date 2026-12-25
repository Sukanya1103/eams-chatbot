package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.ChatbotAskRequest.ChatHistoryMessage;
import com.eams.eams_chatbot.enums.AttendanceStatus;
import com.eams.eams_chatbot.enums.CompensationStatus;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.AttendanceRecord;
import com.eams.eams_chatbot.model.CompensationRequest;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.HrRecord;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.model.WorkFromHomeRequest;
import com.eams.eams_chatbot.repository.AttendanceRecordRepository;
import com.eams.eams_chatbot.repository.CompensationRequestRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.HrRecordRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import com.eams.eams_chatbot.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotContextService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm").withZone(BUSINESS_ZONE);
    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(20\\d{2}-\\d{2}-\\d{2})\\b");
    private static final int MAX_LIST_ITEMS = 40;

    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final LeaveRequestRepository leaveRepository;
    private final WorkFromHomeRequestRepository wfhRepository;
    private final CompensationRequestRepository compensationRepository;
    private final HrRecordRepository hrRecordRepository;

    public String buildAuthorizedContext(UserPrincipal caller, String question, List<ChatHistoryMessage> history) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        String combinedText = combineForIntent(question, history);
        DateRange dateRange = resolveDateRange(question.toLowerCase(Locale.ROOT), today);
        if (dateRange == null) {
            dateRange = resolveDateRange(combinedText, today);
        }
        if (dateRange == null) {
            dateRange = new DateRange("today", today, today);
        }

        boolean includeLeaveBalances = matches(combinedText, "balance", "remaining", "left");
        boolean includeAttendance = matches(combinedText, "attend", "present", "absent", "check-in", "check in", "checkin", "check-out", "check out", "checkout", "late", "working", "hours", "half day", "half-day", "today", "yesterday", "week", "month", "trend");
        boolean includeLeaves = matches(combinedText, "leave", "absent", "pending", "approved", "rejected", "sick", "casual", "earned", "unpaid", "balance", "time off", "vacation", "day off", "awaiting", "decision");
        boolean includeWfh = matches(combinedText, "wfh", "work from home", "work-from-home", "remote");
        boolean includeCompOff = matches(combinedText, "comp-off", "comp off", "compoff", "compensation", "weekend work", "holiday work");
        boolean includeSalary = matches(combinedText, "salary", "payroll", "pay", "payslip", "ctc", "wage", "compensation package");
        boolean includeOvertime = matches(combinedText, "overtime", "ot ");
        boolean includeActivities = matches(combinedText, "activit", "timesheet", "daily task", "progress");
        boolean includePerformance = matches(combinedText, "performance", "review", "rating", "kpi", "score", "appraisal", "training");
        boolean includeDocuments = matches(combinedText, "document", "letter", "offer letter", "experience letter");
        boolean includeRecruitment = matches(combinedText, "recruit", "job", "hiring", "opening", "vacancy", "applicant");
        boolean includePublicInfo = matches(combinedText, "holiday", "policy", "policies", "rule", "announcement", "notice", "news");

        // Broad overview / dashboard / unspecified questions pull a compact multi-module snapshot.
        boolean asksBroadOverview = matches(combinedText, "overview", "summary", "everything", "all data", "dashboard", "full report", "company status", "how is my team", "how are my", "what's going on", "whats going on");
        boolean asksForEmployeeDirectory = matches(combinedText, "headcount", "how many employee", "total employee", "active employee", "inactive employee", "directory", "list of employee", "show employees", "show all employees", "team member", "my team", "working under", "direct report", "designation", "joining", "by department", "employee distribution", "number of employee", "employees in");
        boolean specificNonEmployeeModule = includeLeaves || includeWfh || includeCompOff || includeOvertime || includeActivities || includePerformance || includeSalary || includeDocuments || includeRecruitment;
        boolean includeEmployees = asksForEmployeeDirectory || asksBroadOverview
                || (!specificNonEmployeeModule && matches(combinedText, "employee", "staff", "active", "inactive", "department", "team", "report", "who", "count", "total", "member", "manager"));

        if (asksBroadOverview) {
            includeEmployees = true;
            includeAttendance = true;
            includeLeaves = true;
            includeWfh = true;
            includeCompOff = true;
            includePerformance = true;
            includePublicInfo = true;
        }

        // Fallback if question is broad/ambiguous: include a concise summary of core modules.
        boolean anySpecific = includeEmployees || includeAttendance || includeLeaves || includeWfh
                || includeCompOff || includeSalary || includeOvertime || includeActivities
                || includePerformance || includeDocuments || includeRecruitment || includePublicInfo;
        if (!anySpecific) {
            includeEmployees = true;
            includeAttendance = true;
            includeLeaves = true;
            includeWfh = true;
            includePerformance = true;
        }

        StringBuilder ctx = new StringBuilder();
        ctx.append("Current Date (Asia/Kolkata): ").append(today).append('\n');
        ctx.append("Caller Role: ").append(caller.getRole().name()).append('\n');
        ctx.append("Caller Email: ").append(caller.getEmail()).append('\n');
        ctx.append("Date Focus: ").append(dateRange.label()).append(" (").append(dateRange.start()).append(" to ").append(dateRange.end()).append(")\n");

        Employee callerEmployee = caller.getEmployeeId() != null
                ? employeeRepository.findById(caller.getEmployeeId()).orElse(null)
                : null;
        if (callerEmployee != null) {
            ctx.append("Caller Profile: id=").append(callerEmployee.getId())
                    .append(", name=").append(safe(callerEmployee.getName()))
                    .append(", dept=").append(safe(callerEmployee.getDepartment()))
                    .append(", designation=").append(safe(callerEmployee.getDesignation()))
                    .append('\n');
        }

        Role role = caller.getRole();
        ctx.append("Access Scope: ");
        switch (role) {
            case ADMIN -> ctx.append("Organization-wide (Admin)\n");
            case HR -> ctx.append("Organization-wide authorized HR data (HR)\n");
            case MANAGER -> ctx.append("Direct reports only (Manager) + own profile + public org info\n");
            case EMPLOYEE -> ctx.append("Personal records ONLY (Employee) + public org info. Strictly NO other employee's data.\n");
        }

        // Resolve the authorized employee universe ONCE per request.
        List<Employee> scopedEmployees = resolveScopedEmployees(caller, callerEmployee);
        Set<String> allowedEmployeeIds = scopedEmployees.stream().map(Employee::getId).collect(Collectors.toSet());
        if (callerEmployee != null && role == Role.MANAGER) {
            // Managers can see their own basic info too if asked.
            allowedEmployeeIds.add(callerEmployee.getId());
        }

        Map<String, Boolean> activeByEmployeeId = (includeEmployees || includeAttendance)
                ? loadActiveStatusMap(scopedEmployees)
                : Map.of();
        Map<String, String> deptFilterHint = extractDepartmentFilter(question.toLowerCase(Locale.ROOT), scopedEmployees);
        if (deptFilterHint.isEmpty()) {
            deptFilterHint = extractDepartmentFilter(combinedText, scopedEmployees);
        }
        if (!deptFilterHint.isEmpty()) {
            ctx.append("Matched Department Filter Mentioned: ").append(String.join(", ", deptFilterHint.keySet())).append('\n');
        }

        if (includeSalary) {
            ctx.append("\n[Salary Management]\n");
            ctx.append("Status: NOT IMPLEMENTED in backend database. No salary/payroll collection exists in MongoDB. Do NOT invent salary figures.\n");
        }

        if (role == Role.EMPLOYEE && callerEmployee == null) {
            ctx.append("\n[Notice]\nNo linked employee profile was found for this account.\n");
            if (includePublicInfo) {
                appendPublicHrRecords(ctx, includePublicInfo);
            }
            return ctx.toString();
        }

        if (role == Role.MANAGER && scopedEmployees.isEmpty() && (includeEmployees || includeAttendance || includeLeaves || includeWfh || includeActivities)) {
            ctx.append("\n[Team]\nNo direct reports are currently assigned to this manager.\n");
        }

        if (includeEmployees) {
            appendEmployeesSection(ctx, role, scopedEmployees, activeByEmployeeId);
        }
        if (includeAttendance) {
            appendAttendanceSection(ctx, role, callerEmployee, scopedEmployees, allowedEmployeeIds, activeByEmployeeId, dateRange);
        }
        if (includeLeaves) {
            appendLeavesSection(ctx, role, callerEmployee, allowedEmployeeIds, dateRange, combinedText, deptFilterHint);
        }
        if (includeWfh) {
            appendWfhSection(ctx, role, callerEmployee, allowedEmployeeIds, dateRange);
        }
        if (includeCompOff) {
            appendCompensationSection(ctx, role, callerEmployee, allowedEmployeeIds);
        }
        if (includeLeaveBalances) {
            appendScopedHrRecords(ctx, "leave-balances", "Leave Balances", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includeCompOff) {
            appendScopedHrRecords(ctx, "compoff-balances", "Comp-Off Balances", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includeOvertime) {
            appendScopedHrRecords(ctx, "overtime-requests", "Overtime Requests", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includeActivities) {
            appendScopedHrRecords(ctx, "activities", "Daily Activities", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
            appendScopedHrRecords(ctx, "timesheets", "Timesheets", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includePerformance) {
            appendScopedHrRecords(ctx, "performance", "Employee Performance Records", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint,
                    List.of("employee-performance"));
            appendScopedHrRecords(ctx, "performance-reports", "Department Performance Reports", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint,
                    List.of("department-performance"));
        }
        if (includeDocuments) {
            appendScopedHrRecords(ctx, "documents", "Employee Documents", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includeRecruitment && (role == Role.ADMIN || role == Role.HR)) {
            appendScopedHrRecords(ctx, "jobs", "Open Job Listings / Recruitment", role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilterHint);
        }
        if (includePublicInfo) {
            appendPublicHrRecords(ctx, true);
        }

        return ctx.toString();
    }

    private List<Employee> resolveScopedEmployees(UserPrincipal caller, Employee callerEmployee) {
        return switch (caller.getRole()) {
            case ADMIN, HR -> employeeRepository.findAll();
            case MANAGER -> {
                if (caller.getEmployeeId() == null) yield List.of();
                String mgrDept = callerEmployee != null ? EmployeeService.normalizeDept(callerEmployee.getDepartment()) : "";
                yield employeeRepository.findAll().stream()
                        .filter(emp -> !emp.getId().equals(caller.getEmployeeId()))
                        .filter(emp -> caller.getEmployeeId().equals(emp.getManagerId())
                                || ((emp.getManagerId() == null || emp.getManagerId().isBlank())
                                    && !mgrDept.isBlank()
                                    && EmployeeService.departmentsMatch(mgrDept, emp.getDepartment())))
                        .toList();
            }
            case EMPLOYEE -> callerEmployee == null ? List.of() : List.of(callerEmployee);
        };
    }

    private Map<String, Boolean> loadActiveStatusMap(List<Employee> employees) {
        Map<String, Boolean> map = new HashMap<>();
        if (employees.isEmpty()) return map;
        Map<String, User> usersByEmployeeId = new HashMap<>();
        for (User user : userRepository.findAll()) {
            if (user.getEmployeeId() != null) {
                usersByEmployeeId.put(user.getEmployeeId(), user);
            }
        }
        for (Employee emp : employees) {
            User user = usersByEmployeeId.get(emp.getId());
            map.put(emp.getId(), user != null ? user.isActive() : emp.getUserId() != null);
        }
        return map;
    }

    private void appendEmployeesSection(StringBuilder ctx, Role role, List<Employee> employees, Map<String, Boolean> activeMap) {
        ctx.append("\n[Employees]\n");
        if (role == Role.EMPLOYEE) {
            if (employees.isEmpty()) {
                ctx.append("No employee profile found.\n");
                return;
            }
            Employee me = employees.getFirst();
            ctx.append("id=").append(me.getId())
                    .append(" | name=").append(safe(me.getName()))
                    .append(" | dept=").append(safe(me.getDepartment()))
                    .append(" | designation=").append(safe(me.getDesignation()))
                    .append(" | joined=").append(me.getDateOfJoining())
                    .append('\n');
            return;
        }

        long activeCount = employees.stream().filter(e -> activeMap.getOrDefault(e.getId(), false)).count();
        long inactiveCount = employees.size() - activeCount;
        ctx.append("Total: ").append(employees.size())
                .append(" | Active: ").append(activeCount)
                .append(" | Inactive: ").append(inactiveCount).append('\n');

        Map<String, Long> byDept = employees.stream()
                .filter(e -> e.getDepartment() != null && !e.getDepartment().isBlank())
                .collect(Collectors.groupingBy(Employee::getDepartment, Collectors.counting()));
        if (!byDept.isEmpty()) {
            String deptSummary = byDept.entrySet().stream()
                    .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                    .map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining(", "));
            ctx.append("By Department: ").append(deptSummary).append('\n');
        }

        employees.stream().limit(MAX_LIST_ITEMS).forEach(emp ->
                ctx.append("- ").append(safe(emp.getName()))
                        .append(" (id=").append(emp.getId())
                        .append(", dept=").append(safe(emp.getDepartment()))
                        .append(", role=").append(safe(emp.getDesignation()))
                        .append(", active=").append(activeMap.getOrDefault(emp.getId(), false))
                        .append(")\n")
        );
        if (employees.size() > MAX_LIST_ITEMS) {
            ctx.append("... and ").append(employees.size() - MAX_LIST_ITEMS).append(" more.\n");
        }
    }

    private void appendAttendanceSection(
            StringBuilder ctx,
            Role role,
            Employee callerEmployee,
            List<Employee> scopedEmployees,
            Set<String> allowedEmployeeIds,
            Map<String, Boolean> activeMap,
            DateRange range
    ) {
        ctx.append("\n[Attendance: ").append(range.start()).append(" to ").append(range.end()).append("]\n");

        List<AttendanceRecord> records;
        if (role == Role.EMPLOYEE) {
            records = callerEmployee == null ? List.of() : attendanceRepository.findByEmployeeIdOrderByDateDesc(callerEmployee.getId());
        } else {
            records = attendanceRepository.findAllByOrderByDateDesc().stream()
                    .filter(r -> allowedEmployeeIds.contains(r.getEmployeeId()))
                    .toList();
        }

        List<AttendanceRecord> inRange = records.stream()
                .filter(r -> r.getDate() != null && !r.getDate().isBefore(range.start()) && !r.getDate().isAfter(range.end()))
                .toList();

        if (role != Role.EMPLOYEE && range.start().equals(range.end())) {
            // Provide explicit present/on-leave/WFH/absent breakdown for single-day queries.
            LocalDate day = range.start();
            Set<String> presentIds = inRange.stream()
                    .filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.HALF_DAY)
                    .map(AttendanceRecord::getEmployeeId)
                    .collect(Collectors.toSet());
            Set<String> wfhAttendanceIds = inRange.stream()
                    .filter(r -> r.getStatus() == AttendanceStatus.WFH)
                    .map(AttendanceRecord::getEmployeeId)
                    .collect(Collectors.toSet());
            Set<String> onLeaveIds = leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(l -> allowedEmployeeIds.contains(l.getEmployeeId()))
                    .filter(l -> l.getStatus() == LeaveStatus.APPROVED && l.getStartDate() != null && l.getEndDate() != null
                            && !day.isBefore(l.getStartDate()) && !day.isAfter(l.getEndDate()))
                    .map(LeaveRequest::getEmployeeId)
                    .collect(Collectors.toSet());
            Set<String> approvedWfhIds = wfhRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(w -> allowedEmployeeIds.contains(w.getEmployeeId()))
                    .filter(w -> "APPROVED".equalsIgnoreCase(w.getStatus()) && w.getStartDate() != null && w.getEndDate() != null
                            && !day.isBefore(w.getStartDate()) && !day.isAfter(w.getEndDate()))
                    .map(WorkFromHomeRequest::getEmployeeId)
                    .collect(Collectors.toSet());
            Set<String> allWfhIds = new HashSet<>(wfhAttendanceIds);
            allWfhIds.addAll(approvedWfhIds);

            List<Employee> absentEmployees = scopedEmployees.stream()
                    .filter(e -> activeMap.getOrDefault(e.getId(), false))
                    .filter(e -> !presentIds.contains(e.getId()) && !onLeaveIds.contains(e.getId()) && !allWfhIds.contains(e.getId()))
                    .toList();

            ctx.append("Summary for ").append(day)
                    .append(": Present=").append(presentIds.size())
                    .append(", OnApprovedLeave=").append(onLeaveIds.size())
                    .append(", WFH=").append(allWfhIds.size())
                    .append(", Absent=").append(absentEmployees.size()).append('\n');

            if (!absentEmployees.isEmpty()) {
                ctx.append("Absent Employees: ")
                        .append(absentEmployees.stream().limit(MAX_LIST_ITEMS)
                                .map(e -> safe(e.getName()) + " (" + safe(e.getDepartment()) + ")")
                                .collect(Collectors.joining(", ")))
                        .append('\n');
            }
        }

        if (inRange.isEmpty()) {
            ctx.append("No attendance records found for ").append(range.start()).append(" to ").append(range.end()).append(".\n");
            // For personal single-day queries, include recent few records if helpful
            if (role == Role.EMPLOYEE && !records.isEmpty()) {
                ctx.append("Most recent personal records:\n");
                appendAttendanceLines(ctx, records.stream().limit(5).toList());
            }
            return;
        }

        ctx.append("Records (").append(inRange.size()).append("):\n");
        appendAttendanceLines(ctx, inRange.stream().limit(MAX_LIST_ITEMS).toList());
        if (inRange.size() > MAX_LIST_ITEMS) {
            ctx.append("... and ").append(inRange.size() - MAX_LIST_ITEMS).append(" more.\n");
        }
    }

    private void appendAttendanceLines(StringBuilder ctx, List<AttendanceRecord> records) {
        for (AttendanceRecord r : records) {
            ctx.append("- ").append(r.getDate())
                    .append(" | ").append(safe(r.getEmployeeName()))
                    .append(" | status=").append(r.getStatus())
                    .append(" | in=").append(formatTime(r.getCheckIn()))
                    .append(" | out=").append(formatTime(r.getCheckOut()))
                    .append(" | state=").append(r.getState())
                    .append('\n');
        }
    }

    private void appendLeavesSection(
            StringBuilder ctx,
            Role role,
            Employee callerEmployee,
            Set<String> allowedEmployeeIds,
            DateRange range,
            String combinedText,
            Map<String, String> deptFilter
    ) {
        ctx.append("\n[Leave Requests]\n");
        List<LeaveRequest> leaves;
        if (role == Role.EMPLOYEE) {
            leaves = callerEmployee == null ? List.of() : leaveRepository.findByEmployeeIdOrderBySubmittedAtDesc(callerEmployee.getId());
        } else {
            leaves = leaveRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(l -> allowedEmployeeIds.contains(l.getEmployeeId()))
                    .toList();
        }

        if (!deptFilter.isEmpty() && role != Role.EMPLOYEE) {
            Set<String> depts = deptFilter.keySet();
            leaves = leaves.stream()
                    .filter(l -> l.getDepartment() != null && depts.contains(l.getDepartment()))
                    .toList();
            ctx.append("Filtered By Department: ").append(String.join(", ", depts)).append('\n');
        }

        if (leaves.isEmpty()) {
            ctx.append("No leave requests found in your authorized scope.\n");
            return;
        }

        long pendingManager = leaves.stream().filter(l -> l.getStatus() != null && l.getStatus().isAwaitingManager()).count();
        long pendingHr = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.PENDING_HR).count();
        long totalPending = pendingManager + pendingHr;
        long approved = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.APPROVED).count();
        long rejectedByManager = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.REJECTED_BY_MANAGER).count();
        long rejectedByHr = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.REJECTED_BY_HR).count();
        long rejectedLegacy = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.REJECTED).count();

        ctx.append("Workflow: Employee -> Manager [PENDING_MANAGER] -> HR [PENDING_HR] -> APPROVED.\n");
        ctx.append("Pre-calculated Counts: Total=").append(leaves.size())
                .append(", TotalPending=").append(totalPending)
                .append(", PendingManager=").append(pendingManager)
                .append(", PendingHR=").append(pendingHr)
                .append(", Approved=").append(approved)
                .append(", RejectedByManager=").append(rejectedByManager)
                .append(", RejectedByHR=").append(rejectedByHr);
        if (rejectedLegacy > 0) {
            ctx.append(", RejectedLegacy=").append(rejectedLegacy);
        }
        ctx.append('\n');

        boolean asksPendingOnly = matches(combinedText, "pending", "awaiting", "waiting for approval");
        List<LeaveRequest> pendingList = leaves.stream()
                .filter(l -> l.getStatus() != null && l.getStatus().isPendingAny())
                .toList();

        if (!pendingList.isEmpty() && role != Role.EMPLOYEE) {
            Map<String, Long> pendingByDept = pendingList.stream()
                    .filter(l -> l.getDepartment() != null && !l.getDepartment().isBlank())
                    .collect(Collectors.groupingBy(LeaveRequest::getDepartment, Collectors.counting()));
            if (!pendingByDept.isEmpty()) {
                ctx.append("Pre-calculated Pending Leaves by Department: ")
                        .append(pendingByDept.entrySet().stream()
                                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                                .map(e -> e.getKey() + ": " + e.getValue())
                                .collect(Collectors.joining(", ")))
                        .append('\n');
            }
        }

        if (asksPendingOnly) {
            if (pendingList.isEmpty()) {
                ctx.append("No pending leave requests in your authorized scope.\n");
            } else {
                ctx.append("Pending Leave Requests (").append(pendingList.size()).append("):\n");
                for (LeaveRequest l : pendingList.stream().limit(25).toList()) {
                    appendLeaveLine(ctx, l);
                }
            }
            return;
        }

        List<LeaveRequest> activeOnRange = leaves.stream()
                .filter(l -> l.getStartDate() != null && l.getEndDate() != null
                        && !l.getEndDate().isBefore(range.start()) && !l.getStartDate().isAfter(range.end()))
                .toList();
        if (!activeOnRange.isEmpty()) {
            ctx.append("Overlapping ").append(range.start()).append(" to ").append(range.end()).append(":\n");
            for (LeaveRequest l : activeOnRange.stream().limit(20).toList()) {
                appendLeaveLine(ctx, l);
            }
        }

        ctx.append("Recent Leave Requests (showing up to 25 of ").append(leaves.size()).append("):\n");
        for (LeaveRequest l : leaves.stream().limit(25).toList()) {
            appendLeaveLine(ctx, l);
        }
    }

    private void appendLeaveLine(StringBuilder ctx, LeaveRequest l) {
        ctx.append("- ").append(safe(l.getEmployeeName()))
                .append(" | dept=").append(safe(l.getDepartment()))
                .append(" | type=").append(l.getType())
                .append(" | ").append(l.getStartDate()).append(" to ").append(l.getEndDate())
                .append(" | halfDay=").append(l.isHalfDay())
                .append(" | status=").append(l.getStatus())
                .append(" | reason=").append(truncate(l.getReason(), 80));
        if (l.getManagerName() != null && !l.getManagerName().isBlank()) {
            ctx.append(" | manager=").append(l.getManagerName());
        }
        if (l.getManagerDecision() != null && !l.getManagerDecision().isBlank()) {
            ctx.append(" (").append(l.getManagerDecision()).append(')');
        }
        if (l.getManagerRemarks() != null && !l.getManagerRemarks().isBlank()) {
            ctx.append(" | mgrRemarks=").append(truncate(l.getManagerRemarks(), 60));
        }
        if (l.getHrRemarks() != null && !l.getHrRemarks().isBlank()) {
            ctx.append(" | hrRemarks=").append(truncate(l.getHrRemarks(), 60));
        }
        ctx.append('\n');
    }

    private void appendWfhSection(StringBuilder ctx, Role role, Employee callerEmployee, Set<String> allowedEmployeeIds, DateRange range) {
        ctx.append("\n[Work From Home Requests]\n");
        List<WorkFromHomeRequest> wfhList;
        if (role == Role.EMPLOYEE) {
            wfhList = callerEmployee == null ? List.of() : wfhRepository.findByEmployeeIdOrderBySubmittedAtDesc(callerEmployee.getId());
        } else {
            wfhList = wfhRepository.findAllByOrderBySubmittedAtDesc().stream()
                    .filter(w -> allowedEmployeeIds.contains(w.getEmployeeId()))
                    .toList();
        }

        if (wfhList.isEmpty()) {
            ctx.append("No WFH requests found in your authorized scope.\n");
            return;
        }

        long pending = wfhList.stream().filter(w -> "PENDING".equalsIgnoreCase(w.getStatus())).count();
        long approved = wfhList.stream().filter(w -> "APPROVED".equalsIgnoreCase(w.getStatus())).count();
        ctx.append("Counts: Pending=").append(pending).append(", Approved=").append(approved).append('\n');

        List<WorkFromHomeRequest> overlapping = wfhList.stream()
                .filter(w -> w.getStartDate() != null && w.getEndDate() != null
                        && !w.getEndDate().isBefore(range.start()) && !w.getStartDate().isAfter(range.end()))
                .toList();
        if (!overlapping.isEmpty()) {
            ctx.append("Overlapping ").append(range.start()).append(" to ").append(range.end()).append(":\n");
            for (WorkFromHomeRequest w : overlapping.stream().limit(MAX_LIST_ITEMS).toList()) {
                ctx.append("- ").append(safe(w.getEmployeeName()))
                        .append(" | ").append(w.getStartDate()).append(" to ").append(w.getEndDate())
                        .append(" | status=").append(safe(w.getStatus()))
                        .append('\n');
            }
        }
    }

    private void appendCompensationSection(StringBuilder ctx, Role role, Employee callerEmployee, Set<String> allowedEmployeeIds) {
        ctx.append("\n[Comp-Off / Compensation Requests]\n");
        List<CompensationRequest> items;
        if (role == Role.EMPLOYEE) {
            items = callerEmployee == null ? List.of() : compensationRepository.findByEmployeeIdOrderBySubmittedAtDesc(callerEmployee.getId());
        } else {
            items = compensationRepository.findAll().stream()
                    .filter(c -> allowedEmployeeIds.contains(c.getEmployeeId()))
                    .toList();
        }
        if (items.isEmpty()) {
            ctx.append("No compensation/comp-off requests found in your authorized scope.\n");
            return;
        }
        long pending = items.stream().filter(c -> c.getStatus() == CompensationStatus.PENDING).count();
        ctx.append("Total=").append(items.size()).append(", Pending=").append(pending).append('\n');
        for (CompensationRequest c : items.stream().limit(25).toList()) {
            ctx.append("- ").append(safe(c.getEmployeeName()))
                    .append(" | workDate=").append(c.getWorkDate())
                    .append(" | type=").append(safe(c.getCompensationType()))
                    .append(" | workedMin=").append(c.getVerifiedWorkedMinutes())
                    .append(" | status=").append(c.getStatus())
                    .append('\n');
        }
    }

    private void appendScopedHrRecords(
            StringBuilder ctx,
            String kind,
            String heading,
            Role role,
            Set<String> allowedEmployeeIds,
            Employee callerEmployee,
            List<Employee> scopedEmployees,
            Map<String, String> deptFilter
    ) {
        appendScopedHrRecords(ctx, kind, heading, role, allowedEmployeeIds, callerEmployee, scopedEmployees, deptFilter, List.of());
    }

    private void appendScopedHrRecords(
            StringBuilder ctx,
            String kind,
            String heading,
            Role role,
            Set<String> allowedEmployeeIds,
            Employee callerEmployee,
            List<Employee> scopedEmployees,
            Map<String, String> deptFilter,
            List<String> aliasKinds
    ) {
        Map<String, Employee> employeeById = scopedEmployees.stream()
                .collect(Collectors.toMap(Employee::getId, e -> e, (a, b) -> a));

        List<HrRecord> records = new java.util.ArrayList<>(hrRecordRepository.findByKindOrderByUpdatedAtDesc(kind));
        for (String alias : aliasKinds) {
            records.addAll(hrRecordRepository.findByKindOrderByUpdatedAtDesc(alias));
        }
        int totalFound = records.size();

        if (role == Role.EMPLOYEE || role == Role.MANAGER) {
            Set<String> filterIds = new HashSet<>(allowedEmployeeIds);
            if (callerEmployee != null) filterIds.add(callerEmployee.getId());
            records = records.stream()
                    .filter(r -> r.getData() != null)
                    .filter(r -> {
                        String empId = extractEmployeeId(r.getData());
                        return empId != null && filterIds.contains(empId);
                    })
                    .toList();
        }
        int authorizedCount = records.size();

        if (!deptFilter.isEmpty() && role != Role.EMPLOYEE) {
            Set<String> targetDeptsLower = deptFilter.keySet().stream()
                    .map(d -> d.toLowerCase(Locale.ROOT))
                    .collect(Collectors.toSet());
            records = records.stream()
                    .filter(r -> {
                        if (r.getData() == null) return false;
                        String dept = extractDept(r.getData(), employeeById);
                        if (dept == null) return false;
                        String lower = dept.toLowerCase(Locale.ROOT);
                        return targetDeptsLower.contains(lower)
                                || (lower.equals("it") && targetDeptsLower.contains("information technology"))
                                || (lower.equals("information technology") && targetDeptsLower.contains("it"));
                    })
                    .toList();
        }

        if ("performance".equals(kind)) {
            log.info("Performance retrieval: role={}, totalFound={}, authorized={}, afterDeptFilter={}, deptFilter={}",
                    role, totalFound, authorizedCount, records.size(), deptFilter.keySet());
        }

        if (records.isEmpty()) {
            ctx.append("\n[").append(heading).append("]\nNo records available in your authorized scope.\n");
            return;
        }

        ctx.append("\n[").append(heading).append(" (").append(records.size()).append(")]\n");
        if (!deptFilter.isEmpty() && role != Role.EMPLOYEE) {
            ctx.append("Filtered By Department: ").append(String.join(", ", deptFilter.keySet())).append('\n');
        }

        // Pre-calculate average performanceScore by department for fast, accurate chart generation.
        if ("performance".equals(kind)) {
            Map<String, List<Double>> scoresByDept = new HashMap<>();
            for (HrRecord rec : records) {
                Map<String, Object> data = rec.getData();
                if (data == null) continue;
                String dept = extractDept(data, employeeById);
                Object rawScore = data.getOrDefault("performanceScore", data.get("score"));
                if (dept != null && rawScore instanceof Number num) {
                    scoresByDept.computeIfAbsent(dept, ignored -> new java.util.ArrayList<>()).add(num.doubleValue());
                }
            }
            if (!scoresByDept.isEmpty()) {
                String avgSummary = scoresByDept.entrySet().stream()
                        .sorted((a, b) -> a.getKey().compareToIgnoreCase(b.getKey()))
                        .map(e -> e.getKey() + ": " + Math.round(e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0)))
                        .collect(Collectors.joining(", "));
                ctx.append("Pre-calculated Average Performance Score by Department: ").append(avgSummary).append('\n');
            }
        }

        for (HrRecord record : records.stream().limit(25).toList()) {
            Map<String, Object> enriched = new java.util.LinkedHashMap<>();
            if (record.getData() != null) enriched.putAll(record.getData());
            String empId = extractEmployeeId(enriched);
            if (empId != null && employeeById.containsKey(empId)) {
                Employee emp = employeeById.get(empId);
                enriched.putIfAbsent("employeeName", emp.getName());
                enriched.putIfAbsent("department", emp.getDepartment());
            }
            ctx.append("- ").append(formatHrRecordData(enriched)).append('\n');
        }
    }

    private String extractEmployeeId(Map<String, Object> data) {
        if (data.get("employeeId") instanceof String id && !id.isBlank()) return id.trim();
        if (data.get("employee_id") instanceof String id && !id.isBlank()) return id.trim();
        return null;
    }

    private String extractDept(Map<String, Object> data, Map<String, Employee> employeeById) {
        String eid = extractEmployeeId(data);
        if (eid != null) {
            Employee emp = employeeById.get(eid);
            if (emp != null && emp.getDepartment() != null && !emp.getDepartment().isBlank()) {
                return emp.getDepartment().trim();
            }
        }
        if (data.get("department") instanceof String d && !d.isBlank()) {
            return d.trim();
        }
        return null;
    }

    private void appendPublicHrRecords(StringBuilder ctx, boolean include) {
        if (!include) return;
        for (Map.Entry<String, String> entry : List.of(
                Map.entry("holidays", "Holiday Calendar"),
                Map.entry("announcements", "Announcements"),
                Map.entry("policies", "HR Policies")
        )) {
            List<HrRecord> records = hrRecordRepository.findByKindOrderByUpdatedAtDesc(entry.getKey());
            if (!records.isEmpty()) {
                ctx.append("\n[").append(entry.getValue()).append("]\n");
                for (HrRecord r : records.stream().limit(15).toList()) {
                    ctx.append("- ").append(formatHrRecordData(r.getData())).append('\n');
                }
            }
        }
    }

    private String formatHrRecordData(Map<String, Object> data) {
        if (data == null || data.isEmpty()) return "(empty)";
        return data.entrySet().stream()
                .filter(e -> e.getValue() != null && !String.valueOf(e.getValue()).isBlank())
                .map(e -> e.getKey() + "=" + truncate(String.valueOf(e.getValue()), 100))
                .collect(Collectors.joining(" | "));
    }

    private DateRange resolveDateRange(String text, LocalDate today) {
        Matcher iso = ISO_DATE_PATTERN.matcher(text);
        if (iso.find()) {
            try {
                LocalDate d = LocalDate.parse(iso.group(1));
                return new DateRange(d.toString(), d, d);
            } catch (DateTimeParseException ignored) {
                // ignore malformed dates
            }
        }
        if (text.contains("yesterday")) {
            LocalDate y = today.minusDays(1);
            return new DateRange("yesterday", y, y);
        }
        if (text.contains("last week")) {
            LocalDate start = today.minusWeeks(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate end = start.plusDays(6);
            return new DateRange("last week", start, end);
        }
        if (text.contains("this week")) {
            LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return new DateRange("this week", start, today);
        }
        if (text.contains("last month")) {
            LocalDate prev = today.minusMonths(1);
            return new DateRange("last month", prev.withDayOfMonth(1), prev.withDayOfMonth(prev.lengthOfMonth()));
        }
        if (text.contains("this month")) {
            return new DateRange("this month", today.withDayOfMonth(1), today);
        }
        if (text.contains("today")) {
            return new DateRange("today", today, today);
        }
        return null;
    }

    private Map<String, String> extractDepartmentFilter(String text, List<Employee> employees) {
        Map<String, String> matched = new HashMap<>();
        employees.stream()
                .map(Employee::getDepartment)
                .filter(Objects::nonNull)
                .filter(d -> !d.isBlank())
                .distinct()
                .forEach(dept -> {
                    String lowerDept = dept.toLowerCase(Locale.ROOT);
                    boolean hit = text.contains(lowerDept)
                            || (lowerDept.contains("information technology") && Pattern.compile("\\bit\\b").matcher(text).find())
                            || (lowerDept.contains("human resources") && Pattern.compile("\\bhr\\s+(?:dept|department)\\b").matcher(text).find())
                            || (lowerDept.contains("finance") && text.contains("finance"))
                            || (lowerDept.contains("marketing") && (text.contains("marketing") || text.contains("sales")))
                            || (lowerDept.contains("operations") && (text.contains("operations") || text.contains("support")));
                    if (hit) {
                        matched.put(dept, dept);
                    }
                });
        return matched;
    }

    private String combineForIntent(String question, List<ChatHistoryMessage> history) {
        StringBuilder sb = new StringBuilder();
        if (history != null && !history.isEmpty()) {
            int start = Math.max(0, history.size() - 2);
            for (int i = start; i < history.size(); i++) {
                ChatHistoryMessage msg = history.get(i);
                if (msg != null && msg.getContent() != null) {
                    sb.append(msg.getContent()).append(' ');
                }
            }
        }
        sb.append(question);
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private boolean matches(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private String formatTime(Instant instant) {
        return instant == null ? "-" : TIME_FORMATTER.format(instant);
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "N/A" : value.trim();
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.isBlank()) return "-";
        String clean = value.replace('\n', ' ').trim();
        return clean.length() <= maxLen ? clean : clean.substring(0, maxLen) + "...";
    }

    private void noop(Object ignored) {
    }

    private record DateRange(String label, LocalDate start, LocalDate end) {
    }
}
