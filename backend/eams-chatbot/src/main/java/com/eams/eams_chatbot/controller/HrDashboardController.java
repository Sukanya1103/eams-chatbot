package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.dto.response.HrDashboardResponse;
import com.eams.eams_chatbot.service.HrDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hr/dashboard")
@RequiredArgsConstructor
public class HrDashboardController {
    private final HrDashboardService dashboardService;

    @GetMapping
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public HrDashboardResponse getDashboard() {
        return dashboardService.getDashboard();
    }
}
