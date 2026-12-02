
package com.finova.banking.system.controller;

import com.finova.banking.common.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<Map<String, String>>> getStatus() {

        Map<String, String> data = Map.of(
                "application", "Finova Digital Banking",
                "version", "1.0.0",
                "status", "RUNNING");

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Finova backend is operational",
                        data));
    }
}
