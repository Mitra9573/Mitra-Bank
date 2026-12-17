package com.bank.banking_app.dto;

import java.time.Instant;
import java.util.List;

public record IntegrityReportResponse(

    String overallStatus,

    int totalChecks,

    int passedChecks,

    int failedChecks,

    Instant checkedAt,

    List<IntegrityCheckResponse> checks

) {}
