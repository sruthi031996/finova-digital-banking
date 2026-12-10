
package com.finova.banking.customer.controller;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.response.ApiResponse;
import com.finova.banking.common.response.PagedResponse;

import com.finova.banking.customer.dto.*;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.service.CustomerService;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "firstName",
            "lastName",
            "email",
            "status",
            "createdAt",
            "updatedAt");

    private static final int MAX_PAGE_SIZE = 100;

    // ==============================
    // Create customer
    // ==============================

    @PostMapping
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {

        CustomerResponse customer = customerService.createCustomer(request);

        URI location = URI.create(
                "/api/v1/customers/" + customer.id());

        return ResponseEntity.created(location)
                .body(ApiResponse.success(
                        "Customer created successfully",
                        customer));
    }

    // ==============================
    // Get customer by ID
    // ==============================

    @GetMapping("/{id}")
    @PreAuthorize("@resourceAuthorization.canAccessCustomer(authentication, #id)")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomerById(@PathVariable UUID id) {

        CustomerResponse customer = customerService.getCustomerById(id);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customer retrieved successfully",
                        customer));
    }

    // ==============================
    // List customers
    // ==============================

    @GetMapping
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<CustomerResponse>>> getAllCustomers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection) {

        Pageable pageable = buildPageable(
                page, size, sortBy, sortDirection);

        Page<CustomerResponse> customers = customerService.getAllCustomers(pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customers retrieved successfully",
                        PagedResponse.from(customers)));
    }

    // ==============================
    // Search customers
    // ==============================

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<CustomerResponse>>> searchCustomers(
            @RequestParam String lastName,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "lastName") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDirection) {

        Pageable pageable = buildPageable(
                page, size, sortBy, sortDirection);

        Page<CustomerResponse> customers = customerService.searchCustomers(
                lastName, pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customer search completed successfully",
                        PagedResponse.from(customers)));
    }

    // ==============================
    // Filter customers by status
    // ==============================

    @GetMapping("/filter")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<CustomerResponse>>> getCustomersByStatus(
            @RequestParam CustomerStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection) {

        Pageable pageable = buildPageable(
                page, size, sortBy, sortDirection);

        Page<CustomerResponse> customers = customerService.getCustomersByStatus(
                status, pageable);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customers filtered successfully",
                        PagedResponse.from(customers)));
    }

    // ==============================
    // Update customer
    // ==============================

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomer(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCustomerRequest request) {

        CustomerResponse customer = customerService.updateCustomer(id, request);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customer updated successfully",
                        customer));
    }

    // ==============================
    // Update customer status
    // ==============================

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('BANKER', 'ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomerStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCustomerStatusRequest request) {

        CustomerResponse customer = customerService.updateCustomerStatus(id, request);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Customer status updated successfully",
                        customer));
    }

    // ==============================
    // Pagination validation
    // ==============================

    private Pageable buildPageable(
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        if (page < 0) {
            throw new BusinessRuleException(
                    "Page number must not be negative");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessRuleException(
                    "Page size must be between 1 and 100");
        }

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BusinessRuleException(
                    "Invalid sort field");
        }

        if (!"asc".equalsIgnoreCase(sortDirection)
                && !"desc".equalsIgnoreCase(sortDirection)) {

            throw new BusinessRuleException(
                    "Sort direction must be asc or desc");
        }

        Sort.Direction direction = Sort.Direction.fromString(sortDirection);

        Sort sort = Sort.by(direction, sortBy)
                .and(Sort.by("id").ascending());

        return PageRequest.of(page, size, sort);
    }
}
