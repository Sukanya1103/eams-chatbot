package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.dto.request.ApplyWorkFromHomeRequest;
import com.eams.eams_chatbot.dto.request.ReviewCompensationRequest;
import com.eams.eams_chatbot.model.WorkFromHomeRequest;
import com.eams.eams_chatbot.security.UserPrincipal;
import com.eams.eams_chatbot.service.WorkFromHomeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/work-from-home") @RequiredArgsConstructor
public class WorkFromHomeController {
    private final WorkFromHomeService workFromHomeService;
    @GetMapping @PreAuthorize("hasRole('EMPLOYEE')") public List<WorkFromHomeRequest> list(@AuthenticationPrincipal UserPrincipal caller) {
        return workFromHomeService.list(caller);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('EMPLOYEE')")
    public WorkFromHomeRequest apply(@Valid @RequestBody ApplyWorkFromHomeRequest request,
                                     @AuthenticationPrincipal UserPrincipal caller) {
        return workFromHomeService.apply(request, caller);
    }

    @GetMapping("/requests")
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public List<WorkFromHomeRequest> listForHr() { return workFromHomeService.listForHr(); }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public WorkFromHomeRequest approve(@PathVariable String id,
                                       @Valid @RequestBody(required = false) ReviewCompensationRequest request,
                                       @AuthenticationPrincipal UserPrincipal caller) {
        return workFromHomeService.review(id, true, request == null ? null : request.getComments(), caller);
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public WorkFromHomeRequest reject(@PathVariable String id,
                                      @Valid @RequestBody(required = false) ReviewCompensationRequest request,
                                      @AuthenticationPrincipal UserPrincipal caller) {
        return workFromHomeService.review(id, false, request == null ? null : request.getComments(), caller);
    }
}
