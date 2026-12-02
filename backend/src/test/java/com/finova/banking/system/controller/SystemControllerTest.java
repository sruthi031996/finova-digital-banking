
package com.finova.banking.system.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SystemController.class)
class SystemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String STATUS_ENDPOINT = "/api/v1/system/status";

    @Test
    @DisplayName("Should return HTTP 200 for system status")
    void shouldReturnHttp200() throws Exception {

        mockMvc.perform(get(STATUS_ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(content()
                        .contentTypeCompatibleWith("application/json"));
    }

    @Test
    @DisplayName("Should return successful API response")
    void shouldReturnSuccessfulResponse() throws Exception {

        mockMvc.perform(get(STATUS_ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Finova backend is operational"));
    }

    @Test
    @DisplayName("Should return correct application details")
    void shouldReturnApplicationDetails() throws Exception {

        mockMvc.perform(get(STATUS_ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.application")
                        .value("Finova Digital Banking"))
                .andExpect(jsonPath("$.data.version")
                        .value("1.0.0"))
                .andExpect(jsonPath("$.data.status")
                        .value("RUNNING"));
    }

    @Test
    @DisplayName("Should return a valid ISO-8601 timestamp")
    void shouldReturnValidTimestamp() throws Exception {

        mockMvc.perform(get(STATUS_ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(result -> {
                    String response = result.getResponse()
                            .getContentAsString();

                    String timestamp = com.jayway.jsonpath.JsonPath
                            .read(response, "$.timestamp");

                    assertDoesNotThrow(() -> Instant.parse(timestamp));
                });
    }

    @Test
    @DisplayName("Should reject unsupported POST request")
    void shouldRejectUnsupportedHttpMethod() throws Exception {

        mockMvc.perform(post(STATUS_ENDPOINT))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("Should return 404 for invalid endpoint")
    void shouldReturn404ForInvalidEndpoint() throws Exception {

        mockMvc.perform(get("/api/v1/system/invalid"))
                .andExpect(status().isNotFound());
    }
}
