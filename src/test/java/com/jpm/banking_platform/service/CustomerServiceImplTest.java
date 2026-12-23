
package com.jpm.banking_platform.service;

import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.exception.DuplicateEmailException;
import com.jpm.banking_platform.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.any;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerServiceImpl customerService;

    @Test
        void shouldReturnAllCustomers() {

        Customer customer1 = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        Customer customer2 = new Customer(
                "John",
                "Smith",
                "john@example.com"
        );

        when(customerRepository.findAll())
                .thenReturn(java.util.List.of(customer1, customer2));

        java.util.List<Customer> result =
                customerService.getAllCustomers();

        assertEquals(2, result.size());
        assertEquals("Haider", result.get(0).getFirstName());
        assertEquals("John", result.get(1).getFirstName());

        verify(customerRepository, times(1)).findAll();
        }

    @Test
        void shouldThrowExceptionWhenCustomerNotFound() {

        when(customerRepository.findById(999L))
                .thenReturn(java.util.Optional.empty());

        assertThrows(
                CustomerNotFoundException.class,
                () -> customerService.getCustomerById(999L)
        );

        verify(customerRepository, times(1))
                .findById(999L);
        }

        @Test
        void shouldReturnCustomerById() {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        when(customerRepository.findById(1L))
                .thenReturn(java.util.Optional.of(customer));

        Customer result = customerService.getCustomerById(1L);

        assertEquals("Haider", result.getFirstName());
        assertEquals("Ali", result.getLastName());

        verify(customerRepository, times(1))
                .findById(1L);
        }

    @Test
        void shouldThrowExceptionWhenEmailAlreadyExists() {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        when(customerRepository.existsByEmail(
                "haider@example.com"
        )).thenReturn(true);

        assertThrows(
                DuplicateEmailException.class,
                () -> customerService.createCustomer(customer)
        );

        verify(customerRepository, times(0))
                .save(any(Customer.class));
        }

    @Test
    void shouldCreateCustomerSuccessfully() {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        when(customerRepository.existsByEmail(
                "haider@example.com"
        )).thenReturn(false);

        when(customerRepository.save(any(Customer.class)))
                .thenReturn(customer);

        Customer result = customerService.createCustomer(customer);

        assertEquals("Haider", result.getFirstName());
        assertEquals("Ali", result.getLastName());
        assertEquals("haider@example.com", result.getEmail());

        verify(customerRepository, times(1))
                .save(customer);
    }
}
