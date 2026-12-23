package com.jpm.banking_platform.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import com.jpm.banking_platform.service.TransactionAnalyticsService;

@RestController
@RequestMapping("/api/accounts")
public class TransactionAnalyticsController {

    private final TransactionAnalyticsService analyticsService;

    public TransactionAnalyticsController(
            TransactionAnalyticsService analyticsService) {

        this.analyticsService = analyticsService;
    }

    @GetMapping("/{accountNumber}/analytics")
    public ResponseEntity<TransactionAnalyticsResponse> getAnalytics(
            @PathVariable("accountNumber") String accountNumber) {

        TransactionAnalyticsResponse response =
                analyticsService.generateAnalytics(accountNumber);

        return ResponseEntity.ok(response);
    }
}