package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.dto.request.RegisterEmployeeRequest;
import com.eams.eams_chatbot.dto.request.UpdateMyProfileRequest;
import com.eams.eams_chatbot.dto.response.EmployeeResponse;
import com.eams.eams_chatbot.dto.response.MyProfileResponse;
import com.eams.eams_chatbot.enums.Role;
import com.eams.eams_chatbot.service.EmployeeService;
import com.eams.eams_chatbot.service.MyProfileService;
import com.eams.eams_chatbot.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;
    private final MyProfileService myProfileService;

    @GetMapping("/me")
    public ResponseEntity<MyProfileResponse> myProfile(@AuthenticationPrincipal UserPrincipal caller) {
        return ResponseEntity.ok(myProfileService.getMyProfile(caller));
    }

    @PatchMapping("/me")
    public ResponseEntity<MyProfileResponse> updateMyProfile(
            @Valid @RequestBody UpdateMyProfileRequest request,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ResponseEntity.ok(myProfileService.updateMyProfile(caller, request));
    }

    // Only HR and Admin can register new employees — enforced here AND
    // this is the pattern every future protected endpoint should follow:
    // never rely on the frontend to hide a button as the only protection.
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    @PostMapping("/register")
    public ResponseEntity<EmployeeResponse> register(@Valid @RequestBody RegisterEmployeeRequest request,
                                                      @AuthenticationPrincipal UserPrincipal caller) {
        rejectAdminRoleForHr(request, caller);
        return ResponseEntity.ok(employeeService.registerEmployee(request));
    }

    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    @PutMapping("/{employeeId}")
    public ResponseEntity<EmployeeResponse> update(
            @PathVariable String employeeId,
            @Valid @RequestBody RegisterEmployeeRequest request,
            @AuthenticationPrincipal UserPrincipal caller) {
        rejectAdminRoleForHr(request, caller);
        return ResponseEntity.ok(employeeService.updateEmployee(employeeId, request));
    }

    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    @DeleteMapping("/{employeeId}")
    public ResponseEntity<Void> delete(@PathVariable String employeeId,
                                       @AuthenticationPrincipal UserPrincipal caller) {
        if (employeeId.equals(caller.getEmployeeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot delete your own account");
        }
        employeeService.deleteEmployee(employeeId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('HR', 'ADMIN', 'MANAGER')")
    @GetMapping
    public ResponseEntity<List<EmployeeResponse>> list(@AuthenticationPrincipal UserPrincipal caller) {
        return ResponseEntity.ok(employeeService.getEmployeesForCaller(caller));
    }

    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    @PatchMapping("/{employeeId}/promote-manager")
    public ResponseEntity<EmployeeResponse> promoteToManager(
            @PathVariable String employeeId,
            @RequestBody java.util.Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ResponseEntity.ok(employeeService.promoteToManager(employeeId, body.get("managerId"),
                body.containsKey("directReportIds") ? java.util.Arrays.asList(body.get("directReportIds").split(",")) : java.util.List.of(), caller.getEmployeeId()));
    }

    private void rejectAdminRoleForHr(RegisterEmployeeRequest request, UserPrincipal caller) {
        if (request.getRole() == Role.ADMIN && caller.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only an Admin can create or promote an Admin account");
        }
    }
}
