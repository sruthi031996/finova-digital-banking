package com.finova.banking.customer.integration;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.jayway.jsonpath.JsonPath;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.hamcrest.Matchers.hasSize;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CustomerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    private static final String BASE_URL = "/api/v1/customers";

    private RequestPostProcessor banker() {
        Role role = new Role();
        role.setName(RoleName.BANKER);
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("banker@example.com");
        user.setPasswordHash("test-password-hash");
        user.setEnabled(true);
        user.setAccountNonLocked(true);
        user.addRole(role);
        FinovaUserPrincipal principal = new FinovaUserPrincipal(user);
        return authentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
    }

    @BeforeEach
    void setUp() {
        customerRepository.deleteAll();
    }

    // ==============================
    // Test data helpers
    // ==============================

    private String createRequest(
            String firstName,
            String lastName,
            String email) {

        return """
                {
                    "firstName": "%s",
                    "lastName": "%s",
                    "email": "%s",
                    "phoneNumber": "+15550101234",
                    "dateOfBirth": "1995-05-15"
                }
                """.formatted(firstName, lastName, email);
    }

    private String updateRequest(
            String email,
            long version) {

        return """
                {
                    "firstName": "Alex",
                    "lastName": "Smith",
                    "email": "%s",
                    "phoneNumber": "+15550109999",
                    "dateOfBirth": "1995-05-15",
                    "version": %d
                }
                """.formatted(email, version);
    }

    private String statusRequest(
            String status,
            long version) {

        return """
                {
                    "status": "%s",
                    "version": %d
                }
                """.formatted(status, version);
    }

    private UUID createCustomer(
            String firstName,
            String lastName,
            String email) throws Exception {

        MvcResult result = mockMvc.perform(post(BASE_URL).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequest(
                        firstName, lastName, email)))
                .andExpect(status().isCreated())
                .andReturn();

        String id = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.data.id");

        return UUID.fromString(id);
    }

    private Customer findCustomer(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow();
    }

    // ==============================
    // Customer creation
    // ==============================

    @Test
    @DisplayName("Should create customer and persist in PostgreSQL")
    void shouldCreateAndPersistCustomer() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        Customer customer = findCustomer(id);

        assertThat(customer.getId()).isEqualTo(id);
        assertThat(customer.getFirstName()).isEqualTo("Alex");
        assertThat(customer.getLastName()).isEqualTo("Morgan");
        assertThat(customer.getEmail()).isEqualTo("alex@example.com");
        assertThat(customer.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(customer.getVersion()).isEqualTo(0L);
        assertThat(customer.getCreatedAt()).isNotNull();
        assertThat(customer.getUpdatedAt()).isNotNull();

        assertThat(customerRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should retrieve persisted customer through API")
    void shouldRetrieveCustomer() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(get(BASE_URL + "/{id}", id).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id")
                        .value(id.toString()))
                .andExpect(jsonPath("$.data.email")
                        .value("alex@example.com"))
                .andExpect(jsonPath("$.data.version").value(0));
    }

    @Test
    @DisplayName("Should reject duplicate customer email")
    void shouldRejectDuplicateEmail() throws Exception {

        createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(post(BASE_URL).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequest(
                        "Jordan",
                        "Smith",
                        "alex@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"));

        assertThat(customerRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject case-insensitive duplicate email")
    void shouldRejectCaseInsensitiveDuplicate() throws Exception {

        createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(post(BASE_URL).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequest(
                        "Jordan",
                        "Smith",
                        "ALEX@EXAMPLE.COM")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"));

        assertThat(customerRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject underage customer without persistence")
    void shouldRejectUnderageCustomer() throws Exception {

        String request = createRequest(
                "Alex", "Morgan", "alex@example.com").replace(
                        "1995-05-15",
                        LocalDate.now().minusYears(17).toString());

        mockMvc.perform(post(BASE_URL).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        assertThat(customerRepository.count()).isZero();
    }

    @Test
    @DisplayName("Should normalize customer names and email")
    void shouldNormalizeCustomerData() throws Exception {

        UUID id = createCustomer(
                "  Alex  ",
                "  Morgan  ",
                "ALEX@EXAMPLE.COM");

        Customer customer = findCustomer(id);

        assertThat(customer.getFirstName()).isEqualTo("Alex");
        assertThat(customer.getLastName()).isEqualTo("Morgan");
        assertThat(customer.getEmail()).isEqualTo("alex@example.com");
    }

    // ==============================
    // Customer update
    // ==============================

    @Test
    @DisplayName("Should update customer and increment version")
    void shouldUpdateCustomer() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(put(BASE_URL + "/{id}", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest(
                        "updated@example.com", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastName")
                        .value("Smith"))
                .andExpect(jsonPath("$.data.email")
                        .value("updated@example.com"))
                .andExpect(jsonPath("$.data.version").value(1));

        Customer customer = findCustomer(id);

        assertThat(customer.getLastName()).isEqualTo("Smith");
        assertThat(customer.getEmail())
                .isEqualTo("updated@example.com");
        assertThat(customer.getPhoneNumber())
                .isEqualTo("+15550109999");
        assertThat(customer.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should reject stale version and preserve persisted data")
    void shouldRejectStaleVersion() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(put(BASE_URL + "/{id}", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest(
                        "updated@example.com", 0)))
                .andExpect(status().isOk());

        mockMvc.perform(put(BASE_URL + "/{id}", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest(
                        "stale@example.com", 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"));

        Customer customer = findCustomer(id);

        assertThat(customer.getEmail())
                .isEqualTo("updated@example.com");

        assertThat(customer.getVersion()).isEqualTo(1L);
    }

    // ==============================
    // Customer status
    // ==============================

    @Test
    @DisplayName("Should update and persist customer status")
    void shouldUpdateCustomerStatus() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("SUSPENDED", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status")
                        .value("SUSPENDED"))
                .andExpect(jsonPath("$.data.version").value(1));

        Customer customer = findCustomer(id);

        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.SUSPENDED);

        assertThat(customer.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should reject invalid customer status transition")
    void shouldRejectInvalidStatusTransition() throws Exception {

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("INACTIVE", 0)))
                .andExpect(status().isOk());

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("SUSPENDED", 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        Customer customer = findCustomer(id);

        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.INACTIVE);

        assertThat(customer.getVersion()).isEqualTo(1L);
    }

    // ==============================
    // Pagination, search and filter
    // ==============================

    @Test
    @DisplayName("Should paginate and sort customers")
    void shouldPaginateCustomers() throws Exception {

        createCustomer("Alex", "Morgan", "alex@example.com");
        createCustomer("Jordan", "Smith", "jordan@example.com");
        createCustomer("Taylor", "Brown", "taylor@example.com");

        mockMvc.perform(get(BASE_URL).with(banker())
                .param("page", "0")
                .param("size", "2")
                .param("sortBy", "firstName")
                .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content[0].firstName")
                        .value("Alex"))
                .andExpect(jsonPath("$.data.content[1].firstName")
                        .value("Jordan"))
                .andExpect(jsonPath("$.data.last").value(false));

        mockMvc.perform(get(BASE_URL).with(banker())
                .param("page", "1")
                .param("size", "2")
                .param("sortBy", "firstName")
                .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].firstName")
                        .value("Taylor"))
                .andExpect(jsonPath("$.data.last").value(true));
    }

    @Test
    @DisplayName("Should search customers ignoring case")
    void shouldSearchCustomers() throws Exception {

        createCustomer("Alex", "Morgan", "alex@example.com");
        createCustomer("Jordan", "Smith", "jordan@example.com");
        createCustomer("Taylor", "Morgan", "taylor@example.com");

        mockMvc.perform(get(BASE_URL + "/search").with(banker())
                .param("lastName", "MOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].lastName")
                        .value("Morgan"))
                .andExpect(jsonPath("$.data.content[1].lastName")
                        .value("Morgan"));
    }

    @Test
    @DisplayName("Should filter customers by persisted status")
    void shouldFilterCustomers() throws Exception {

        createCustomer(
                "Alex", "Morgan", "alex@example.com");

        UUID suspendedId = createCustomer(
                "Jordan", "Smith", "jordan@example.com");

        mockMvc.perform(patch(
                BASE_URL + "/{id}/status", suspendedId).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("SUSPENDED", 0)))
                .andExpect(status().isOk());

        mockMvc.perform(get(BASE_URL + "/filter").with(banker())
                .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].email")
                        .value("alex@example.com"));

        mockMvc.perform(get(BASE_URL + "/filter").with(banker())
                .param("status", "SUSPENDED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].email")
                        .value("jordan@example.com"));
    }

    @Test
    @DisplayName("Should return 404 for nonexistent customer")
    void shouldReturnNotFound() throws Exception {

        mockMvc.perform(get(
                BASE_URL + "/{id}", UUID.randomUUID()).with(banker()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Complete customer lifecycle
    // ==============================

    @Test
    @DisplayName("Should complete full customer lifecycle")
    void shouldCompleteCustomerLifecycle() throws Exception {

        // 1. Create customer

        UUID id = createCustomer(
                "Alex", "Morgan", "alex@example.com");

        // 2. Retrieve customer

        mockMvc.perform(get(BASE_URL + "/{id}", id).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.version").value(0));

        // 3. Update customer profile

        mockMvc.perform(put(BASE_URL + "/{id}", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest(
                        "updated@example.com", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));

        // 4. Suspend customer

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("SUSPENDED", 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));

        // 5. Reactivate customer

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("ACTIVE", 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(3));

        // 6. Deactivate customer

        mockMvc.perform(patch(BASE_URL + "/{id}/status", id).with(banker())
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusRequest("INACTIVE", 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(4));

        // 7. Verify final API response

        mockMvc.perform(get(BASE_URL + "/{id}", id).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status")
                        .value("INACTIVE"))
                .andExpect(jsonPath("$.data.email")
                        .value("updated@example.com"))
                .andExpect(jsonPath("$.data.version").value(4));

        // 8. Verify final database state

        Customer customer = findCustomer(id);

        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.INACTIVE);

        assertThat(customer.getEmail())
                .isEqualTo("updated@example.com");

        assertThat(customer.getLastName()).isEqualTo("Smith");
        assertThat(customer.getVersion()).isEqualTo(4L);
        assertThat(customerRepository.count()).isEqualTo(1);
    }
}
