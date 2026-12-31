package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.HealthResponse;
import com.freshbulk.service.HealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health check controller exposing backend and database readiness status.
 */
@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
@Tag(name = "Health", description = "Backend and database connectivity health check endpoints")
public class HealthController {

    private final HealthService healthService;

    /**
     * Verifies backend availability and real MySQL connectivity.
     *
     * @return HTTP 200 when connected, HTTP 503 when MySQL is unavailable
     */
    @GetMapping
    @Operation(summary = "Check system health", description = "Verifies backend and MySQL database connectivity.")
    public ResponseEntity<ApiResponse<HealthResponse>> getHealth() {
        HealthResponse health = healthService.checkHealth();
        if ("CONNECTED".equalsIgnoreCase(health.getDatabase())) {
            return ResponseEntity.ok(
                    ApiResponse.ok("FreshBulk backend is operational", health)
            );
        }

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error("FreshBulk database connection is unavailable", health));
    }
}
