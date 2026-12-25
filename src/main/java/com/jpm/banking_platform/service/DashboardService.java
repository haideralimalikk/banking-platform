package com.jpm.banking_platform.service;

import java.util.concurrent.CompletableFuture;

import com.jpm.banking_platform.dto.DashboardResponse;

public interface DashboardService {

    CompletableFuture<DashboardResponse> getDashboard(
            String accountNumber
    );
}