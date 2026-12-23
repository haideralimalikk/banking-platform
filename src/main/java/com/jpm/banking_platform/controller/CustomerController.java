package com.jpm.banking_platform.controller;

import com.jpm.banking_platform.dto.CreateCustomerRequest;
import com.jpm.banking_platform.dto.CustomerResponse;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.service.CustomerService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public CustomerResponse createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {

        Customer customer = new Customer(
                request.getFirstName(),
                request.getLastName(),
                request.getEmail()
        );

        Customer savedCustomer = customerService.createCustomer(customer);

        return new CustomerResponse(savedCustomer);
    }

    @GetMapping
    public List<CustomerResponse> getAllCustomers() {
        return customerService.getAllCustomers()
                .stream()
                .map(CustomerResponse::new)
                .toList();
    }

    @GetMapping("/{id}")
    public CustomerResponse getCustomerById(@PathVariable Long id) {
        Customer customer = customerService.getCustomerById(id);
        return new CustomerResponse(customer);
    }
}