package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.response.HrDashboardResponse;
import com.eams.eams_chatbot.enums.CompensationStatus;
import com.eams.eams_chatbot.enums.LeaveStatus;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.model.AttendanceRecord;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.LeaveRequest;
import com.eams.eams_chatbot.model.WorkFromHomeRequest;
import com.eams.eams_chatbot.repository.AttendanceRecordRepository;
import com.eams.eams_chatbot.repository.CompensationRequestRepository;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.LeaveRequestRepository;
import com.eams.eams_chatbot.repository.WorkFromHomeRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HrDashboardService {
    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final LeaveRequestRepository leaveRepository;
    private final WorkFromHomeRequestRepository wfhRepository;
    private final CompensationRequestRepository compensationRepository;

    public HrDashboardResponse getDashboard() {
        List<Employee> employees = employeeRepository.findAll();
        List<AttendanceRecord> attendance = attendanceRepository.findAllByOrderByDateDesc();
        List<LeaveRequest> leaves = leaveRepository.findAllByOrderBySubmittedAtDesc();
        List<WorkFromHomeRequest> wfh = wfhRepository.findAllByOrderBySubmittedAtDesc();
        LocalDate today = LocalDate.now();

        Map<String, Long> byDepartment = employees.stream()
                .filter(employee -> employee.getDepartment() != null && !employee.getDepartment().isBlank())
                .collect(Collectors.groupingBy(Employee::getDepartment, Collectors.counting()));
        List<HrDashboardResponse.DepartmentCount> departments = byDepartment.entrySet().stream()
                .map(entry -> HrDashboardResponse.DepartmentCount.builder().department(entry.getKey()).employees(entry.getValue()).build())
                .sorted((a, b) -> Long.compare(b.getEmployees(), a.getEmployees()))
                .toList();

        long active = employees.stream().filter(employee -> employee.getUserId() != null).count();
        long present = attendance.stream().filter(record -> today.equals(record.getDate()) && record.getStatus() != null
                && record.getStatus().name().equals("PRESENT")).map(AttendanceRecord::getEmployeeId).distinct().count();
        long onLeave = leaves.stream().filter(leave -> leave.getStatus() == LeaveStatus.APPROVED
                && leave.getStartDate() != null && leave.getEndDate() != null
                && !today.isBefore(leave.getStartDate()) && !today.isAfter(leave.getEndDate()))
                .map(LeaveRequest::getEmployeeId).distinct().count();
        long remote = wfh.stream().filter(request -> "APPROVED".equalsIgnoreCase(request.getStatus())
                && request.getStartDate() != null && request.getEndDate() != null
                && !today.isBefore(request.getStartDate()) && !today.isAfter(request.getEndDate()))
                .map(WorkFromHomeRequest::getEmployeeId).distinct().count();
        long pendingWfh = wfh.stream().filter(request -> "PENDING".equalsIgnoreCase(request.getStatus())).count();

        return HrDashboardResponse.builder()
                .totalEmployees(employees.size()).activeEmployees(active).inactiveEmployees(employees.size() - active)
                .employeesPresentToday(present).employeesAbsentToday(Math.max(0, active - present - onLeave - remote))
                .employeesOnLeave(onLeave).employeesWorkingFromHome(remote)
                .pendingLeaveRequests(leaves.stream().filter(leave -> leave.getStatus() == LeaveStatus.PENDING_HR).count())
                .pendingCompOffRequests(compensationRepository.findByStatusOrderBySubmittedAtDesc(CompensationStatus.PENDING).size())
                .pendingWorkFromHomeRequests(pendingWfh).departments(departments).build();
    }
}
