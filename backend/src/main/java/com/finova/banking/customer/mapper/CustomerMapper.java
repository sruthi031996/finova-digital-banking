
package com.finova.banking.customer.mapper;

import com.finova.banking.customer.dto.CreateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerRequest;
import com.finova.banking.customer.dto.CustomerResponse;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class CustomerMapper {

    public Customer toEntity(CreateCustomerRequest request) {

        Customer customer = new Customer();

        customer.setFirstName(request.firstName().strip());
        customer.setLastName(request.lastName().strip());
        customer.setEmail(normalizeEmail(request.email()));
        customer.setPhoneNumber(request.phoneNumber());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setStatus(CustomerStatus.ACTIVE);

        return customer;
    }

    public CustomerResponse toResponse(Customer customer) {

        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getDateOfBirth(),
                customer.getStatus(),
                customer.getCreatedAt(),
                customer.getUpdatedAt(),
                customer.getVersion());
    }

    public void updateEntity(
            Customer customer,
            UpdateCustomerRequest request) {

        customer.setFirstName(request.firstName().strip());
        customer.setLastName(request.lastName().strip());
        customer.setEmail(normalizeEmail(request.email()));
        customer.setPhoneNumber(request.phoneNumber());
        customer.setDateOfBirth(request.dateOfBirth());
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
