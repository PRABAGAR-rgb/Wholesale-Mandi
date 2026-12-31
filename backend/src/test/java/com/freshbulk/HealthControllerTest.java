package com.freshbulk;

import com.freshbulk.config.CorsConfig;
import com.freshbulk.config.SecurityConfig;
import com.freshbulk.controller.HealthController;
import com.freshbulk.dto.HealthResponse;
import com.freshbulk.security.CustomAccessDeniedHandler;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.security.CustomUserDetailsService;
import com.freshbulk.security.JwtAuthenticationEntryPoint;
import com.freshbulk.security.JwtAuthenticationFilter;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.HealthService;
import com.freshbulk.service.SecurityAuditService;
import com.freshbulk.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import({
        SecurityConfig.class,
        CorsConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthService healthService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private AuthSessionService authSessionService;

    @MockitoBean
    private SecurityAuditService securityAuditService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void getHealth_whenDatabaseConnected_returnsOk() throws Exception {
        HealthResponse healthy = HealthResponse.builder()
                .application("FreshBulk")
                .status("UP")
                .database("CONNECTED")
                .version("1.0.0")
                .build();

        when(healthService.checkHealth()).thenReturn(healthy);

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("FreshBulk backend is operational"))
                .andExpect(jsonPath("$.data.application").value("FreshBulk"))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.database").value("CONNECTED"))
                .andExpect(jsonPath("$.data.version").value("1.0.0"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void getHealth_whenDatabaseDisconnected_returnsServiceUnavailable() throws Exception {
        HealthResponse unhealthy = HealthResponse.builder()
                .application("FreshBulk")
                .status("DOWN")
                .database("DISCONNECTED")
                .version("1.0.0")
                .build();

        when(healthService.checkHealth()).thenReturn(unhealthy);

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("FreshBulk database connection is unavailable"))
                .andExpect(jsonPath("$.data.application").value("FreshBulk"))
                .andExpect(jsonPath("$.data.status").value("DOWN"))
                .andExpect(jsonPath("$.data.database").value("DISCONNECTED"))
                .andExpect(jsonPath("$.data.version").value("1.0.0"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void protectedEndpoint_withoutAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/private-check"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }
}
