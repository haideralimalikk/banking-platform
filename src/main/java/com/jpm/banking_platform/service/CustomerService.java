package com.jpm.banking_platform.service;
import com.jpm.banking_platform.entity.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerService {
     Customer createCustomer(Customer customer);

    List<Customer> getAllCustomers();

    Customer getCustomerById(Long id);
}
