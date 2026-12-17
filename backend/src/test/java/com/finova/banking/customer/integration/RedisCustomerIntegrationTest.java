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
import java.time.Duration;
import org.testcontainers.containers.GenericContainer;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.hamcrest.Matchers.hasSize;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "finova.cache.enabled=true")
@AutoConfigureMockMvc
@Testcontainers
class RedisCustomerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);
    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }
    @Autowired StringRedisTemplate cache;
    @Autowired TransactionTemplate transactions;
    @Autowired com.finova.banking.customer.service.CustomerService service;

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



    //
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

    private UUID fresh() throws Exception {
        return createCustomer("Alex", "Morgan", UUID.randomUUID()+"@example.com");
    }
    private String key(UUID id) { return "finova:cache:customer-profiles::"+id; }
    private void read(UUID id, String expected) throws Exception {
        mockMvc.perform(get(BASE_URL+"/{id}",id).with(banker()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value(expected));
    }
    private void warm(UUID id) throws Exception {
        read(id,"ACTIVE");
        assertThat(cache.hasKey(key(id))).isTrue();
    }
    @Test void missAndHit() throws Exception {
        UUID id=fresh();
        assertThat(cache.hasKey(key(id))).isFalse();
        warm(id);
        // Deliberate out-of-band database update proves the next read uses Redis.
        Customer customer=findCustomer(id);
        customer.setLastName("Changed");
        customerRepository.saveAndFlush(customer);
        mockMvc.perform(get(BASE_URL+"/{id}",id).with(banker()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.lastName").value("Morgan"));
        cache.delete(key(id));
        mockMvc.perform(get(BASE_URL+"/{id}",id).with(banker()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.lastName").value("Changed"));
    }
    @Test void statusUpdateEvicts() throws Exception {
        UUID id=fresh(); warm(id);
        mockMvc.perform(patch(BASE_URL+"/{id}/status",id).with(banker())
                .contentType(MediaType.APPLICATION_JSON).content(statusRequest("SUSPENDED",0)))
                .andExpect(status().isOk());
        assertThat(cache.hasKey(key(id))).isFalse();
        read(id,"SUSPENDED");
    }
    @Test void profileUpdateEvicts() throws Exception {
        UUID id=fresh(); warm(id);
        mockMvc.perform(put(BASE_URL+"/{id}",id).with(banker())
                .contentType(MediaType.APPLICATION_JSON).content(updateRequest(UUID.randomUUID()+"@example.com",0)))
                .andExpect(status().isOk());
        assertThat(cache.hasKey(key(id))).isFalse();
    }
    @Test void staleUpdatePreservesCache() throws Exception {
        UUID id=fresh(); warm(id);
        mockMvc.perform(patch(BASE_URL+"/{id}/status",id).with(banker())
                .contentType(MediaType.APPLICATION_JSON).content(statusRequest("SUSPENDED",99)))
                .andExpect(status().isConflict());
        assertThat(cache.hasKey(key(id))).isTrue();
        read(id,"ACTIVE");
    }
    @Test void rollbackPreservesCache() throws Exception {
        UUID id=fresh(); warm(id);
        transactions.executeWithoutResult(tx -> {
            service.updateCustomerStatus(id,new com.finova.banking.customer.dto.UpdateCustomerStatusRequest(CustomerStatus.SUSPENDED,0L));
            tx.setRollbackOnly();
        });
        assertThat(cache.hasKey(key(id))).isTrue();
        assertThat(findCustomer(id).getStatus()).isEqualTo(CustomerStatus.ACTIVE);
    }
    @Test void expiration() throws Exception {
        UUID id=fresh(); warm(id);
        assertThat(cache.getExpire(key(id))).isBetween(1L,60L);
        // Shorten this test key's TTL to avoid a minute-long test.
        cache.expire(key(id),Duration.ofSeconds(1));
        long deadline=System.nanoTime()+Duration.ofSeconds(5).toNanos();
        while(Boolean.TRUE.equals(cache.hasKey(key(id))) && System.nanoTime()<deadline) Thread.sleep(100);
        assertThat(cache.hasKey(key(id))).isFalse();
        warm(id);
    }
    @Test void cachedProfileStillRequiresAuthorization() throws Exception {
        UUID id=fresh(); warm(id);
        mockMvc.perform(get(BASE_URL+"/{id}",id)).andExpect(status().isUnauthorized());
        Role role=new Role(); role.setName(RoleName.CUSTOMER);
        User user=new User(); user.setId(UUID.randomUUID()); user.setEmail("other@example.com");
        user.setPasswordHash("test"); user.setEnabled(true); user.setAccountNonLocked(true);
        user.setCustomer(findCustomer(fresh())); user.addRole(role);
        FinovaUserPrincipal principal=new FinovaUserPrincipal(user);
        mockMvc.perform(get(BASE_URL+"/{id}",id).with(authentication(new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities()))))
                .andExpect(status().isForbidden());
    }
    @Test void outageReadAndUpdateRemainSuccessful() throws Exception {
        UUID id=fresh(); warm(id);
        // Pause the dedicated test container, never the developer's Redis.
        var docker=redis.getDockerClient();
        docker.pauseContainerCmd(redis.getContainerId()).exec();
        try {
            read(id,"ACTIVE");
            mockMvc.perform(patch(BASE_URL+"/{id}/status",id).with(banker())
                    .contentType(MediaType.APPLICATION_JSON).content(statusRequest("SUSPENDED",0)))
                    .andExpect(status().isOk());
            assertThat(findCustomer(id).getStatus()).isEqualTo(CustomerStatus.SUSPENDED);
        } finally {
            docker.unpauseContainerCmd(redis.getContainerId()).exec();
        }
    }
}
