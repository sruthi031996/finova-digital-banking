
package com.finova.banking.customer.controller;

import com.finova.banking.common.exception.*;
import com.finova.banking.customer.dto.*;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.service.CustomerService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    private static final String BASE_URL = "/api/v1/customers";

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final Instant TIMESTAMP = Instant.parse("2026-01-01T10:00:00Z");

    private static final String CREATE_REQUEST = """
            {
                "firstName": "Alex",
                "lastName": "Morgan",
                "email": "alex@example.com",
                "phoneNumber": "+15550101234",
                "dateOfBirth": "1995-05-15"
            }
            """;

    private static final String UPDATE_REQUEST = """
            {
                "firstName": "Alex",
                "lastName": "Smith",
                "email": "alex@example.com",
                "phoneNumber": "+15550109999",
                "dateOfBirth": "1995-05-15",
                "version": 0
            }
            """;

    // ==============================
    // Test data helpers
    // ==============================

    private CustomerResponse customerResponse() {

        return new CustomerResponse(
                CUSTOMER_ID,
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15),
                CustomerStatus.ACTIVE,
                TIMESTAMP,
                TIMESTAMP,
                0L);
    }

    private CustomerResponse updatedCustomerResponse() {

        return new CustomerResponse(
                CUSTOMER_ID,
                "Alex",
                "Smith",
                "alex@example.com",
                "+15550109999",
                LocalDate.of(1995, 5, 15),
                CustomerStatus.ACTIVE,
                TIMESTAMP,
                TIMESTAMP.plusSeconds(60),
                1L);
    }

    private Page<CustomerResponse> customerPage() {

        return new PageImpl<>(
                List.of(customerResponse()),
                PageRequest.of(0, 10),
                1);
    }

    // ==============================
    // Create customer tests
    // ==============================

    @Test
    @DisplayName("POST should create customer and return 201")
    void shouldCreateCustomer() throws Exception {

        when(customerService.createCustomer(
                any(CreateCustomerRequest.class)))
                .thenReturn(customerResponse());

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        "Location",
                        BASE_URL + "/" + CUSTOMER_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Customer created successfully"))
                .andExpect(jsonPath("$.data.id")
                        .value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.data.firstName")
                        .value("Alex"))
                .andExpect(jsonPath("$.data.email")
                        .value("alex@example.com"))
                .andExpect(jsonPath("$.data.status")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.timestamp").isString());

        verify(customerService)
                .createCustomer(any(CreateCustomerRequest.class));
    }

    @Test
    @DisplayName("POST should reject missing first name")
    void shouldRejectMissingFirstName() throws Exception {

        String request = CREATE_REQUEST.replace(
                "\"Alex\"", "\"\"");

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.firstName",
                        hasItem("First name is required")));

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("POST should reject invalid email")
    void shouldRejectInvalidEmail() throws Exception {

        String request = CREATE_REQUEST.replace(
                "alex@example.com", "invalid-email");

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.email",
                        hasItem("Email must be valid")));

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("POST should reject invalid phone number")
    void shouldRejectInvalidPhoneNumber() throws Exception {

        String request = CREATE_REQUEST.replace(
                "+15550101234", "123");

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.phoneNumber")
                        .isArray());

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("POST should return 409 for duplicate email")
    void shouldRejectDuplicateEmail() throws Exception {

        when(customerService.createCustomer(
                any(CreateCustomerRequest.class)))
                .thenThrow(new DuplicateResourceException(
                        "Customer email already exists"));

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"))
                .andExpect(jsonPath("$.message")
                        .value("Customer email already exists"));
    }

    @Test
    @DisplayName("POST should reject underage customer")
    void shouldRejectUnderageCustomer() throws Exception {

        when(customerService.createCustomer(
                any(CreateCustomerRequest.class)))
                .thenThrow(new BusinessRuleException(
                        "Customer must be at least 18 years old"));

        String request = CREATE_REQUEST.replace(
                "1995-05-15",
                LocalDate.now().minusYears(17).toString());

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("POST should reject malformed JSON")
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(customerService);
    }

    // ==============================
    // Retrieve customer tests
    // ==============================

    @Test
    @DisplayName("GET should retrieve customer by ID")
    void shouldGetCustomerById() throws Exception {

        when(customerService.getCustomerById(CUSTOMER_ID))
                .thenReturn(customerResponse());

        mockMvc.perform(get(BASE_URL + "/{id}", CUSTOMER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id")
                        .value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.data.firstName")
                        .value("Alex"))
                .andExpect(jsonPath("$.data.lastName")
                        .value("Morgan"));

        verify(customerService).getCustomerById(CUSTOMER_ID);
    }

    @Test
    @DisplayName("GET should return 404 for unknown customer")
    void shouldReturnNotFound() throws Exception {

        when(customerService.getCustomerById(CUSTOMER_ID))
                .thenThrow(new ResourceNotFoundException(
                        "Customer not found"));

        mockMvc.perform(get(BASE_URL + "/{id}", CUSTOMER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET should return 400 for invalid UUID")
    void shouldRejectInvalidUuid() throws Exception {

        mockMvc.perform(get(BASE_URL + "/invalid-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid value for parameter: id"));

        verifyNoInteractions(customerService);
    }

    // ==============================
    // Pagination tests
    // ==============================

    @Test
    @DisplayName("GET should return paginated customers")
    void shouldGetPaginatedCustomers() throws Exception {

        when(customerService.getAllCustomers(any(Pageable.class)))
                .thenReturn(customerPage());

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.last").value(true))
                .andExpect(jsonPath("$.data.empty").value(false));

        Pageable expected = PageRequest.of(
                0, 10,
                Sort.by("createdAt").descending()
                        .and(Sort.by("id").ascending()));

        verify(customerService).getAllCustomers(expected);
    }

    @Test
    @DisplayName("GET should return empty customer page")
    void shouldReturnEmptyPage() throws Exception {

        when(customerService.getAllCustomers(any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.empty").value(true));
    }

    @Test
    @DisplayName("GET should support custom pagination and sorting")
    void shouldSupportCustomPagination() throws Exception {

        Pageable expected = PageRequest.of(
                1, 5,
                Sort.by("lastName").ascending()
                        .and(Sort.by("id").ascending()));

        when(customerService.getAllCustomers(expected))
                .thenReturn(Page.empty(expected));

        mockMvc.perform(get(BASE_URL)
                .param("page", "1")
                .param("size", "5")
                .param("sortBy", "lastName")
                .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(5));

        verify(customerService).getAllCustomers(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "size, 0",
            "size, -1",
            "size, 101",
            "sortBy, invalidField",
            "sortDirection, invalid"
    })
    @DisplayName("GET should reject invalid pagination parameters")
    void shouldRejectInvalidPagination(
            String parameter,
            String value) throws Exception {

        mockMvc.perform(get(BASE_URL)
                .param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("GET should reject nonnumeric page number")
    void shouldRejectNonNumericPage() throws Exception {

        mockMvc.perform(get(BASE_URL)
                .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(customerService);
    }

    // ==============================
    // Search customer tests
    // ==============================

    @Test
    @DisplayName("GET should search customers by last name")
    void shouldSearchCustomers() throws Exception {

        when(customerService.searchCustomers(
                eq("mor"), any(Pageable.class)))
                .thenReturn(customerPage());

        mockMvc.perform(get(BASE_URL + "/search")
                .param("lastName", "mor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].lastName")
                        .value("Morgan"));

        verify(customerService)
                .searchCustomers(eq("mor"), any(Pageable.class));
    }

    @Test
    @DisplayName("GET should reject blank search term")
    void shouldRejectBlankSearch() throws Exception {

        when(customerService.searchCustomers(
                eq(" "), any(Pageable.class)))
                .thenThrow(new BusinessRuleException(
                        "Search term must not be blank"));

        mockMvc.perform(get(BASE_URL + "/search")
                .param("lastName", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("GET should reject missing search parameter")
    void shouldRejectMissingSearchParameter() throws Exception {

        mockMvc.perform(get(BASE_URL + "/search"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerService);
    }

    // ==============================
    // Filter customer tests
    // ==============================

    @Test
    @DisplayName("GET should filter customers by status")
    void shouldFilterCustomers() throws Exception {

        when(customerService.getCustomersByStatus(
                eq(CustomerStatus.ACTIVE), any(Pageable.class)))
                .thenReturn(customerPage());

        mockMvc.perform(get(BASE_URL + "/filter")
                .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status")
                        .value("ACTIVE"));

        verify(customerService).getCustomersByStatus(
                eq(CustomerStatus.ACTIVE), any(Pageable.class));
    }

    @Test
    @DisplayName("GET should reject invalid status parameter")
    void shouldRejectInvalidStatusParameter() throws Exception {

        mockMvc.perform(get(BASE_URL + "/filter")
                .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("GET should reject missing status parameter")
    void shouldRejectMissingStatusParameter() throws Exception {

        mockMvc.perform(get(BASE_URL + "/filter"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerService);
    }

    // ==============================
    // Update customer tests
    // ==============================

    @Test
    @DisplayName("PUT should update customer successfully")
    void shouldUpdateCustomer() throws Exception {

        when(customerService.updateCustomer(
                eq(CUSTOMER_ID), any(UpdateCustomerRequest.class)))
                .thenReturn(updatedCustomerResponse());

        mockMvc.perform(put(BASE_URL + "/{id}", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(UPDATE_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastName")
                        .value("Smith"))
                .andExpect(jsonPath("$.data.version").value(1));

        verify(customerService).updateCustomer(
                eq(CUSTOMER_ID), any(UpdateCustomerRequest.class));
    }

    @Test
    @DisplayName("PUT should reject stale customer version")
    void shouldRejectStaleVersion() throws Exception {

        when(customerService.updateCustomer(
                eq(CUSTOMER_ID), any(UpdateCustomerRequest.class)))
                .thenThrow(new VersionConflictException(
                        "Customer version is outdated"));

        mockMvc.perform(put(BASE_URL + "/{id}", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(UPDATE_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    @DisplayName("PUT should reject duplicate email")
    void shouldRejectDuplicateEmailDuringUpdate() throws Exception {

        when(customerService.updateCustomer(
                eq(CUSTOMER_ID), any(UpdateCustomerRequest.class)))
                .thenThrow(new DuplicateResourceException(
                        "Customer email already exists"));

        mockMvc.perform(put(BASE_URL + "/{id}", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(UPDATE_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"));
    }

    @Test
    @DisplayName("PUT should reject missing version")
    void shouldRejectMissingVersion() throws Exception {

        String request = UPDATE_REQUEST.replace(
                "\"version\": 0",
                "\"version\": null");

        mockMvc.perform(put(BASE_URL + "/{id}", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.version").isArray());

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("PUT should return 404 for unknown customer")
    void shouldRejectUpdateForUnknownCustomer() throws Exception {

        when(customerService.updateCustomer(
                eq(CUSTOMER_ID), any(UpdateCustomerRequest.class)))
                .thenThrow(new ResourceNotFoundException(
                        "Customer not found"));

        mockMvc.perform(put(BASE_URL + "/{id}", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(UPDATE_REQUEST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Customer status update tests
    // ==============================

    @Test
    @DisplayName("PATCH should update customer status")
    void shouldUpdateCustomerStatus() throws Exception {

        CustomerResponse suspendedCustomer = new CustomerResponse(
                CUSTOMER_ID,
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15),
                CustomerStatus.SUSPENDED,
                TIMESTAMP,
                TIMESTAMP.plusSeconds(60),
                1L);

        when(customerService.updateCustomerStatus(
                eq(CUSTOMER_ID),
                any(UpdateCustomerStatusRequest.class)))
                .thenReturn(suspendedCustomer);

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "SUSPENDED",
                            "version": 0
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status")
                        .value("SUSPENDED"))
                .andExpect(jsonPath("$.data.version").value(1));

        verify(customerService).updateCustomerStatus(
                eq(CUSTOMER_ID),
                any(UpdateCustomerStatusRequest.class));
    }

    @Test
    @DisplayName("PATCH should reject invalid status value")
    void shouldRejectInvalidStatusValue() throws Exception {

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "UNKNOWN",
                            "version": 0
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("PATCH should reject missing status")
    void shouldRejectMissingStatus() throws Exception {

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "version": 0
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.status").isArray());

        verifyNoInteractions(customerService);
    }

    @Test
    @DisplayName("PATCH should reject invalid status transition")
    void shouldRejectInvalidStatusTransition() throws Exception {

        when(customerService.updateCustomerStatus(
                eq(CUSTOMER_ID),
                any(UpdateCustomerStatusRequest.class)))
                .thenThrow(new BusinessRuleException(
                        "Invalid customer status transition"));

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "SUSPENDED",
                            "version": 0
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("PATCH should reject stale version")
    void shouldRejectStaleStatusVersion() throws Exception {

        when(customerService.updateCustomerStatus(
                eq(CUSTOMER_ID),
                any(UpdateCustomerStatusRequest.class)))
                .thenThrow(new VersionConflictException(
                        "Customer version is outdated"));

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "SUSPENDED",
                            "version": 0
                        }
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    @DisplayName("PATCH should return 404 for unknown customer")
    void shouldRejectStatusUpdateForUnknownCustomer()
            throws Exception {

        when(customerService.updateCustomerStatus(
                eq(CUSTOMER_ID),
                any(UpdateCustomerStatusRequest.class)))
                .thenThrow(new ResourceNotFoundException(
                        "Customer not found"));

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", CUSTOMER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "SUSPENDED",
                            "version": 0
                        }
                        """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }
}
