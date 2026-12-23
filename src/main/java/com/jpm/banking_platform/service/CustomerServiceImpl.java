package com.jpm.banking_platform.service;

import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.exception.DuplicateEmailException;
import com.jpm.banking_platform.repository.CustomerRepository;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service 
public class CustomerServiceImpl implements CustomerService  {
     private final CustomerRepository customerRepository;

    public CustomerServiceImpl(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Override
    public Customer createCustomer(Customer customer) {

        if (customerRepository.existsByEmail(customer.getEmail())) {
            throw new DuplicateEmailException(customer.getEmail());
        }

        return customerRepository.save(customer);
    }

    @Override
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    @Override
    public Customer getCustomerById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
    }

    
}
