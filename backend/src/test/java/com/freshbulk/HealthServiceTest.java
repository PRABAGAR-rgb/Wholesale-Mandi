package com.freshbulk;

import com.freshbulk.dto.HealthResponse;
import com.freshbulk.service.HealthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private HealthService healthService;

    @BeforeEach
    void setUp() {
        healthService = new HealthService(jdbcTemplate);
        ReflectionTestUtils.setField(healthService, "applicationName", "FreshBulk");
        ReflectionTestUtils.setField(healthService, "applicationVersion", "1.0.0");
    }

    @Test
    void checkHealth_whenSelectOneSucceeds_returnsUpAndConnected() {
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

        HealthResponse response = healthService.checkHealth();

        assertThat(response.getApplication()).isEqualTo("FreshBulk");
        assertThat(response.getStatus()).isEqualTo("UP");
        assertThat(response.getDatabase()).isEqualTo("CONNECTED");
        assertThat(response.getVersion()).isEqualTo("1.0.0");
    }

    @Test
    void checkHealth_whenJdbcThrows_returnsDownAndDisconnected() {
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("Connection refused"));

        HealthResponse response = healthService.checkHealth();

        assertThat(response.getApplication()).isEqualTo("FreshBulk");
        assertThat(response.getStatus()).isEqualTo("DOWN");
        assertThat(response.getDatabase()).isEqualTo("DISCONNECTED");
        assertThat(response.getVersion()).isEqualTo("1.0.0");
    }
}
