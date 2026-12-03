
package com.finova.banking.customer.service;

import com.finova.banking.common.exception.*;
import com.finova.banking.customer.dto.*;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.mapper.CustomerMapper;
import com.finova.banking.customer.repository.CustomerRepository;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerServiceImpl customerService;

    private final CustomerMapper customerMapper = new CustomerMapper();

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final LocalDate DOB = LocalDate.of(1995, 5, 15);

    @BeforeEach
    void setUp() {

        customerService = new CustomerServiceImpl(
                customerRepository,
                customerMapper);
    }

    // ==============================
    // Test data helpers
    // ==============================

    private CreateCustomerRequest createRequest() {

        return new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                DOB);
    }

    private Customer existingCustomer() {

        Customer customer = customerMapper.toEntity(createRequest());

        customer.setId(CUSTOMER_ID);
        customer.setVersion(0L);
        customer.setCreatedAt(Instant.now());
        customer.setUpdatedAt(Instant.now());

        return customer;
    }

    private UpdateCustomerRequest updateRequest(
            String email,
            Long version) {

        return new UpdateCustomerRequest(
                "Jordan",
                "Smith",
                email,
                "+15550109999",
                DOB,
                version);
    }

    // ==============================
    // Create customer tests
    // ==============================

    @Test
    @DisplayName("Should create customer successfully")
    void shouldCreateCustomer() {

        when(customerRepository
                .existsByEmailIgnoreCase("alex@example.com"))
                .thenReturn(false);

        when(customerRepository.saveAndFlush(any(Customer.class)))
                .thenAnswer(invocation -> {

                    Customer customer = invocation.getArgument(0);

                    customer.setId(CUSTOMER_ID);
                    customer.setVersion(0L);
                    customer.setCreatedAt(Instant.now());
                    customer.setUpdatedAt(Instant.now());

                    return customer;
                });

        CustomerResponse response = customerService.createCustomer(createRequest());

        assertThat(response.id()).isEqualTo(CUSTOMER_ID);
        assertThat(response.firstName()).isEqualTo("Alex");
        assertThat(response.email()).isEqualTo("alex@example.com");
        assertThat(response.status())
                .isEqualTo(CustomerStatus.ACTIVE);
        assertThat(response.version()).isZero();

        verify(customerRepository)
                .existsByEmailIgnoreCase("alex@example.com");

        verify(customerRepository)
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should reject duplicate email")
    void shouldRejectDuplicateEmail() {

        when(customerRepository
                .existsByEmailIgnoreCase("alex@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() -> customerService.createCustomer(createRequest()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Customer email already exists");

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should check duplicate email case-insensitively")
    void shouldNormalizeEmailBeforeDuplicateCheck() {

        var request = new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "ALEX@EXAMPLE.COM",
                "+15550101234",
                DOB);

        when(customerRepository
                .existsByEmailIgnoreCase("alex@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() -> customerService.createCustomer(request))
                .isInstanceOf(DuplicateResourceException.class);

        verify(customerRepository)
                .existsByEmailIgnoreCase("alex@example.com");

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should reject underage customer")
    void shouldRejectUnderageCustomer() {

        var request = new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.now(ZoneOffset.UTC).minusYears(17));

        assertThatThrownBy(() -> customerService.createCustomer(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Customer must be at least 18 years old");

        verifyNoInteractions(customerRepository);
    }

    @Test
    @DisplayName("Should reject customer one day below minimum age")
    void shouldRejectCustomerOneDayBelowMinimumAge() {

        var request = new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.now(ZoneOffset.UTC)
                        .minusYears(18)
                        .plusDays(1));

        assertThatThrownBy(() -> customerService.createCustomer(request))
                .isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(customerRepository);
    }

    @Test
    @DisplayName("Should accept customer exactly 18 years old")
    void shouldAcceptCustomerExactly18() {

        var request = new CreateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.now(ZoneOffset.UTC).minusYears(18));

        when(customerRepository
                .existsByEmailIgnoreCase("alex@example.com"))
                .thenReturn(false);

        when(customerRepository.saveAndFlush(any(Customer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CustomerResponse response = customerService.createCustomer(request);

        assertThat(response.dateOfBirth())
                .isEqualTo(request.dateOfBirth());

        verify(customerRepository)
                .saveAndFlush(any(Customer.class));
    }

    // ==============================
    // Retrieve customer tests
    // ==============================

    @Test
    @DisplayName("Should retrieve customer by ID")
    void shouldGetCustomerById() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(existingCustomer()));

        CustomerResponse response = customerService.getCustomerById(CUSTOMER_ID);

        assertThat(response.id()).isEqualTo(CUSTOMER_ID);
        assertThat(response.firstName()).isEqualTo("Alex");

        verify(customerRepository).findById(CUSTOMER_ID);
    }

    @Test
    @DisplayName("Should reject nonexistent customer ID")
    void shouldRejectUnknownCustomer() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.getCustomerById(CUSTOMER_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Customer not found");
    }

    // ==============================
    // Pagination and search tests
    // ==============================

    @Test
    @DisplayName("Should return paginated customers")
    void shouldGetAllCustomers() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Customer> customers = new PageImpl<>(
                List.of(existingCustomer()),
                pageable,
                1);

        when(customerRepository.findAll(pageable))
                .thenReturn(customers);

        Page<CustomerResponse> response = customerService.getAllCustomers(pageable);

        assertThat(response.getTotalElements()).isEqualTo(1);
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().getFirst().id())
                .isEqualTo(CUSTOMER_ID);

        verify(customerRepository).findAll(pageable);
    }

    @Test
    @DisplayName("Should return empty page when no customers exist")
    void shouldReturnEmptyCustomerPage() {

        Pageable pageable = PageRequest.of(0, 10);

        when(customerRepository.findAll(pageable))
                .thenReturn(Page.empty(pageable));

        Page<CustomerResponse> response = customerService.getAllCustomers(pageable);

        assertThat(response.getContent()).isEmpty();
        assertThat(response.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should search customers by partial last name")
    void shouldSearchCustomers() {

        Pageable pageable = PageRequest.of(0, 10);

        when(customerRepository
                .findByLastNameContainingIgnoreCase("Mor", pageable))
                .thenReturn(new PageImpl<>(
                        List.of(existingCustomer())));

        Page<CustomerResponse> response = customerService.searchCustomers("  Mor  ", pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().getFirst().lastName())
                .isEqualTo("Morgan");

        verify(customerRepository)
                .findByLastNameContainingIgnoreCase("Mor", pageable);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   " })
    @DisplayName("Should reject blank search terms")
    void shouldRejectBlankSearchTerm(String searchTerm) {

        assertThatThrownBy(() -> customerService.searchCustomers(
                searchTerm,
                PageRequest.of(0, 10)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Search term must not be blank");

        verifyNoInteractions(customerRepository);
    }

    @Test
    @DisplayName("Should filter customers by status")
    void shouldFilterCustomersByStatus() {

        Pageable pageable = PageRequest.of(0, 10);

        when(customerRepository.findByStatus(
                CustomerStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(
                        List.of(existingCustomer())));

        Page<CustomerResponse> response = customerService.getCustomersByStatus(
                CustomerStatus.ACTIVE,
                pageable);

        assertThat(response.getContent()).hasSize(1);

        assertThat(response.getContent())
                .allMatch(customer -> customer.status() == CustomerStatus.ACTIVE);

        verify(customerRepository)
                .findByStatus(CustomerStatus.ACTIVE, pageable);
    }

    // ==============================
    // Update customer tests
    // ==============================

    @Test
    @DisplayName("Should update customer successfully")
    void shouldUpdateCustomer() {

        Customer customer = existingCustomer();

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(customerRepository
                .findByEmailIgnoreCase("jordan@example.com"))
                .thenReturn(Optional.empty());

        when(customerRepository.saveAndFlush(customer))
                .thenReturn(customer);

        CustomerResponse response = customerService.updateCustomer(
                CUSTOMER_ID,
                updateRequest("jordan@example.com", 0L));

        assertThat(response.firstName()).isEqualTo("Jordan");
        assertThat(response.lastName()).isEqualTo("Smith");
        assertThat(response.email())
                .isEqualTo("jordan@example.com");
        assertThat(response.id()).isEqualTo(CUSTOMER_ID);

        verify(customerRepository).saveAndFlush(customer);
    }

    @Test
    @DisplayName("Should allow customer to retain existing email")
    void shouldAllowExistingCustomerEmail() {

        Customer customer = existingCustomer();

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(customerRepository
                .findByEmailIgnoreCase("alex@example.com"))
                .thenReturn(Optional.of(customer));

        when(customerRepository.saveAndFlush(customer))
                .thenReturn(customer);

        CustomerResponse response = customerService.updateCustomer(
                CUSTOMER_ID,
                updateRequest("alex@example.com", 0L));

        assertThat(response.email()).isEqualTo("alex@example.com");

        verify(customerRepository).saveAndFlush(customer);
    }

    @Test
    @DisplayName("Should reject email belonging to another customer")
    void shouldRejectDuplicateEmailDuringUpdate() {

        Customer customer = existingCustomer();

        Customer anotherCustomer = existingCustomer();
        anotherCustomer.setId(UUID.randomUUID());
        anotherCustomer.setEmail("jordan@example.com");

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(customerRepository
                .findByEmailIgnoreCase("jordan@example.com"))
                .thenReturn(Optional.of(anotherCustomer));

        assertThatThrownBy(() -> customerService.updateCustomer(
                CUSTOMER_ID,
                updateRequest("jordan@example.com", 0L)))
                .isInstanceOf(DuplicateResourceException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));

        assertThat(customer.getEmail())
                .isEqualTo("alex@example.com");
    }

    @Test
    @DisplayName("Should reject stale version during customer update")
    void shouldRejectStaleCustomerVersion() {

        Customer customer = existingCustomer();
        customer.setVersion(3L);

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> customerService.updateCustomer(
                CUSTOMER_ID,
                updateRequest("jordan@example.com", 2L)))
                .isInstanceOf(VersionConflictException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));

        verify(customerRepository, never())
                .findByEmailIgnoreCase(anyString());
    }

    @Test
    @DisplayName("Should reject update for nonexistent customer")
    void shouldRejectUpdateForUnknownCustomer() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.updateCustomer(
                CUSTOMER_ID,
                updateRequest("jordan@example.com", 0L)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should reject underage date of birth during update")
    void shouldRejectUnderageCustomerUpdate() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(existingCustomer()));

        var request = new UpdateCustomerRequest(
                "Jordan",
                "Smith",
                "jordan@example.com",
                "+15550109999",
                LocalDate.now(ZoneOffset.UTC).minusYears(17),
                0L);

        assertThatThrownBy(() -> customerService.updateCustomer(CUSTOMER_ID, request))
                .isInstanceOf(BusinessRuleException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    // ==============================
    // Status transition tests
    // ==============================

    @ParameterizedTest
    @CsvSource({
            "ACTIVE, SUSPENDED",
            "ACTIVE, INACTIVE",
            "SUSPENDED, ACTIVE",
            "SUSPENDED, INACTIVE",
            "INACTIVE, ACTIVE"
    })
    @DisplayName("Should allow valid status transitions")
    void shouldAllowValidStatusTransition(
            CustomerStatus currentStatus,
            CustomerStatus newStatus) {

        Customer customer = existingCustomer();
        customer.setStatus(currentStatus);

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(customerRepository.saveAndFlush(customer))
                .thenReturn(customer);

        CustomerResponse response = customerService.updateCustomerStatus(
                CUSTOMER_ID,
                new UpdateCustomerStatusRequest(
                        newStatus, 0L));

        assertThat(response.status()).isEqualTo(newStatus);

        verify(customerRepository).saveAndFlush(customer);
    }

    @Test
    @DisplayName("Should reject INACTIVE to SUSPENDED transition")
    void shouldRejectInvalidStatusTransition() {

        Customer customer = existingCustomer();
        customer.setStatus(CustomerStatus.INACTIVE);

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> customerService.updateCustomerStatus(
                CUSTOMER_ID,
                new UpdateCustomerStatusRequest(
                        CustomerStatus.SUSPENDED, 0L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Invalid customer status transition from "
                                + "INACTIVE to SUSPENDED");

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));

        assertThat(customer.getStatus())
                .isEqualTo(CustomerStatus.INACTIVE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ACTIVE", "SUSPENDED", "INACTIVE"
    })
    @DisplayName("Should treat unchanged status as no-op")
    void shouldHandleUnchangedStatus(String statusName) {

        CustomerStatus status = CustomerStatus.valueOf(statusName);

        Customer customer = existingCustomer();
        customer.setStatus(status);

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        CustomerResponse response = customerService.updateCustomerStatus(
                CUSTOMER_ID,
                new UpdateCustomerStatusRequest(status, 0L));

        assertThat(response.status()).isEqualTo(status);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should reject stale version during status update")
    void shouldRejectStaleStatusVersion() {

        Customer customer = existingCustomer();
        customer.setVersion(5L);

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> customerService.updateCustomerStatus(
                CUSTOMER_ID,
                new UpdateCustomerStatusRequest(
                        CustomerStatus.SUSPENDED, 4L)))
                .isInstanceOf(VersionConflictException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }

    @Test
    @DisplayName("Should reject status update for unknown customer")
    void shouldRejectStatusUpdateForUnknownCustomer() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.updateCustomerStatus(
                CUSTOMER_ID,
                new UpdateCustomerStatusRequest(
                        CustomerStatus.SUSPENDED, 0L)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(customerRepository, never())
                .saveAndFlush(any(Customer.class));
    }
}
