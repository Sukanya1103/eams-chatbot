package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.dto.request.RegisterEmployeeRequest;
import com.eams.eams_chatbot.dto.response.EmployeeResponse;
import com.eams.eams_chatbot.model.Employee;
import com.eams.eams_chatbot.model.User;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import com.eams.eams_chatbot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.security.SecureRandom;
import java.util.List;
import java.time.Instant;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    public EmployeeResponse registerEmployee(RegisterEmployeeRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists");
        }
        validateManager(request.getManagerId(), null);

        String temporaryPassword = generateTemporaryPassword();

        // Employee created first (without userId yet) so we have its id to
        // link back from User — then patched with the userId once User exists.
        Employee employee = Employee.builder()
                .name(request.getName())
                .email(request.getEmail())
                .designation(request.getDesignation())
                .department(request.getDepartment())
                .managerId(request.getManagerId())
                .dateOfJoining(request.getDateOfJoining())
                .contactNumber(request.getContactNumber())
                .build();
        employee = employeeRepository.save(employee);

        User user = User.builder()
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(temporaryPassword))
                .role(request.getRole())
                .employeeId(employee.getId())
                .active(true)
                .build();
        user = userRepository.save(user);

        employee.setUserId(user.getId());
        employee = employeeRepository.save(employee);

        return EmployeeResponse.builder()
                .employeeId(employee.getId())
                .userId(user.getId())
                .name(employee.getName())
                .email(employee.getEmail())
                .role(user.getRole())
                .designation(employee.getDesignation())
                .department(employee.getDepartment())
                .managerId(employee.getManagerId())
                .dateOfJoining(employee.getDateOfJoining())
                .contactNumber(employee.getContactNumber())
                .active(user.isActive())
                .temporaryPassword(temporaryPassword)
                .build();
    }

    public EmployeeResponse updateEmployee(String employeeId, RegisterEmployeeRequest request) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
        User user = userRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Employee account is missing its user record"));

        String email = request.getEmail().trim();
        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists");
        }
        validateManager(request.getManagerId(), employeeId);

        employee.setName(request.getName().trim());
        employee.setEmail(email);
        employee.setDesignation(request.getDesignation().trim());
        employee.setDepartment(request.getDepartment().trim());
        employee.setManagerId(request.getManagerId());
        employee.setDateOfJoining(request.getDateOfJoining());
        employee.setContactNumber(request.getContactNumber());
        user.setEmail(email);
        user.setRole(request.getRole());
        employeeRepository.save(employee);
        userRepository.save(user);
        return toEmployeeResponse(employee);
    }

    public void deleteEmployee(String employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
        if (!employeeRepository.findByManagerId(employeeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reassign this employee's direct reports before deleting the account");
        }
        userRepository.findByEmployeeId(employeeId).ifPresent(userRepository::delete);
        employeeRepository.delete(employee);
    }

    public EmployeeResponse promoteToManager(String employeeId, String managerId, List<String> directReportIds, String promotedBy) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
        User user = userRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Employee account is missing its user record"));
        if (!user.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive employees cannot be promoted");
        if (user.getRole() != com.eams.eams_chatbot.enums.Role.EMPLOYEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only employees can be promoted to Manager");
        }
        if (managerId != null && !managerId.isBlank()) validateManager(managerId, employeeId);
        String previousDesignation = employee.getDesignation();
        employee.setDesignation("Manager");
        employee.setManagerId(managerId == null || managerId.isBlank() ? null : managerId);
        if (employee.getPromotionHistory() == null) employee.setPromotionHistory(new ArrayList<>());
        employee.getPromotionHistory().add(Employee.PromotionRecord.builder()
                .fromDesignation(previousDesignation).toDesignation("Manager")
                .promotedBy(promotedBy).promotedAt(Instant.now()).build());
        user.setRole(com.eams.eams_chatbot.enums.Role.MANAGER);
        employeeRepository.save(employee);
        userRepository.save(user);
        if (directReportIds != null) for (String reportId : directReportIds.stream().distinct().toList()) {
            if (reportId.equals(employeeId)) continue;
            Employee report = employeeRepository.findById(reportId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "A selected employee was not found"));
            report.setManagerId(employeeId);
            employeeRepository.save(report);
        }
        return toEmployeeResponse(employee);
    }

    private void validateManager(String managerId, String employeeId) {
        if (managerId == null || managerId.isBlank()) return;
        if (managerId.equals(employeeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An employee cannot be their own manager");
        }
        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected manager was not found"));
        User managerUser = userRepository.findByEmployeeId(manager.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected manager has no account"));
        if (managerUser.getRole() != com.eams.eams_chatbot.enums.Role.MANAGER
                && managerUser.getRole() != com.eams.eams_chatbot.enums.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected employee is not a manager");
        }
    }

    public List<EmployeeResponse> getEmployees() {
        return employeeRepository.findAll().stream()
                .map(this::toEmployeeResponse)
                .toList();
    }

    private EmployeeResponse toEmployeeResponse(Employee employee) {
        User user = userRepository.findByEmployeeId(employee.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Employee account is missing its user record"
                ));

        return EmployeeResponse.builder()
                .employeeId(employee.getId())
                .userId(user.getId())
                .name(employee.getName())
                .email(employee.getEmail())
                .role(user.getRole())
                .designation(employee.getDesignation())
                .department(employee.getDepartment())
                .managerId(employee.getManagerId())
                .dateOfJoining(employee.getDateOfJoining())
                .contactNumber(employee.getContactNumber())
                .active(user.isActive())
                .promotionHistory(employee.getPromotionHistory())
                .build();
    }

    private String generateTemporaryPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
