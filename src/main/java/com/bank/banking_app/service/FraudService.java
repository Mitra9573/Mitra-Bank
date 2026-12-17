package com.bank.banking_app.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.FraudAlertResponse;
import com.bank.banking_app.dto.FraudScanResponse;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.FraudRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class FraudService {

    private final FraudRepository fraudRepository;

    private final CurrentUserService currentUserService;

    private final FraudMonitoringJobService
        fraudMonitoringJobService;

    public FraudService(

            FraudRepository fraudRepository,

            CurrentUserService currentUserService,

            FraudMonitoringJobService
                fraudMonitoringJobService) {

        this.fraudRepository = fraudRepository;

        this.currentUserService = currentUserService;

        this.fraudMonitoringJobService =
            fraudMonitoringJobService;
    }

    // ==========================================
    // MANUAL ADMIN SCAN
    // ==========================================

    public FraudScanResponse scan() {

        currentUserService.requireAdmin();

        return fraudMonitoringJobService
            .runMonitoring();
    }

    // ==========================================
    // GET ALERTS
    // ==========================================

    @Transactional(readOnly = true)
    public List<FraudAlertResponse> getAlerts(

            int page,
            int size) {

        currentUserService.requireAdmin();

        if (page < 0 || size < 1 || size > 100) {

            throw new BusinessException(
                "Invalid pagination parameters",
                HttpStatus.BAD_REQUEST
            );
        }

        return fraudRepository.findAll(

            size,

            (long) page * size
        );
    }

    // ==========================================
    // REVIEW ALERT
    // ==========================================

    @Transactional
    public void reviewAlert(Long alertId) {

        currentUserService.requireAdmin();

        if (alertId == null || alertId <= 0) {

            throw new BusinessException(
                "Invalid alert ID",
                HttpStatus.BAD_REQUEST
            );
        }

        int updatedRows =
            fraudRepository.markAsReviewed(
                alertId
            );

        if (updatedRows == 0
                && !fraudRepository.existsById(alertId)) {

            throw new BusinessException(
                "Fraud alert not found",
                HttpStatus.NOT_FOUND
            );
        }
    }
}
