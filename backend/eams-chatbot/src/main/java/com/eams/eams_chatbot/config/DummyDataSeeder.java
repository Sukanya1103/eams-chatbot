package com.eams.eams_chatbot.config;

import com.eams.eams_chatbot.enums.AttendanceStatus;
import com.eams.eams_chatbot.enums.CompensationDayType;
import com.eams.eams_chatbot.enums.CompensationStatus;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.LeaveType;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.AttendanceCorrectionRequest;
import com.eams.eams_chatbot.model.AttendanceRecord;
import com.eams.eams_chatbot.model.AttendanceSession;
import com.eams.eams_chatbot.model.CompensationRequest;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.HrRecord;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.model.WorkFromHomeRequest;
import com.eams.eams_chatbot.repository.AttendanceCorrectionRepository;
import com.eams.eams_chatbot.repository.AttendanceRecordRepository;
import com.eams.eams_chatbot.repository.CompensationRequestRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.HrRecordRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Safe, idempotent, development-only dummy dataset seeder for TechNova Solutions Pvt. Ltd.
 *
 * Activation requires BOTH:
 *   1. Spring profile: dev   (e.g. SPRING_PROFILES_ACTIVE=dev)
 *   2. Property: app.seed-dummy-data=true
 *
 * Never deletes or overwrites existing records; uses deterministic IDs ("tn-*") and existsById/existsByEmail guards.
 */
