package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.model.HrRecord;
import com.eams.eams_chatbot.service.HrRecordService;
import com.eams.eams_chatbot.security.UserPrincipal;
import com.eams.eams_chatbot.repository.EmployeeRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController @RequestMapping("/api/hr/records") @RequiredArgsConstructor
public class HrRecordController {
    private final HrRecordService service;
    private final EmployeeRepository employees;

    @GetMapping("/{kind}")
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public List<HrRecord> list(@PathVariable String kind) { return service.list(kind); }

    @GetMapping("/public/{kind}")
    public List<HrRecord> listPublished(@PathVariable String kind, @AuthenticationPrincipal UserPrincipal caller) {
        String department = caller.getEmployeeId() == null ? null : employees.findById(caller.getEmployeeId()).map(com.eams.eams_chatbot.model.Employee::getDepartment).orElse(null);
        return service.list(kind).stream().filter(item -> {
            Object visibility = item.getData().get("visibility");
            Object rawTargets = item.getData().get("targets");
            List<String> targets = rawTargets instanceof List<?> values ? values.stream().map(String::valueOf).toList() : List.of();
            if ("announcements".equals(kind)) {
                String scope = String.valueOf(visibility == null ? "All Employees" : visibility);
                if (scope.equals("Managers") && caller.getRole() != com.eams.eams_chatbot.enums.Role.MANAGER) return false;
                if (scope.equals("Departments") && (department == null || !targets.contains(department))) return false;
                if (scope.equals("Specific Employees") && !targets.contains(caller.getEmployeeId())) return false;
            }
            if ("holidays".equals(kind)) {
                Object rawDepartments = item.getData().get("departments");
                List<String> departments = rawDepartments instanceof List<?> values ? values.stream().map(String::valueOf).toList() : List.of();
                if (!departments.isEmpty() && (department == null || !departments.contains(department))) return false;
            }
            Object enabled = "policies".equals(kind) ? item.getData().get("active") : item.getData().get("published");
            if (!Boolean.TRUE.equals(enabled)) return false;
            Object start = item.getData().get("publishAt");
            if (start instanceof String value && !value.isBlank()) {
                try { if (java.time.LocalDateTime.parse(value).isAfter(java.time.LocalDateTime.now())) return false; }
                catch (java.time.format.DateTimeParseException ignored) { return false; }
            }
            Object expiry = item.getData().get("expiresAt");
            if (expiry instanceof String value && !value.isBlank()) {
                try { if (!java.time.LocalDateTime.parse(value).isAfter(java.time.LocalDateTime.now())) return false; }
                catch (java.time.format.DateTimeParseException ignored) { return false; }
            }
            return true;
        }).toList();
    }

    @PostMapping("/{kind}") @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public HrRecord create(@PathVariable String kind, @RequestBody Map<String, Object> data) { return service.create(kind, data); }

    @PutMapping("/{kind}/{id}") @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public HrRecord update(@PathVariable String kind, @PathVariable String id, @RequestBody Map<String, Object> data) { return service.update(kind, id, data); }

    @DeleteMapping("/{kind}/{id}") @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public void delete(@PathVariable String kind, @PathVariable String id) { service.delete(kind, id); }
}
