package com.finova.banking.customer.service;

import com.finova.banking.customer.dto.CreateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerStatusRequest;
import com.finova.banking.customer.dto.CustomerResponse;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.mapper.CustomerMapper;
import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.common.exception.VersionConflictException;

import com.finova.banking.common.cache.RedisCacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerServiceImpl implements CustomerService {

    private static final int MINIMUM_CUSTOMER_AGE = 18;

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;

    @Override
    @Transactional
    public CustomerResponse createCustomer(
            CreateCustomerRequest request) {

        validateCustomerAge(request.dateOfBirth());

        String email = normalizeEmail(request.email());

        if (customerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException(
                    "Customer email already exists");
        }

        Customer customer = customerMapper.toEntity(request);

        Customer savedCustomer = customerRepository.saveAndFlush(customer);

        log.info("Customer created successfully. customerId={}",
                savedCustomer.getId());

        return customerMapper.toResponse(savedCustomer);
    }

    @Override
    @Cacheable(cacheNames = RedisCacheConfig.CUSTOMER_PROFILES, key = "#id.toString()")
    public CustomerResponse getCustomerById(UUID id) {

        Customer customer = findCustomerOrThrow(id);

        return customerMapper.toResponse(customer);
    }

    @Override
    public Page<CustomerResponse> getAllCustomers(
            Pageable pageable) {

        return customerRepository.findAll(pageable)
                .map(customerMapper::toResponse);
    }

    @Override
    public Page<CustomerResponse> searchCustomers(
            String lastName,
            Pageable pageable) {

        if (lastName == null || lastName.isBlank()) {
            throw new BusinessRuleException(
                    "Search term must not be blank");
        }

        return customerRepository
                .findByLastNameContainingIgnoreCase(
                        lastName.strip(),
                        pageable)
                .map(customerMapper::toResponse);
    }

    @Override
    public Page<CustomerResponse> getCustomersByStatus(
            CustomerStatus status,
            Pageable pageable) {

        return customerRepository.findByStatus(status, pageable)
                .map(customerMapper::toResponse);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = RedisCacheConfig.CUSTOMER_PROFILES, key = "#id.toString()")
    public CustomerResponse updateCustomer(
            UUID id,
            UpdateCustomerRequest request) {

        Customer customer = findCustomerOrThrow(id);

        validateVersion(customer, request.version());

        validateCustomerAge(request.dateOfBirth());

        String normalizedEmail = normalizeEmail(request.email());

        customerRepository
                .findByEmailIgnoreCase(normalizedEmail)
                .filter(existingCustomer -> !existingCustomer.getId().equals(id))
                .ifPresent(existingCustomer -> {
                    throw new DuplicateResourceException(
                            "Customer email already exists");
                });

        customerMapper.updateEntity(customer, request);

        Customer updatedCustomer = customerRepository.saveAndFlush(customer);

        log.info("Customer updated successfully. customerId={}",
                id);

        return customerMapper.toResponse(updatedCustomer);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = RedisCacheConfig.CUSTOMER_PROFILES, key = "#id.toString()")
    public CustomerResponse updateCustomerStatus(
            UUID id,
            UpdateCustomerStatusRequest request) {

        Customer customer = findCustomerOrThrow(id);

        validateVersion(customer, request.version());

        CustomerStatus currentStatus = customer.getStatus();
        CustomerStatus newStatus = request.status();

        if (currentStatus == newStatus) {
            return customerMapper.toResponse(customer);
        }

        validateStatusTransition(currentStatus, newStatus);

        customer.setStatus(newStatus);

        Customer updatedCustomer = customerRepository.saveAndFlush(customer);

        log.info(
                "Customer status updated. customerId={}, oldStatus={}, newStatus={}",
                id,
                currentStatus,
                newStatus);

        return customerMapper.toResponse(updatedCustomer);
    }

    private Customer findCustomerOrThrow(UUID id) {

        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found"));
    }

    private void validateCustomerAge(LocalDate dateOfBirth) {

        LocalDate minimumBirthDate = LocalDate.now(ZoneOffset.UTC)
                .minusYears(MINIMUM_CUSTOMER_AGE);

        if (dateOfBirth == null ||
                dateOfBirth.isAfter(minimumBirthDate)) {

            throw new BusinessRuleException(
                    "Customer must be at least 18 years old");
        }
    }

    private void validateVersion(
            Customer customer,
            Long requestedVersion) {

        if (!Objects.equals(
                customer.getVersion(),
                requestedVersion)) {
            throw new VersionConflictException(
                    "Customer version is outdated");
        }
    }

    private void validateStatusTransition(
            CustomerStatus currentStatus,
            CustomerStatus newStatus) {

        boolean allowed = switch (currentStatus) {

            case ACTIVE ->
                newStatus == CustomerStatus.SUSPENDED ||
                        newStatus == CustomerStatus.INACTIVE;

            case SUSPENDED ->
                newStatus == CustomerStatus.ACTIVE ||
                        newStatus == CustomerStatus.INACTIVE;

            case INACTIVE ->
                newStatus == CustomerStatus.ACTIVE;
        };

        if (!allowed) {
            throw new BusinessRuleException(
                    "Invalid customer status transition from "
                            + currentStatus + " to " + newStatus);
        }
    }

    private String normalizeEmail(String email) {

        return email.strip().toLowerCase(Locale.ROOT);
    }
}