@Slf4j
@Component
@Order(20)
@Profile("dev")
@ConditionalOnProperty(name = "app.seed-dummy-data", havingValue = "true")
@RequiredArgsConstructor
public class DummyDataSeeder implements CommandLineRunner {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final String COMPANY = "TechNova Solutions Pvt. Ltd.";

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final AttendanceCorrectionRepository correctionRepository;
    private final LeaveRequestRepository leaveRepository;
    private final WorkFromHomeRequestRepository wfhRepository;
    private final CompensationRequestRepository compensationRepository;
    private final HrRecordRepository hrRecordRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.mongodb.database:eams}")
    private String configuredDatabase;

    @Value("${app.seed-dummy-password:TechNova@2026!}")
    private String devPassword;

    private static final String[] DEPARTMENTS = {
            "Information Technology",
            "Human Resources",
            "Finance & Accounts",
            "Marketing & Sales",
            "Operations & Support"
    };

    private static final String[] MANAGER_NAMES = {
            "Vikram Mehta",
            "Neha Kapoor",
            "Rajesh Iyer",
            "Priya Nair",
            "Suresh Kulkarni"
    };

    private static final String[][] DESIGNATIONS = {
            { "Software Developer", "Senior Software Developer", "Frontend Developer", "Backend Developer", "QA Engineer",
              "DevOps Engineer", "UI/UX Designer", "System Administrator", "Software Developer", "QA Engineer" },
            { "HR Executive", "HR Recruiter", "Talent Acquisition Specialist", "Payroll Executive", "HR Coordinator",
              "Training Coordinator", "HR Executive", "HR Recruiter", "Talent Acquisition Specialist", "HR Coordinator" },
            { "Accountant", "Senior Accountant", "Financial Analyst", "Accounts Executive", "Billing Executive",
              "Finance Associate", "Accountant", "Financial Analyst", "Accounts Executive", "Billing Executive" },
            { "Marketing Executive", "Digital Marketing Specialist", "SEO Analyst", "Sales Executive", "Business Development Executive",
              "Content Writer", "Marketing Executive", "Sales Executive", "Digital Marketing Specialist", "Content Writer" },
            { "Operations Executive", "Operations Analyst", "Customer Support Executive", "Technical Support Engineer", "Team Coordinator",
              "Quality Analyst", "Operations Executive", "Customer Support Executive", "Technical Support Engineer", "Quality Analyst" }
    };

    private static final String[] EMPLOYEE_NAMES = {
            // IT (1-10)
            "Aarav Sharma", "Diya Patel", "Rohan Verma", "Ananya Reddy", "Kabir Joshi",
            "Meera Deshmukh", "Arjun Malhotra", "Ishita Banerjee", "Karthik Rao", "Tanvi Shah",
            // HR (11-20)
            "Sneha Gupta", "Aditya Singh", "Pooja Mishra", "Nikhil Agarwal", "Kavya Menon",
            "Siddharth Jain", "Ritu Saxena", "Varun Tiwari", "Shreya Bhatt", "Manish Pandey",
            // Finance (21-30)
            "Deepak Chopra", "Swati Kulkarni", "Gaurav Bansal", "Nandini Pillai", "Amit Kumar",
            "Pallavi Desai", "Harsh Vardhan", "Bhavna Solanki", "Prakash Dubey", "Simran Kaur",
            // Marketing & Sales (31-40)
            "Kunal Arora", "Aishwarya Iyer", "Vivek Shetty", "Riya Sen", "Tushar Kapoor",
            "Mansi Trivedi", "Abhishek Rawat", "Divya Krishnan", "Yash Goel", "Nisha Chawla",
            // Operations & Support (41-50)
            "Sandeep Yadav", "Komal Thakur", "Mohit Chauhan", "Preeti Saini", "Akash Sinha",
            "Anjali Verma", "Raghavendra Hegde", "Sonal Mathur", "Pankaj Srivastava", "Kirti Joshi"
    };

    @Override
    public void run(String... args) {
        if (!"eams".equalsIgnoreCase(configuredDatabase) && !"eams_dev".equalsIgnoreCase(configuredDatabase)) {
            log.warn("DummyDataSeeder skipped: unexpected database '{}' (expected 'eams' or 'eams_dev').", configuredDatabase);
            return;
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        String encodedPassword = passwordEncoder.encode(devPassword);

        int usersCreated = 0;
        int employeesCreated = 0;

        // 1. Admin (1) + HR (2) — no employee docs required by existing model.
        if (ensureUser("tn-user-admin", "admin@technova.test", Role.ADMIN, null, encodedPassword)) usersCreated++;
        if (ensureUser("tn-user-hr-1", "hr1@technova.test", Role.HR, null, encodedPassword)) usersCreated++;
        if (ensureUser("tn-user-hr-2", "hr2@technova.test", Role.HR, null, encodedPassword)) usersCreated++;

        // 2. Managers (5) — 1 per department
        List<Employee> managers = new ArrayList<>();
        for (int m = 0; m < 5; m++) {
            String mgrEmpId = "tn-mgr-" + (m + 1);
            String mgrUserId = "tn-user-mgr-" + (m + 1);
            String mgrEmail = "manager" + (m + 1) + "@technova.test";
            Employee mgr = Employee.builder()
                    .id(mgrEmpId)
                    .userId(mgrUserId)
                    .name(MANAGER_NAMES[m])
                    .email(mgrEmail)
                    .designation("Manager")
                    .department(DEPARTMENTS[m])
                    .managerId(null)
                    .dateOfJoining(LocalDate.of(2020 + (m % 3), (m * 2 % 12) + 1, 10))
                    .dateOfBirth(LocalDate.of(1985 + m, (m % 12) + 1, 15))
                    .contactNumber("+91-98100-0000" + (m + 1))
                    .build();
            if (ensureEmployee(mgr)) employeesCreated++;
            if (ensureUser(mgrUserId, mgrEmail, Role.MANAGER, mgrEmpId, encodedPassword)) usersCreated++;
            managers.add(employeeRepository.findById(mgrEmpId).orElse(mgr));
        }

        // 3. Employees (50) — exactly 10 direct reports per Manager
        List<Employee> employees = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            int deptIdx = i / 10;
            int idxInDept = i % 10;
            int num = i + 1;
            String empId = "tn-emp-" + num;
            String userId = "tn-user-emp-" + num;
            String email = "employee" + num + "@technova.test";
            Employee mgr = managers.get(deptIdx);

            Employee emp = Employee.builder()
                    .id(empId)
                    .userId(userId)
                    .name(EMPLOYEE_NAMES[i])
                    .email(email)
                    .designation(DESIGNATIONS[deptIdx][idxInDept])
                    .department(DEPARTMENTS[deptIdx])
                    .managerId(mgr.getId())
                    .dateOfJoining(LocalDate.of(2022 + (i % 4), (i % 12) + 1, (i % 20) + 1))
                    .dateOfBirth(LocalDate.of(1992 + (i % 9), ((i + 3) % 12) + 1, (i % 27) + 1))
                    .contactNumber(String.format("+91-98200-%05d", 10000 + num))
                    .build();
            if (ensureEmployee(emp)) employeesCreated++;
            if (ensureUser(userId, email, Role.EMPLOYEE, empId, encodedPassword)) usersCreated++;
            employees.add(employeeRepository.findById(empId).orElse(emp));
        }

        List<Employee> allStaff = new ArrayList<>(managers);
        allStaff.addAll(employees);

        // 4. HR Records (holidays first so attendance skips them)
        List<LocalDate> holidayDates = List.of(
                today.minusDays(22),
                today.minusDays(10),
                today.plusDays(7),
                today.plusDays(25),
                today.plusDays(60)
        );
        int hrCreated = seedHrRecords(allStaff, managers, employees, holidayDates);

        // 5. Attendance Records (~30 days, weekdays excluding holidays) + Corrections (6)
        int attendanceCreated = seedAttendance(employees, Set.copyOf(holidayDates), today);
        int correctionsCreated = seedAttendanceCorrections(employees, today);

        // 6. Leave Requests (25 — all 5 two-level workflow statuses)
        int leavesCreated = seedLeaves(employees, managers, today);

        // 7. WFH Requests (12)
        int wfhCreated = seedWfh(employees, today);

        // 8. Compensation Requests (10)
        int compCreated = seedCompensation(employees, today);

        log.info("=============================================================");
        log.info(" {} dummy data seed complete (idempotent):", COMPANY);
        log.info("   Users created       : {}", usersCreated);
        log.info("   Employees created   : {} (5 managers + 50 direct reports)", employeesCreated);
        log.info("   Attendance created  : {}", attendanceCreated);
        log.info("   Corrections created : {}", correctionsCreated);
        log.info("   Leaves created      : {}", leavesCreated);
        log.info("   WFH created         : {}", wfhCreated);
        log.info("   Compensation created: {}", compCreated);
        log.info("   HR records created  : {}", hrCreated);
        log.info("=============================================================");
    }

    private boolean ensureUser(String id, String email, Role role, String employeeId, String encodedPassword) {
        if (userRepository.existsById(id) || userRepository.existsByEmail(email)) return false;
        userRepository.save(User.builder()
                .id(id).email(email).passwordHash(encodedPassword).role(role).employeeId(employeeId).active(true).build());
        return true;
    }

    private boolean ensureEmployee(Employee employee) {
        if (employeeRepository.existsById(employee.getId()) || employeeRepository.existsByEmail(employee.getEmail())) {
            return false;
        }
        employeeRepository.save(employee);
        return true;
    }

    private int seedAttendance(List<Employee> employees, Set<LocalDate> holidays, LocalDate today) {
        int created = 0;
        Random rng = new Random(20261225L);

        for (int dayOffset = 29; dayOffset >= 0; dayOffset--) {
            LocalDate date = today.minusDays(dayOffset);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            if (holidays.contains(date)) continue;

            for (int i = 0; i < employees.size(); i++) {
                Employee emp = employees.get(i);
                String recordId = UUID.nameUUIDFromBytes((emp.getId() + ":" + date).getBytes(StandardCharsets.UTF_8)).toString();
                if (attendanceRepository.existsById(recordId)) continue;
                if (attendanceRepository.findByEmployeeIdAndDate(emp.getId(), date).isPresent()) continue;

                // Skip ~12% of employee-days naturally (unrecorded/absent day)
                int roll = rng.nextInt(100);
                if (roll < 8) continue;

                AttendanceStatus status;
                List<AttendanceSession> sessions = new ArrayList<>();
                Instant firstIn = null;
                Instant lastOut = null;

                if (roll < 15) {
                    status = AttendanceStatus.ABSENT;
                } else if (roll < 22) {
                    status = AttendanceStatus.HALF_DAY;
                    firstIn = atIst(date, 9, 30 + rng.nextInt(20));
                    lastOut = atIst(date, 13, 30 + rng.nextInt(20));
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, firstIn, lastOut));
                } else if (roll < 30) {
                    status = AttendanceStatus.WFH;
                    firstIn = atIst(date, 9, rng.nextInt(45));
                    lastOut = dayOffset == 0 && i % 3 == 0 ? null : atIst(date, 18, rng.nextInt(30));
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, firstIn, lastOut));
                } else if (roll < 42) {
                    // Late arrival + normal/early departure
                    status = AttendanceStatus.PRESENT;
                    firstIn = atIst(date, 10, 15 + rng.nextInt(40));
                    lastOut = atIst(date, 17 + (rng.nextBoolean() ? 1 : 0), 30 + rng.nextInt(25));
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, firstIn, lastOut));
                } else if (roll < 50) {
                    // Multiple check-in / check-out sessions
                    status = AttendanceStatus.PRESENT;
                    Instant s1In = atIst(date, 9, 10 + rng.nextInt(15));
                    Instant s1Out = atIst(date, 13, rng.nextInt(15));
                    Instant s2In = atIst(date, 14, rng.nextInt(15));
                    Instant s2Out = atIst(date, 18, 20 + rng.nextInt(25));
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, s1In, s1Out));
                    sessions.add(new AttendanceSession("tn-sess-2-" + emp.getId() + "-" + date, s2In, s2Out));
                    firstIn = s1In;
                    lastOut = s2Out;
                } else if (roll < 54 && dayOffset > 0) {
                    // Missing checkout example
                    status = AttendanceStatus.PRESENT;
                    firstIn = atIst(date, 9, 20 + rng.nextInt(25));
                    lastOut = null;
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, firstIn, null));
                } else {
                    status = AttendanceStatus.PRESENT;
                    firstIn = atIst(date, 9, rng.nextInt(30));
                    lastOut = dayOffset == 0 && i % 4 == 0 ? null : atIst(date, 18, rng.nextInt(35));
                    sessions.add(new AttendanceSession("tn-sess-1-" + emp.getId() + "-" + date, firstIn, lastOut));
                }

                attendanceRepository.save(AttendanceRecord.builder()
                        .id(recordId)
                        .employeeId(emp.getId())
                        .employeeName(emp.getName())
                        .date(date)
                        .checkIn(firstIn)
                        .checkOut(lastOut)
                        .status(status)
                        .sessions(sessions)
                        .version(1L)
                        .build());
                created++;
            }
        }
        return created;
    }

    private int seedAttendanceCorrections(List<Employee> employees, LocalDate today) {
        int created = 0;
        String[] reasons = {
                "Forgot to check in due to client call",
                "Badge scanner issue at office entrance",
                "Biometric sync delay",
                "Worked remotely before check-in",
                "System reboot during morning login",
                "Forgot to record evening checkout"
        };
        for (int i = 0; i < 6; i++) {
            String id = "tn-corr-" + (i + 1);
            if (correctionRepository.existsById(id)) continue;
            Employee emp = employees.get(i * 7);
            LocalDate date = previousWeekday(today.minusDays(i + 2));
            correctionRepository.save(AttendanceCorrectionRequest.builder()
                    .id(id)
                    .employeeId(emp.getId())
                    .employeeName(emp.getName())
                    .attendanceDate(date)
                    .requestedCheckIn(atIst(date, 9, 15))
                    .requestedCheckOut(atIst(date, 18, 10))
                    .reason(reasons[i])
                    .status(i < 3 ? "PENDING" : "APPROVED")
                    .submittedAt(Instant.now().minusSeconds((i + 1) * 86400L))
                    .build());
            created++;
        }
        return created;
    }

    private int seedLeaves(List<Employee> employees, List<Employee> managers, LocalDate today) {
        int created = 0;
        LeaveType[] types = { LeaveType.CASUAL, LeaveType.SICK, LeaveType.EARNED, LeaveType.CASUAL, LeaveType.UNPAID };
        String[] reasons = {
                "Family wedding function",
                "Viral fever and rest",
                "Annual family vacation",
                "Personal bank work",
                "Dental appointment",
                "Home relocation",
                "Festival travel"
        };

        // 25 leave requests:
        //  0..4   : PENDING_MANAGER (1 per Manager!)
        //  5..9   : PENDING_HR (Manager approved, ready for HR!)
        // 10..16  : APPROVED (Manager + HR approved)
        // 17..20  : REJECTED_BY_MANAGER
        // 21..24  : REJECTED_BY_HR
        for (int i = 0; i < 25; i++) {
            String id = "tn-leave-" + (i + 1);
            if (leaveRepository.existsById(id)) continue;

            int deptIdx = i % 5;
            int empIdx = deptIdx * 10 + (i / 5);
            Employee emp = employees.get(empIdx);
            Employee mgr = managers.get(deptIdx);
            LeaveType type = types[i % types.length];
            String reason = reasons[i % reasons.length];

            LeaveStatus status;
            Instant submittedAt = Instant.now().minusSeconds((26 - i) * 43200L);
            LocalDate start = i < 10 ? today.plusDays(2 + (i % 7)) : today.minusDays(5 + (i % 15));
            LocalDate end = start.plusDays(i % 3 == 0 ? 1 : 0);

            LeaveRequest.LeaveRequestBuilder b = LeaveRequest.builder()
                    .id(id)
                    .employeeId(emp.getId())
                    .employeeName(emp.getName())
                    .department(emp.getDepartment())
                    .type(type)
                    .startDate(start)
                    .endDate(end)
                    .reason(reason)
                    .halfDay(i % 7 == 0)
                    .submittedAt(submittedAt)
                    .managerId(mgr.getId())
                    .managerName(mgr.getName());

            List<LeaveRequest.AuditEntry> audit = new ArrayList<>();
            audit.add(LeaveRequest.AuditEntry.builder()
                    .action("SUBMITTED").fromStatus(null).toStatus("PENDING_MANAGER")
                    .actorId(emp.getUserId()).actorEmail(emp.getEmail()).actorName(emp.getName()).actorRole("EMPLOYEE")
                    .remarks(reason).timestamp(submittedAt).build());

            if (i < 5) {
                status = LeaveStatus.PENDING_MANAGER;
            } else if (i < 10) {
                status = LeaveStatus.PENDING_HR;
                Instant mgrAt = submittedAt.plusSeconds(7200);
                b.managerDecision("APPROVED").managerApprovedAt(mgrAt).managerRemarks("Approved; team coverage arranged.");
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("MANAGER_APPROVED").fromStatus("PENDING_MANAGER").toStatus("PENDING_HR")
                        .actorId(mgr.getUserId()).actorEmail(mgr.getEmail()).actorName(mgr.getName()).actorRole("MANAGER")
                        .remarks("Approved; team coverage arranged.").timestamp(mgrAt).build());
            } else if (i < 17) {
                status = LeaveStatus.APPROVED;
                Instant mgrAt = submittedAt.plusSeconds(7200);
                Instant hrAt = mgrAt.plusSeconds(10800);
                b.managerDecision("APPROVED").managerApprovedAt(mgrAt).managerRemarks("Approved at manager level.")
                        .hrApprovedBy("hr1@technova.test").hrApprovedById("tn-user-hr-1").hrApprovedAt(hrAt)
                        .hrRemarks("Final HR approval granted.").approvedBy("hr1@technova.test");
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("MANAGER_APPROVED").fromStatus("PENDING_MANAGER").toStatus("PENDING_HR")
                        .actorId(mgr.getUserId()).actorEmail(mgr.getEmail()).actorName(mgr.getName()).actorRole("MANAGER")
                        .remarks("Approved at manager level.").timestamp(mgrAt).build());
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("HR_APPROVED").fromStatus("PENDING_HR").toStatus("APPROVED")
                        .actorId("tn-user-hr-1").actorEmail("hr1@technova.test").actorName("HR Team").actorRole("HR")
                        .remarks("Final HR approval granted.").timestamp(hrAt).build());
            } else if (i < 21) {
                status = LeaveStatus.REJECTED_BY_MANAGER;
                Instant mgrAt = submittedAt.plusSeconds(7200);
                b.managerDecision("REJECTED").managerRejectedAt(mgrAt).managerRemarks("Critical project deadline on these dates.");
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("MANAGER_REJECTED").fromStatus("PENDING_MANAGER").toStatus("REJECTED_BY_MANAGER")
                        .actorId(mgr.getUserId()).actorEmail(mgr.getEmail()).actorName(mgr.getName()).actorRole("MANAGER")
                        .remarks("Critical project deadline on these dates.").timestamp(mgrAt).build());
            } else {
                status = LeaveStatus.REJECTED_BY_HR;
                Instant mgrAt = submittedAt.plusSeconds(7200);
                Instant hrAt = mgrAt.plusSeconds(10800);
                b.managerDecision("APPROVED").managerApprovedAt(mgrAt).managerRemarks("Forwarded to HR.")
                        .hrApprovedBy("hr2@technova.test").hrApprovedById("tn-user-hr-2").hrRejectedAt(hrAt)
                        .hrRemarks("Insufficient documentation / policy conflict.");
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("MANAGER_APPROVED").fromStatus("PENDING_MANAGER").toStatus("PENDING_HR")
                        .actorId(mgr.getUserId()).actorEmail(mgr.getEmail()).actorName(mgr.getName()).actorRole("MANAGER")
                        .remarks("Forwarded to HR.").timestamp(mgrAt).build());
                audit.add(LeaveRequest.AuditEntry.builder()
                        .action("HR_REJECTED").fromStatus("PENDING_HR").toStatus("REJECTED_BY_HR")
                        .actorId("tn-user-hr-2").actorEmail("hr2@technova.test").actorName("HR Team").actorRole("HR")
                        .remarks("Insufficient documentation / policy conflict.").timestamp(hrAt).build());
            }

            leaveRepository.save(b.status(status).auditTrail(audit).version(1L).build());
            created++;
        }
        return created;
    }

    private int seedWfh(List<Employee> employees, LocalDate today) {
        int created = 0;
        String[] reasons = {
                "Internet installation at home",
                "Minor personal errand in morning",
                "Recovering from cold",
                "Focused sprint work",
                "Plumbing repair scheduled"
        };
        for (int i = 0; i < 12; i++) {
            String id = "tn-wfh-" + (i + 1);
            if (wfhRepository.existsById(id)) continue;
            Employee emp = employees.get((i * 4) % employees.size());
            String status = i < 4 ? "PENDING" : (i < 9 ? "APPROVED" : "REJECTED");
            LocalDate start = i < 4 ? today.plusDays(i + 1) : today.minusDays(i);
            wfhRepository.save(WorkFromHomeRequest.builder()
                    .id(id).employeeId(emp.getId()).employeeName(emp.getName())
                    .startDate(start).endDate(start)
                    .reason(reasons[i % reasons.length])
                    .remarks("Submitted via portal")
                    .status(status)
                    .submittedAt(Instant.now().minusSeconds((13 - i) * 36000L))
                    .reviewerComments("PENDING".equals(status) ? null : ("APPROVED".equals(status) ? "Approved by HR" : "On-site presence needed"))
                    .build());
            created++;
        }
        return created;
    }

    private int seedCompensation(List<Employee> employees, LocalDate today) {
        int created = 0;
        for (int i = 0; i < 10; i++) {
            String id = "tn-comp-" + (i + 1);
            if (compensationRepository.existsById(id)) continue;
            Employee emp = employees.get((i * 5) % employees.size());
            LocalDate weekend = previousWeekend(today.minusDays(i * 3L + 2));
            if (compensationRepository.existsByEmployeeIdAndWorkDate(emp.getId(), weekend)) continue;

            CompensationStatus status = i < 3 ? CompensationStatus.PENDING : (i < 7 ? CompensationStatus.APPROVED : CompensationStatus.REJECTED);
            Instant in = atIst(weekend, 10, 0);
            Instant out = atIst(weekend, 17, 30);
            Instant submitted = Instant.now().minusSeconds((12 - i) * 86400L);

            compensationRepository.save(CompensationRequest.builder()
                    .id(id).employeeId(emp.getId()).employeeName(emp.getName())
                    .workDate(weekend).dayType(CompensationDayType.WEEKLY_OFF)
                    .verifiedCheckIn(in).verifiedCheckOut(out).verifiedWorkedMinutes(450)
                    .compensationType(i % 2 == 0 ? "COMP_OFF" : "OVERTIME_PAY")
                    .reason("Production deployment / weekend support")
                    .status(status)
                    .reviewedBy(status == CompensationStatus.PENDING ? null : "hr1@technova.test")
                    .reviewerComments(status == CompensationStatus.PENDING ? null : (status == CompensationStatus.APPROVED ? "Verified weekend work" : "Hours below policy threshold"))
                    .submittedAt(submitted).updatedAt(submitted)
                    .reviewedAt(status == CompensationStatus.PENDING ? null : submitted.plusSeconds(14400))
                    .version(1L)
                    .build());
            created++;
        }
        return created;
    }

    private int seedHrRecords(List<Employee> allStaff, List<Employee> managers, List<Employee> employees, List<LocalDate> holidayDates) {
        int created = 0;
        // Announcements (4)
        created += ensureHr("tn-hr-ann-1", "announcements", map("title", "Q4 Townhall Meeting", "details", "Company-wide townhall scheduled next Friday at 4:00 PM IST."));
        created += ensureHr("tn-hr-ann-2", "announcements", map("title", "Annual Health Checkup Drive", "details", "Free annual health screening available for all TechNova employees."));
        created += ensureHr("tn-hr-ann-3", "announcements", map("title", "Updated Hybrid Work Policy", "details", "Up to 2 WFH days per week permitted with prior approval."));
        created += ensureHr("tn-hr-ann-4", "announcements", map("title", "Year-End Holiday Schedule", "details", "Office remains closed on listed public holidays."));

        // Holidays (5)
        String[] holidayNames = { "Foundation Day", "Festival Holiday", "New Year Holiday", "Republic Day", "Spring Festival" };
        for (int i = 0; i < 5; i++) {
            created += ensureHr("tn-hr-hol-" + (i + 1), "holidays", map("title", holidayNames[i], "date", holidayDates.get(i).toString()));
        }

        // Policies (4)
        created += ensureHr("tn-hr-pol-1", "policies", map("title", "Leave & Absence Policy", "details", "All leaves require two-level approval: Manager first, then HR."));
        created += ensureHr("tn-hr-pol-2", "policies", map("title", "Work From Home Policy", "details", "WFH requests should be submitted at least 24 hours in advance."));
        created += ensureHr("tn-hr-pol-3", "policies", map("title", "Code of Conduct", "details", "Professional workplace ethics and data security standards."));
        created += ensureHr("tn-hr-pol-4", "policies", map("title", "Overtime & Comp-Off Policy", "details", "Weekend work over 6 hours qualifies for comp-off review."));

        // Leave Configurations (3)
        created += ensureHr("tn-hr-lcfg-1", "leave-config", map("title", "Casual Leave", "leaveType", "CASUAL", "annualAllocation", 12, "paid", true));
        created += ensureHr("tn-hr-lcfg-2", "leave-config", map("title", "Sick Leave", "leaveType", "SICK", "annualAllocation", 10, "paid", true));
        created += ensureHr("tn-hr-lcfg-3", "leave-config", map("title", "Earned Leave", "leaveType", "EARNED", "annualAllocation", 15, "paid", true));

        // Leave Balances (55 — 1 per manager + employee)
        for (int i = 0; i < allStaff.size(); i++) {
            Employee s = allStaff.get(i);
            created += ensureHr("tn-hr-lbal-" + s.getId(), "leave-balances", map(
                    "title", s.getName() + " Leave Balance",
                    "employeeId", s.getId(),
                    "leaveType", "CASUAL",
                    "balance", 6 + (i % 7)
            ));
        }

        // WFH Configs (2)
        created += ensureHr("tn-hr-wcfg-1", "wfh-config", map("title", "Standard Hybrid WFH", "monthlyLimit", 8, "approvalRequired", true));
        created += ensureHr("tn-hr-wcfg-2", "wfh-config", map("title", "Emergency WFH Rule", "monthlyLimit", 4, "approvalRequired", true));

        // Overtime (8)
        for (int i = 0; i < 8; i++) {
            Employee e = employees.get(i * 6);
            created += ensureHr("tn-hr-ot-" + (i + 1), "overtime-requests", map(
                    "title", "Overtime - " + e.getName(),
                    "employeeId", e.getId(),
                    "date", LocalDate.now(BUSINESS_ZONE).minusDays(i + 2).toString(),
                    "hours", 2 + (i % 3),
                    "status", i < 3 ? "PENDING" : "APPROVED"
            ));
        }

        // Daily Activities (8)
        for (int i = 0; i < 8; i++) {
            Employee e = employees.get(i * 5 + 1);
            created += ensureHr("tn-hr-act-" + (i + 1), "activities", map(
                    "title", "Daily Update - " + e.getName(),
                    "employeeId", e.getId(),
                    "date", LocalDate.now(BUSINESS_ZONE).minusDays(i % 5).toString(),
                    "hours", 8,
                    "progress", "On Track"
            ));
        }

        // Timesheets (5 — 1 per manager)
        for (int i = 0; i < managers.size(); i++) {
            Employee m = managers.get(i);
            Employee e = employees.get(i * 10);
            created += ensureHr("tn-hr-ts-" + (i + 1), "timesheets", map(
                    "title", m.getDepartment() + " Weekly Timesheet",
                    "employeeId", e.getId(),
                    "managerId", m.getId(),
                    "period", "Current Week"
            ));
        }

        // Performance (10)
        for (int i = 0; i < 10; i++) {
            Employee e = employees.get(i * 5);
            created += ensureHr("tn-hr-perf-" + (i + 1), "performance", map(
                    "title", "Performance Review - " + e.getName(),
                    "employeeId", e.getId(),
                    "period", "Q4 2026",
                    "attendancePercent", 85 + (i % 14),
                    "activityCompletion", 82 + (i % 16)
            ));
        }

        // Documents (8)
        for (int i = 0; i < 8; i++) {
            Employee e = employees.get(i * 6 + 2);
            created += ensureHr("tn-hr-doc-" + (i + 1), "documents", map(
                    "title", "Employment Letter - " + e.getName(),
                    "employeeId", e.getId(),
                    "documentType", i % 2 == 0 ? "Offer Letter" : "Experience Letter"
            ));
        }

        // Recruitment / Jobs (3)
        created += ensureHr("tn-hr-job-1", "jobs", map("title", "Senior Java Developer", "department", "Information Technology", "status", "OPEN", "location", "Bengaluru"));
        created += ensureHr("tn-hr-job-2", "jobs", map("title", "Digital Marketing Lead", "department", "Marketing & Sales", "status", "OPEN", "location", "Mumbai"));
        created += ensureHr("tn-hr-job-3", "jobs", map("title", "Senior Financial Analyst", "department", "Finance & Accounts", "status", "OPEN", "location", "Hyderabad"));

        return created;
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

    private Instant atIst(LocalDate date, int hour, int minute) {
        return ZonedDateTime.of(date.getYear(), date.getMonthValue(), date.getDayOfMonth(), hour, minute, 0, 0, BUSINESS_ZONE).toInstant();
    }

    private LocalDate previousWeekday(LocalDate date) {
        LocalDate d = date;
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.minusDays(1);
        }
        return d;
    }

    private LocalDate previousWeekend(LocalDate date) {
        LocalDate d = date;
        while (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
            d = d.minusDays(1);
        }
        return d;
    }
}
