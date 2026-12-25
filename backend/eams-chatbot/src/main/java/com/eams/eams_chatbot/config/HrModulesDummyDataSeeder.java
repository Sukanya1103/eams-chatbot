package com.eams.eams_chatbot.config;

import com.eams.eams_chatbot.enums.AttendanceStatus;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.AttendanceRecord;
import com.eams.eams_chatbot.model.AttendanceSession;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.HrRecord;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.AttendanceRecordRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.HrRecordRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Idempotent, development-only seeder that populates ALL HR modules in `hr_records`
 * using ONLY existing employees in MongoDB (never overwrites existing records),
 * and ensures every existing Manager with 0 direct reports gets a small realistic team
 * (linking unassigned same-department employees first, or creating 3 sample reports).
 */
@Slf4j
@Component
@Order(30)
@ConditionalOnProperty(name = "app.seed-hr-modules", havingValue = "true")
@RequiredArgsConstructor
public class HrModulesDummyDataSeeder implements CommandLineRunner {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final LeaveRequestRepository leaveRepository;
    private final HrRecordRepository hrRecordRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.mongodb.database:eams}")
    private String configuredDatabase;

    @Value("${app.seed-dummy-password:TechNova@2026!}")
    private String devPassword;

    @Override
    public void run(String... args) {
        if (!"eams".equalsIgnoreCase(configuredDatabase) && !"eams_dev".equalsIgnoreCase(configuredDatabase)) {
            log.warn("HrModulesDummyDataSeeder skipped: unexpected database '{}'.", configuredDatabase);
            return;
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        ensureManagersHaveDirectReports(today);

        List<Employee> allEmployees = employeeRepository.findAll();
        if (allEmployees.isEmpty()) {
            log.warn("HrModulesDummyDataSeeder skipped: no existing employees found in MongoDB.");
            return;
        }

        // Prefer non-manager employees when selecting sample records; fall back to all staff if needed.
        Map<String, List<Employee>> byDept = allEmployees.stream()
                .filter(e -> e.getDepartment() != null && !e.getDepartment().isBlank())
                .collect(Collectors.groupingBy(Employee::getDepartment));

        int perfCreated = 0;
        int perfReportsCreated = 0;
        int overtimeCreated = 0;
        int timesheetsCreated = 0;
        int activitiesCreated = 0;
        int documentsCreated = 0;
        int balancesCreated = 0;
        int announcementsCreated = 0;
        int holidaysCreated = 0;
        int policiesCreated = 0;
        int jobsCreated = 0;

        // Deterministic score sets (range 65–98) with realistic variation.
        int[] perfScores = { 94, 82, 71, 91, 86, 74, 96, 79, 68, 88, 83, 66, 92, 85, 76 };
        String[] feedbacks = {
                "Consistently exceeds sprint goals and mentors junior colleagues.",
                "Strong analytical skills; reliable delivery across quarterly objectives.",
                "Good teamwork and steady progress; can improve turnaround time on edge cases.",
                "Proactive communicator with high code/output quality.",
                "Meets expectations well; recommended for upcoming leadership workshop."
        };

        int globalIdx = 0;
        List<Map.Entry<String, List<Employee>>> deptEntries = new ArrayList<>(byDept.entrySet());
        for (int d = 0; d < deptEntries.size(); d++) {
            String dept = deptEntries.get(d).getKey();
            List<Employee> members = deptEntries.get(d).getValue().stream()
                    .filter(e -> e.getManagerId() != null && !e.getManagerId().isBlank())
                    .toList();
            if (members.isEmpty()) members = deptEntries.get(d).getValue();

            // 1. Employee Performance: 3 per department (15 total across 5 departments)
            int deptScoreSum = 0;
            int deptPerfCount = Math.min(3, members.size());
            for (int i = 0; i < deptPerfCount; i++) {
                Employee emp = members.get(i);
                int score = perfScores[(globalIdx++) % perfScores.length];
                deptScoreSum += score;
                int productivity = Math.min(99, Math.max(60, score + (i == 0 ? 2 : -2)));
                int attendance = Math.min(100, Math.max(65, score + (i == 1 ? 3 : -1)));
                int teamwork = Math.min(99, Math.max(65, score + (i == 2 ? 4 : 1)));
                int communication = Math.min(98, Math.max(64, score - (i == 0 ? 1 : -2)));
                int quality = Math.min(99, Math.max(65, score + (i % 2 == 0 ? 1 : -1)));

                perfCreated += ensureHr("tn-mod-perf-" + emp.getId(), "performance", map(
                        "title", "Q4 2026 Performance Review - " + emp.getName(),
                        "employeeId", emp.getId(),
                        "employeeName", emp.getName(),
                        "department", dept,
                        "reviewPeriod", "Q4 2026",
                        "period", "Q4 2026",
                        "performanceScore", score,
                        "productivity", productivity,
                        "attendanceScore", attendance,
                        "teamwork", teamwork,
                        "communication", communication,
                        "qualityOfWork", quality,
                        "activityCompletion", productivity,
                        "attendancePercent", attendance,
                        "managerFeedback", feedbacks[(globalIdx) % feedbacks.length],
                        "createdAt", Instant.now().toString()
                ));
            }

            // 2. Department Performance / Training Report: 1 per department (5 total)
            if (deptPerfCount > 0) {
                int avg = Math.round((float) deptScoreSum / deptPerfCount);
                perfReportsCreated += ensureHr("tn-mod-prep-" + sanitize(dept), "performance-reports", map(
                        "title", dept + " Q4 Performance & Training Summary",
                        "department", dept,
                        "period", "Q4 2026",
                        "averageScore", avg,
                        "reviewedEmployees", deptPerfCount,
                        "details", "Department training & quarterly calibration completed."
                ));
            }

            // 3. Overtime (2 per department = 10 total)
            for (int i = 0; i < Math.min(2, members.size()); i++) {
                Employee emp = members.get((i + 1) % members.size());
                overtimeCreated += ensureHr("tn-mod-ot-" + sanitize(dept) + "-" + (i + 1), "overtime-requests", map(
                        "title", "Overtime - " + emp.getName(),
                        "employeeId", emp.getId(),
                        "employeeName", emp.getName(),
                        "department", dept,
                        "date", today.minusDays(i + d + 1).toString(),
                        "hours", 2 + ((i + d) % 4),
                        "status", i == 0 ? "PENDING" : "APPROVED",
                        "details", "End-of-quarter release / operational support"
                ));
            }

            // 4. Timesheets (2 per department = 10 total)
            for (int i = 0; i < Math.min(2, members.size()); i++) {
                Employee emp = members.get((i + 2) % members.size());
                timesheetsCreated += ensureHr("tn-mod-ts-" + sanitize(dept) + "-" + (i + 1), "timesheets", map(
                        "title", emp.getName() + " Weekly Timesheet",
                        "employeeId", emp.getId(),
                        "employeeName", emp.getName(),
                        "managerId", emp.getManagerId() != null ? emp.getManagerId() : "",
                        "department", dept,
                        "period", "Current Week",
                        "hours", 38 + (i * 2),
                        "details", "Submitted on time and aligned with weekly deliverables."
                ));
            }

            // 5. Daily Activities (2 per department = 10 total)
            for (int i = 0; i < Math.min(2, members.size()); i++) {
                Employee emp = members.get((i + 3) % members.size());
                activitiesCreated += ensureHr("tn-mod-act-" + sanitize(dept) + "-" + (i + 1), "activities", map(
                        "title", "Daily Activity - " + emp.getName(),
                        "employeeId", emp.getId(),
                        "employeeName", emp.getName(),
                        "department", dept,
                        "date", today.minusDays(i).toString(),
                        "hours", 8,
                        "progress", i == 0 ? "Completed" : "In Progress",
                        "details", dept + " sprint/operational tasks executed."
                ));
            }

            // 6. Documents (2 per department = 10 total)
            for (int i = 0; i < Math.min(2, members.size()); i++) {
                Employee emp = members.get(i % members.size());
                documentsCreated += ensureHr("tn-mod-doc-" + sanitize(dept) + "-" + (i + 1), "documents", map(
                        "title", (i == 0 ? "Offer Letter - " : "Appraisal Letter - ") + emp.getName(),
                        "employeeId", emp.getId(),
                        "employeeName", emp.getName(),
                        "department", dept,
                        "documentType", i == 0 ? "Offer Letter" : "Appraisal Letter",
                        "details", "Generated HR document stored for record."
                ));
            }
        }

        // 7. Ensure leave balances exist for every existing employee (without duplicating existing tn-hr-lbal-*)
        Map<String, Boolean> hasBalance = new LinkedHashMap<>();
        for (HrRecord rec : hrRecordRepository.findByKindOrderByUpdatedAtDesc("leave-balances")) {
            if (rec.getData() != null && rec.getData().get("employeeId") instanceof String eid) {
                hasBalance.put(eid, true);
            }
        }
        int idx = 0;
        for (Employee emp : allEmployees) {
            if (hasBalance.containsKey(emp.getId())) continue;
            balancesCreated += ensureHr("tn-mod-lbal-" + emp.getId(), "leave-balances", map(
                    "title", emp.getName() + " Leave Balance",
                    "employeeId", emp.getId(),
                    "employeeName", emp.getName(),
                    "department", emp.getDepartment() != null ? emp.getDepartment() : "",
                    "leaveType", "CASUAL",
                    "balance", 6 + (idx % 7)
            ));
            idx++;
        }

        // 8. Org-wide records (only if missing)
        if (hrRecordRepository.findByKindOrderByUpdatedAtDesc("announcements").isEmpty()) {
            announcementsCreated += ensureHr("tn-mod-ann-1", "announcements", map("title", "Q4 Townhall Meeting", "details", "Company-wide review scheduled next Friday at 4:00 PM IST."));
            announcementsCreated += ensureHr("tn-mod-ann-2", "announcements", map("title", "Performance Review Cycle Open", "details", "Q4 performance feedback is now live for all departments."));
            announcementsCreated += ensureHr("tn-mod-ann-3", "announcements", map("title", "Hybrid Work Reminder", "details", "Submit WFH requests 24 hours in advance."));
        }
        if (hrRecordRepository.findByKindOrderByUpdatedAtDesc("holidays").isEmpty()) {
            holidaysCreated += ensureHr("tn-mod-hol-1", "holidays", map("title", "Foundation Day", "date", today.minusDays(22).toString()));
            holidaysCreated += ensureHr("tn-mod-hol-2", "holidays", map("title", "Festival Holiday", "date", today.minusDays(10).toString()));
            holidaysCreated += ensureHr("tn-mod-hol-3", "holidays", map("title", "New Year Holiday", "date", today.plusDays(7).toString()));
            holidaysCreated += ensureHr("tn-mod-hol-4", "holidays", map("title", "Republic Day", "date", today.plusDays(25).toString()));
            holidaysCreated += ensureHr("tn-mod-hol-5", "holidays", map("title", "Spring Festival", "date", today.plusDays(60).toString()));
        }
        if (hrRecordRepository.findByKindOrderByUpdatedAtDesc("policies").isEmpty()) {
            policiesCreated += ensureHr("tn-mod-pol-1", "policies", map("title", "Two-Level Leave Policy", "details", "All leaves require Manager approval followed by HR final approval."));
            policiesCreated += ensureHr("tn-mod-pol-2", "policies", map("title", "WFH Policy", "details", "Employees may request WFH subject to HR review."));
            policiesCreated += ensureHr("tn-mod-pol-3", "policies", map("title", "Code of Conduct", "details", "Workplace ethics and security standards."));
            policiesCreated += ensureHr("tn-mod-pol-4", "policies", map("title", "Overtime & Comp-Off Policy", "details", "Weekend work over 6 hours qualifies for comp-off review."));
        }
        if (hrRecordRepository.findByKindOrderByUpdatedAtDesc("jobs").isEmpty()) {
            jobsCreated += ensureHr("tn-mod-job-1", "jobs", map("title", "Senior Java Developer", "department", "Information Technology", "status", "OPEN", "location", "Bengaluru"));
            jobsCreated += ensureHr("tn-mod-job-2", "jobs", map("title", "Digital Marketing Lead", "department", "Marketing & Sales", "status", "OPEN", "location", "Mumbai"));
            jobsCreated += ensureHr("tn-mod-job-3", "jobs", map("title", "Senior Financial Analyst", "department", "Finance & Accounts", "status", "OPEN", "location", "Hyderabad"));
        }

        log.info("=============================================================");
        log.info(" HR Modules Dummy Data Seeder complete (idempotent):");
        log.info("   Performance records     : {} (target: 3 per department)", perfCreated);
        log.info("   Performance reports     : {}", perfReportsCreated);
        log.info("   Overtime requests       : {}", overtimeCreated);
        log.info("   Timesheets              : {}", timesheetsCreated);
        log.info("   Daily activities        : {}", activitiesCreated);
        log.info("   Documents               : {}", documentsCreated);
        log.info("   Leave balances added    : {}", balancesCreated);
        log.info("   Announcements/Hol/Pol/Jobs: {}/{}/{}/{}", announcementsCreated, holidaysCreated, policiesCreated, jobsCreated);
        log.info("=============================================================");
    }

    private int ensureHr(String id, String kind, Map<String, Object> data) {
        if (hrRecordRepository.existsById(id)) return 0;
        Instant now = Instant.now();
        hrRecordRepository.save(HrRecord.builder().id(id).kind(kind).data(data).createdAt(now).updatedAt(now).build());
        return 1;
    }

    private Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    private void ensureManagersHaveDirectReports(LocalDate today) {
        List<User> managerUsers = userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.MANAGER && u.getEmployeeId() != null && !u.getEmployeeId().isBlank())
                .toList();
        if (managerUsers.isEmpty()) return;

        List<Employee> allEmployees = employeeRepository.findAll();
        String encodedPassword = passwordEncoder.encode(devPassword);

        String[] sampleNames = { "Kiran Rao", "Meena Nair", "Arjun Das" };
        String[] sampleRoles = { "Operations Executive", "Operations Analyst", "Support Specialist" };
        int[] sampleScores = { 91, 84, 78 };

        for (User mgrUser : managerUsers) {
            Employee mgr = employeeRepository.findById(mgrUser.getEmployeeId()).orElse(null);
            if (mgr == null) continue;

            List<Employee> existingReports = employeeRepository.findByManagerId(mgr.getId());
            if (!existingReports.isEmpty()) continue;

            // Step 1: Link up to 5 unassigned EMPLOYEE accounts in a matching department (e.g. Operational <-> Operations).
            String mgrDept = mgr.getDepartment() == null ? "" : mgr.getDepartment().trim().toLowerCase(Locale.ROOT);
            int linked = 0;
            for (Employee emp : allEmployees) {
                if (emp.getId().equals(mgr.getId())) continue;
                if (emp.getManagerId() != null && !emp.getManagerId().isBlank()) continue;
                User empUser = userRepository.findByEmployeeId(emp.getId()).orElse(null);
                if (empUser == null || empUser.getRole() != Role.EMPLOYEE) continue;
                String empDept = emp.getDepartment() == null ? "" : emp.getDepartment().trim().toLowerCase(Locale.ROOT);
                boolean sameDept = !mgrDept.isBlank() && (empDept.equals(mgrDept)
                        || (mgrDept.startsWith("operat") && empDept.startsWith("operat"))
                        || (mgrDept.equals("it") && empDept.contains("information technology"))
                        || (mgrDept.contains("information technology") && empDept.equals("it")));
                if (!sameDept) continue;
                emp.setManagerId(mgr.getId());
                employeeRepository.save(emp);
                linked++;
                if (linked >= 5) break;
            }

            if (linked > 0) {
                log.info("Linked {} existing unassigned employee(s) under manager '{}' ({})",
                        linked, mgr.getName(), mgr.getDepartment());
                continue;
            }

            // Step 2: If no unassigned employees exist in this department, seed 3 realistic direct reports idempotently.
            String deptName = (mgr.getDepartment() == null || mgr.getDepartment().isBlank()) ? "Operations" : mgr.getDepartment();
            String mgrSlug = sanitize(mgr.getId());
            List<Employee> seededTeam = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                String empId = "tn-team-" + mgrSlug + "-" + (i + 1);
                String userId = "tn-user-team-" + mgrSlug + "-" + (i + 1);
                String email = "team." + mgrSlug + "." + (i + 1) + "@technova.test";

                if (!employeeRepository.existsById(empId) && !employeeRepository.existsByEmail(email)) {
                    Employee emp = Employee.builder()
                            .id(empId)
                            .userId(userId)
                            .name(sampleNames[i])
                            .email(email)
                            .designation(sampleRoles[i])
                            .department(deptName)
                            .managerId(mgr.getId())
                            .dateOfJoining(today.minusMonths(8 + i * 3L))
                            .dateOfBirth(LocalDate.of(1995 + i, 4 + i, 12))
                            .contactNumber("+91-98300-1000" + (i + 1))
                            .build();
                    employeeRepository.save(emp);
                    if (!userRepository.existsById(userId) && !userRepository.existsByEmail(email)) {
                        userRepository.save(User.builder()
                                .id(userId).email(email).passwordHash(encodedPassword)
                                .role(Role.EMPLOYEE).employeeId(empId).active(true).build());
                    }
                }
                employeeRepository.findById(empId).ifPresent(seededTeam::add);
            }

            // Seed today + yesterday attendance, 1 PENDING_MANAGER leave, 1 APPROVED leave, and 3 performance records.
            for (int i = 0; i < seededTeam.size(); i++) {
                Employee member = seededTeam.get(i);
                for (int d = 0; d <= 1; d++) {
                    LocalDate date = today.minusDays(d);
                    String attId = UUID.nameUUIDFromBytes((member.getId() + ":" + date).getBytes(StandardCharsets.UTF_8)).toString();
                    if (!attendanceRepository.existsById(attId) && attendanceRepository.findByEmployeeIdAndDate(member.getId(), date).isEmpty()) {
                        Instant in = ZonedDateTime.of(date.getYear(), date.getMonthValue(), date.getDayOfMonth(), 9, 15 + i * 10, 0, 0, BUSINESS_ZONE).toInstant();
                        Instant out = d == 0 ? null : ZonedDateTime.of(date.getYear(), date.getMonthValue(), date.getDayOfMonth(), 18, 5 + i * 5, 0, 0, BUSINESS_ZONE).toInstant();
                        attendanceRepository.save(AttendanceRecord.builder()
                                .id(attId).employeeId(member.getId()).employeeName(member.getName())
                                .date(date).checkIn(in).checkOut(out)
                                .status(i == 2 && d == 0 ? AttendanceStatus.WFH : AttendanceStatus.PRESENT)
                                .sessions(List.of(new AttendanceSession("s-" + member.getId() + "-" + date, in, out)))
                                .version(1L).build());
                    }
                }
                ensureHr("tn-mod-perf-" + member.getId(), "performance", map(
                        "title", "Q4 2026 Performance Review - " + member.getName(),
                        "employeeId", member.getId(),
                        "employeeName", member.getName(),
                        "department", deptName,
                        "reviewPeriod", "Q4 2026",
                        "period", "Q4 2026",
                        "performanceScore", sampleScores[i],
                        "productivity", sampleScores[i] + 2,
                        "attendanceScore", 92 - i * 3,
                        "teamwork", 88 + i,
                        "communication", 86 + i,
                        "qualityOfWork", sampleScores[i],
                        "managerFeedback", "Consistent contributor in the " + deptName + " team.",
                        "createdAt", Instant.now().toString()
                ));
            }

            if (seededTeam.size() >= 2) {
                Employee m0 = seededTeam.get(0);
                String pendingLeaveId = "tn-team-leave-p-" + mgrSlug;
                if (!leaveRepository.existsById(pendingLeaveId)) {
                    Instant now = Instant.now();
                    leaveRepository.save(LeaveRequest.builder()
                            .id(pendingLeaveId).employeeId(m0.getId()).employeeName(m0.getName())
                            .department(deptName).type(LeaveType.CASUAL)
                            .startDate(today.plusDays(2)).endDate(today.plusDays(3))
                            .reason("Family function").status(LeaveStatus.PENDING_MANAGER)
                            .submittedAt(now).managerId(mgr.getId()).managerName(mgr.getName())
                            .auditTrail(List.of(LeaveRequest.AuditEntry.builder()
                                    .action("SUBMITTED").toStatus("PENDING_MANAGER")
                                    .actorId(m0.getUserId()).actorEmail(m0.getEmail()).actorName(m0.getName()).actorRole("EMPLOYEE")
                                    .remarks("Family function").timestamp(now).build()))
                            .version(1L).build());
                }

                Employee m1 = seededTeam.get(1);
                String approvedLeaveId = "tn-team-leave-a-" + mgrSlug;
                if (!leaveRepository.existsById(approvedLeaveId)) {
                    Instant now = Instant.now().minusSeconds(172800);
                    leaveRepository.save(LeaveRequest.builder()
                            .id(approvedLeaveId).employeeId(m1.getId()).employeeName(m1.getName())
                            .department(deptName).type(LeaveType.SICK)
                            .startDate(today.minusDays(5)).endDate(today.minusDays(5))
                            .reason("Medical appointment").status(LeaveStatus.APPROVED)
                            .submittedAt(now).managerId(mgr.getId()).managerName(mgr.getName())
                            .managerDecision("APPROVED").managerApprovedAt(now.plusSeconds(3600))
                            .hrApprovedBy("hr").hrApprovedAt(now.plusSeconds(7200))
                            .approvedBy("hr").version(1L).build());
                }
            }

            log.info("Seeded {} direct report(s) with attendance, leaves, and performance for manager '{}' ({})",
                    seededTeam.size(), mgr.getName(), deptName);
        }
    }

    private String sanitize(String dept) {
        return dept.toLowerCase().replaceAll("[^a-z0-9]+", "-");
    }
}
