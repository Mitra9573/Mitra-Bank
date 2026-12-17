package com.bank.banking_app.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bank.banking_app.dto.FraudScanResponse;
import com.bank.banking_app.service.FraudMonitoringJobService;

@Component
public class FraudMonitoringScheduler {

    private static final Logger log =
        LoggerFactory.getLogger(
            FraudMonitoringScheduler.class
        );

    private final FraudMonitoringJobService
        fraudMonitoringJobService;

    @Value("${app.fraud.scheduler.enabled:false}")
    private boolean enabled;

    public FraudMonitoringScheduler(

            FraudMonitoringJobService
                fraudMonitoringJobService) {

        this.fraudMonitoringJobService =
            fraudMonitoringJobService;
    }

    @Scheduled(

        initialDelayString =
            "${app.fraud.scheduler.initial-delay-ms:60000}",

        fixedDelayString =
            "${app.fraud.scheduler.fixed-delay-ms:300000}"
    )
    public void monitorSuspiciousActivities() {

        if (!enabled) {

            return;
        }

        try {

            log.info(
                "Scheduled fraud monitoring started"
            );

            FraudScanResponse response =
                fraudMonitoringJobService
                    .runMonitoring();

            log.info(
                "Scheduled monitoring completed. New alerts: {}",
                response.totalNewAlerts()
            );

        } catch (Exception exception) {

            log.error(
                "Scheduled fraud monitoring failed. Error type: {}",
                exception.getClass().getSimpleName()
            );
        }
    }
}
