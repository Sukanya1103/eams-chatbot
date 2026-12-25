package com.eams.eams_chatbot.dto.response;

import lombok.Builder;
import lombok.Value;
import java.util.List;

@Value
@Builder
public class HrDashboardResponse {
    long totalEmployees;
    long activeEmployees;
    long inactiveEmployees;
    long employeesPresentToday;
    long employeesAbsentToday;
    long employeesOnLeave;
    long employeesWorkingFromHome;
    long pendingLeaveRequests;
    long pendingCompOffRequests;
    long pendingWorkFromHomeRequests;
    List<DepartmentCount> departments;

    @Value
    @Builder
    public static class DepartmentCount {
        String department;
        long employees;
    }
}
