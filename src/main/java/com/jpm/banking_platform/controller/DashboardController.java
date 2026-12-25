package com.jpm.banking_platform.controller;

import java.util.concurrent.CompletableFuture;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jpm.banking_platform.dto.DashboardResponse;
import com.jpm.banking_platform.service.DashboardService;

@RestController
@RequestMapping("/api/accounts")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/{accountNumber}/dashboard")
    public CompletableFuture<ResponseEntity<DashboardResponse>> getDashboard(
            @PathVariable String accountNumber) {

        return dashboardService.getDashboard(accountNumber)
                .thenApply(response -> ResponseEntity.ok(response));
    }
}