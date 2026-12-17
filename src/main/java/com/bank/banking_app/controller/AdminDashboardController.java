package com.bank.banking_app.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.AdminDashboardResponse;
import com.bank.banking_app.service.AdminDashboardService;

@RestController
@RequestMapping("/api/admin")
public class AdminDashboardController {

    private final AdminDashboardService
        adminDashboardService;

    public AdminDashboardController(
            AdminDashboardService
                adminDashboardService) {

        this.adminDashboardService =
            adminDashboardService;
    }

    @GetMapping("/dashboard")
    public AdminDashboardResponse getDashboard() {

        return adminDashboardService
            .getDashboard();
    }
}
