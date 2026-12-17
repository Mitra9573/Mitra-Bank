package com.bank.banking_app.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.AdminDashboardResponse;
import com.bank.banking_app.repository.AdminDashboardRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class AdminDashboardService {

    private final AdminDashboardRepository
        adminDashboardRepository;

    private final CurrentUserService
        currentUserService;

    public AdminDashboardService(

            AdminDashboardRepository
                adminDashboardRepository,

            CurrentUserService
                currentUserService) {

        this.adminDashboardRepository =
            adminDashboardRepository;

        this.currentUserService =
            currentUserService;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {

        currentUserService.requireAdmin();

        return adminDashboardRepository
            .getDashboard();
    }
}
