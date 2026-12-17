package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.FraudScanResponse;
import com.bank.banking_app.repository.FraudRepository;

@Service
public class FraudMonitoringJobService {

    private static final Logger log =
        LoggerFactory.getLogger(
            FraudMonitoringJobService.class
        );

    private final FraudRepository fraudRepository;

    @Value("${app.fraud.high-value-threshold:50000}")
    private BigDecimal highValueThreshold;

    @Value("${app.fraud.transfer-count-threshold:5}")
    private int transferCountThreshold;

    @Value("${app.fraud.transfer-window-minutes:10}")
    private int transferWindowMinutes;

    @Value("${app.fraud.login-failure-threshold:5}")
    private int loginFailureThreshold;

    @Value("${app.fraud.login-window-minutes:15}")
    private int loginWindowMinutes;

    public FraudMonitoringJobService(
            FraudRepository fraudRepository) {

        this.fraudRepository = fraudRepository;
    }

    @Transactional(
        isolation = Isolation.REPEATABLE_READ
    )
    public FraudScanResponse runMonitoring() {

        if (highValueThreshold.signum() <= 0
                || transferCountThreshold <= 0
                || transferWindowMinutes <= 0
                || loginFailureThreshold <= 0
                || loginWindowMinutes <= 0) {

            throw new IllegalStateException(
                "Invalid fraud monitoring configuration"
            );
        }

        int highValueAlerts =
            fraudRepository.detectHighValueTransactions(
                highValueThreshold
            );

        int frequentTransferAlerts =
            fraudRepository.detectFrequentTransfers(
                transferCountThreshold,
                transferWindowMinutes
            );

        int failedLoginAlerts =
            fraudRepository.detectRepeatedLoginFailures(
                loginFailureThreshold,
                loginWindowMinutes
            );

        int totalNewAlerts =
            highValueAlerts
            + frequentTransferAlerts
            + failedLoginAlerts;

        if (totalNewAlerts > 0) {

            log.warn(
                "Suspicious activity detected. New alerts: {}",
                totalNewAlerts
            );

        } else {

            log.info(
                "Fraud monitoring completed. No new alerts."
            );
        }

        return new FraudScanResponse(

            highValueAlerts,

            frequentTransferAlerts,

            failedLoginAlerts,

            totalNewAlerts,

            Instant.now()
        );
    }
}
