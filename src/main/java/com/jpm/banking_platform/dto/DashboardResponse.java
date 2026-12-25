package com.jpm.banking_platform.dto;

public record DashboardResponse(
        AccountResponse account,
        TransactionAnalyticsResponse analytics
) {
}