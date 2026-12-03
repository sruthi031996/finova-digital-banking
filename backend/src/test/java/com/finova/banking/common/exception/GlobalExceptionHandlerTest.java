
package com.finova.banking.common.exception;

import com.finova.banking.customer.dto.CreateCustomerRequest;

import jakarta.validation.Valid;
import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestExceptionController.class)
@Import({
        GlobalExceptionHandler.class,
        GlobalExceptionHandlerTest.TestExceptionController.class
})
class GlobalExceptionHandlerTest {
    private static final String BASE_URL = "/test/exceptions";

    @Autowired
    private MockMvc mockMvc;

    @RestController
    @RequestMapping("/test/exceptions")
    public static class TestExceptionController {

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException(
                    "Customer not found");
        }

        @GetMapping("/duplicate")
        public void duplicate() {
            throw new DuplicateResourceException(
                    "Customer email already exists");
        }

        @GetMapping("/business-rule")
        public void businessRule() {
            throw new BusinessRuleException(
                    "Customer must be at least 18 years old");
        }

        @GetMapping("/version-conflict")
        public void versionConflict() {
            throw new VersionConflictException(
                    "Customer version is outdated");
        }

        @GetMapping("/optimistic-lock")
        public void optimisticLock() {
            throw new OptimisticLockException(
                    "Internal optimistic locking details");
        }

        @GetMapping("/data-integrity")
        public void dataIntegrity() {
            throw new DataIntegrityViolationException(
                    "Internal database constraint details");
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new IllegalStateException(
                    "Sensitive internal implementation details");
        }

        @PostMapping("/validation")
        public void validate(
                @Valid @RequestBody CreateCustomerRequest request) {
            // Validation is performed by Spring MVC.
        }
    }

    @Test
    @DisplayName("Should return 404 for missing resource")
    void shouldHandleResourceNotFound() throws Exception {

        mockMvc.perform(get(BASE_URL + "/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message")
                        .value("Customer not found"))
                .andExpect(jsonPath("$.path")
                        .value(BASE_URL + "/not-found"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    @DisplayName("Should return 409 for duplicate resource")
    void shouldHandleDuplicateResource() throws Exception {

        mockMvc.perform(get(BASE_URL + "/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"))
                .andExpect(jsonPath("$.message")
                        .value("Customer email already exists"));
    }

    @Test
    @DisplayName("Should return 400 for business rule violation")
    void shouldHandleBusinessRuleViolation() throws Exception {

        mockMvc.perform(get(BASE_URL + "/business-rule"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message")
                        .value("Customer must be at least 18 years old"));
    }

    @Test
    @DisplayName("Should return 409 for stale resource version")
    void shouldHandleVersionConflict() throws Exception {

        mockMvc.perform(get(BASE_URL + "/version-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"))
                .andExpect(jsonPath("$.message")
                        .value("The resource has been modified. Refresh and retry."));
    }

    @Test
    @DisplayName("Should handle JPA optimistic locking exception")
    void shouldHandleOptimisticLockException() throws Exception {

        mockMvc.perform(get(BASE_URL + "/optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"))
                .andExpect(content().string(
                        not(containsString(
                                "Internal optimistic locking details"))));
    }

    @Test
    @DisplayName("Should return secure database constraint error")
    void shouldHandleDataIntegrityViolation() throws Exception {

        mockMvc.perform(get(BASE_URL + "/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DATA_INTEGRITY_VIOLATION"))
                .andExpect(jsonPath("$.message")
                        .value("The request violates a database constraint"))
                .andExpect(content().string(
                        not(containsString(
                                "Internal database constraint details"))));
    }

    @Test
    @DisplayName("Should return secure 500 response for unexpected errors")
    void shouldHandleUnexpectedException() throws Exception {

        mockMvc.perform(get(BASE_URL + "/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode")
                        .value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred"))
                .andExpect(content().string(
                        not(containsString(
                                "Sensitive internal implementation details"))))
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    @DisplayName("Should return field-level validation errors")
    void shouldHandleValidationErrors() throws Exception {

        String request = """
                {
                    "firstName": "",
                    "lastName": "Morgan",
                    "email": "invalid-email",
                    "phoneNumber": "+15550101234",
                    "dateOfBirth": "1995-05-15"
                }
                """;

        mockMvc.perform(post(BASE_URL + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message")
                        .value("Request validation failed"))
                .andExpect(jsonPath("$.errors.firstName",
                        hasItem("First name is required")))
                .andExpect(jsonPath("$.errors.email",
                        hasItem("Email must be valid")));
    }

    @Test
    @DisplayName("Should return 400 for malformed JSON")
    void shouldHandleMalformedJson() throws Exception {

        mockMvc.perform(post(BASE_URL + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message")
                        .value("Request body contains invalid or malformed data"));
    }

    @Test
    @DisplayName("Should return 400 for missing request body")
    void shouldHandleMissingRequestBody() throws Exception {

        mockMvc.perform(post(BASE_URL + "/validation")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("Should preserve HTTP 405 for unsupported methods")
    void shouldHandleUnsupportedHttpMethod() throws Exception {

        mockMvc.perform(post(BASE_URL + "/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode")
                        .value("HTTP_405"))
                .andExpect(header().string("Allow",
                        containsString("GET")));
    }

    @Test
    @DisplayName("Should preserve HTTP 404 for unknown endpoints")
    void shouldHandleUnknownEndpoint() throws Exception {

        mockMvc.perform(get(BASE_URL + "/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("HTTP_404"));
    }
}
