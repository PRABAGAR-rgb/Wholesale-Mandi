package com.freshbulk.service;

import com.freshbulk.dto.HealthResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Service responsible for verifying application and MySQL database readiness.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthService {

    private final JdbcTemplate jdbcTemplate;

    @Value("${spring.application.name:FreshBulk}")
    private String applicationName;

    @Value("${app.version:1.0.0}")
    private String applicationVersion;

    /**
     * Executes a lightweight query against MySQL and builds the health payload.
     *
     * @return HealthResponse reflecting live database connectivity
     */
    public HealthResponse checkHealth() {
        boolean databaseConnected = isDatabaseConnected();
        return HealthResponse.builder()
                .application(applicationName)
                .status(databaseConnected ? "UP" : "DOWN")
                .database(databaseConnected ? "CONNECTED" : "DISCONNECTED")
                .version(applicationVersion)
                .build();
    }

    private boolean isDatabaseConnected() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return result != null && result == 1;
        } catch (DataAccessException ex) {
            log.warn("Database connectivity check failed: {}", ex.getMostSpecificCause().getMessage());
            return false;
        }
    }
}
