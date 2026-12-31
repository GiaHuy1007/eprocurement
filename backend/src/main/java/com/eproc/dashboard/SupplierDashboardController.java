package com.eproc.dashboard;

import com.eproc.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/supplier/dashboard")
public class SupplierDashboardController {

    private final DashboardService dashboardService;

    public SupplierDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public SupplierDashboardResponse getDashboard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "true") boolean includeDemo) {
        return dashboardService.getSupplierDashboard(principal, includeDemo);
    }
}
