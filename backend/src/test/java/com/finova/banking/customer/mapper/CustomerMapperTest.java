
package com.finova.banking.customer.mapper;

import com.finova.banking.customer.dto.CreateCustomerRequest;
import com.finova.banking.customer.dto.UpdateCustomerRequest;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerMapperTest {

    private final CustomerMapper mapper = new CustomerMapper();

    private CreateCustomerRequest createRequest() {

        return new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));
    }

    private Customer createExistingCustomer() {

        Customer customer = mapper.toEntity(createRequest());

        customer.setId(UUID.randomUUID());
        customer.setCreatedAt(
                Instant.parse("2026-01-01T10:00:00Z"));
        customer.setUpdatedAt(
                Instant.parse("2026-01-02T10:00:00Z"));
        customer.setVersion(3L);

        return customer;
    }

    @Test
    @DisplayName("Should map create request to customer entity")
    void shouldMapCreateRequestToEntity() {

        Customer customer = mapper.toEntity(createRequest());

        assertThat(customer.getFirstName()).isEqualTo("Alex");
        assertThat(customer.getLastName()).isEqualTo("Morgan");
        assertThat(customer.getEmail())
                .isEqualTo("alex@example.com");
        assertThat(customer.getPhoneNumber())
                .isEqualTo("+15550101234");
        assertThat(customer.getDateOfBirth())
                .isEqualTo(LocalDate.of(1995, 5, 15));
        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should normalize email to lowercase")
    void shouldNormalizeEmail() {

        var request = new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "ALEX@EXAMPLE.COM",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        Customer customer = mapper.toEntity(request);

        assertThat(customer.getEmail())
                .isEqualTo("alex@example.com");
    }

    @Test
    @DisplayName("Should remove surrounding whitespace from names")
    void shouldTrimCustomerNames() {

        var request = new CreateCustomerRequest(
                "  Alex  ",
                "  Morgan  ",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        Customer customer = mapper.toEntity(request);

        assertThat(customer.getFirstName()).isEqualTo("Alex");
        assertThat(customer.getLastName()).isEqualTo("Morgan");
    }

    @Test
    @DisplayName("Should leave generated fields unset")
    void shouldLeaveGeneratedFieldsUnset() {

        Customer customer = mapper.toEntity(createRequest());

        assertThat(customer.getId()).isNull();
        assertThat(customer.getCreatedAt()).isNull();
        assertThat(customer.getUpdatedAt()).isNull();
        assertThat(customer.getVersion()).isNull();
    }

    @Test
    @DisplayName("Should map customer entity to response")
    void shouldMapEntityToResponse() {

        Customer customer = createExistingCustomer();

        var response = mapper.toResponse(customer);

        assertThat(response.id()).isEqualTo(customer.getId());
        assertThat(response.firstName())
                .isEqualTo(customer.getFirstName());
        assertThat(response.lastName())
                .isEqualTo(customer.getLastName());
        assertThat(response.email())
                .isEqualTo(customer.getEmail());
        assertThat(response.phoneNumber())
                .isEqualTo(customer.getPhoneNumber());
        assertThat(response.dateOfBirth())
                .isEqualTo(customer.getDateOfBirth());
        assertThat(response.status())
                .isEqualTo(customer.getStatus());
        assertThat(response.createdAt())
                .isEqualTo(customer.getCreatedAt());
        assertThat(response.updatedAt())
                .isEqualTo(customer.getUpdatedAt());
        assertThat(response.version())
                .isEqualTo(customer.getVersion());
    }

    @Test
    @DisplayName("Should update permitted customer fields")
    void shouldUpdateCustomerFields() {

        Customer customer = createExistingCustomer();

        var request = new UpdateCustomerRequest(
                "Jordan",
                "Smith",
                "JORDAN@EXAMPLE.COM",
                "+15550109999",
                LocalDate.of(1996, 6, 20),
                3L);

        mapper.updateEntity(customer, request);

        assertThat(customer.getFirstName()).isEqualTo("Jordan");
        assertThat(customer.getLastName()).isEqualTo("Smith");
        assertThat(customer.getEmail())
                .isEqualTo("jordan@example.com");
        assertThat(customer.getPhoneNumber())
                .isEqualTo("+15550109999");
        assertThat(customer.getDateOfBirth())
                .isEqualTo(LocalDate.of(1996, 6, 20));
    }

    @Test
    @DisplayName("Should preserve protected fields during update")
    void shouldPreserveProtectedFields() {

        Customer customer = createExistingCustomer();
        customer.setStatus(CustomerStatus.SUSPENDED);

        UUID originalId = customer.getId();
        Instant originalCreatedAt = customer.getCreatedAt();
        Instant originalUpdatedAt = customer.getUpdatedAt();
        Long originalVersion = customer.getVersion();

        var request = new UpdateCustomerRequest(
                "Jordan",
                "Smith",
                "jordan@example.com",
                "+15550109999",
                LocalDate.of(1996, 6, 20),
                99L);

        mapper.updateEntity(customer, request);

        assertThat(customer.getId()).isEqualTo(originalId);
        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.SUSPENDED);
        assertThat(customer.getCreatedAt())
                .isEqualTo(originalCreatedAt);
        assertThat(customer.getUpdatedAt())
                .isEqualTo(originalUpdatedAt);
        assertThat(customer.getVersion())
                .isEqualTo(originalVersion);
    }
}
