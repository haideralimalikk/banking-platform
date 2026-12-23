
package com.jpm.banking_platform.controller;

import com.jpm.banking_platform.dto.CustomerResponse;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.exception.DuplicateEmailException;
import com.jpm.banking_platform.service.CustomerService;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    @Test
    void shouldReturnAllCustomers() throws Exception {

    Customer customer1 = new Customer("Haider", "Ali", "haider@example.com");
    Customer customer2 = new Customer("John", "Smith", "john@example.com");

    when(customerService.getAllCustomers())
            .thenReturn(List.of(customer1, customer2));

    mockMvc.perform(get("/api/customers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].firstName").value("Haider"))
            .andExpect(jsonPath("$[1].firstName").value("John"));
}

@Test
void shouldReturnCustomerById() throws Exception {

    Customer customer = new Customer("Haider", "Ali", "haider@example.com");

    when(customerService.getCustomerById(1L)).thenReturn(customer);

    mockMvc.perform(get("/api/customers/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.firstName").value("Haider"))
            .andExpect(jsonPath("$.email").value("haider@example.com"));
}

@Test
void shouldReturnNotFoundWhenCustomerDoesNotExist() throws Exception {

    when(customerService.getCustomerById(99L))
            .thenThrow(new CustomerNotFoundException(99L));

    mockMvc.perform(get("/api/customers/99"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
}

    @Test
    void shouldReturnConflictWhenEmailAlreadyExists() throws Exception {

        when(customerService.createCustomer(
                org.mockito.ArgumentMatchers.any(Customer.class)
        )).thenThrow(new DuplicateEmailException("haider@example.com"));

        mockMvc.perform(post("/api/customers")
                .contentType("application/json")
                .content("""
                    {
                        "firstName": "Haider",
                        "lastName": "Ali",
                        "email": "haider@example.com"
                    }
                    """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldRejectInvalidCustomerData() throws Exception {

        mockMvc.perform(post("/api/customers")
                .contentType("application/json")
                .content("""
                    {
                        "firstName": "",
                        "lastName": "Ali",
                        "email": "not-an-email"
                    }
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldCreateCustomerSuccessfully() throws Exception {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        when(customerService.createCustomer(
                org.mockito.ArgumentMatchers.any(Customer.class)
        )).thenReturn(customer);

        mockMvc.perform(post("/api/customers")
                .contentType("application/json")
                .content("""
                        {
                            "firstName": "Haider",
                            "lastName": "Ali",
                            "email": "haider@example.com"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.firstName").value("Haider"))
                .andExpect(jsonPath("$.lastName").value("Ali"))
                .andExpect(jsonPath("$.email").value("haider@example.com"));
    }
}
