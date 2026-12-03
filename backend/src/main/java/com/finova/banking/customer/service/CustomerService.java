
package com.finova.banking.customer.service;

import com.finova.banking.customer.dto.CreateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerStatusRequest;
import com.finova.banking.customer.dto.CustomerResponse;
import com.finova.banking.customer.entity.CustomerStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CustomerService {

    CustomerResponse createCustomer(
            CreateCustomerRequest request);

    CustomerResponse getCustomerById(UUID id);

    Page<CustomerResponse> getAllCustomers(Pageable pageable);

    Page<CustomerResponse> searchCustomers(
            String lastName,
            Pageable pageable);

    Page<CustomerResponse> getCustomersByStatus(
            CustomerStatus status,
            Pageable pageable);

    CustomerResponse updateCustomer(
            UUID id,
            UpdateCustomerRequest request);

    CustomerResponse updateCustomerStatus(
            UUID id,
            UpdateCustomerStatusRequest request);
}
