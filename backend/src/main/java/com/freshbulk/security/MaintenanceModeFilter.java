package com.freshbulk.security;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.entity.BusinessSettings;
import com.freshbulk.service.BusinessSettingsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;

/**
 * Enforces Super Admin Maintenance Mode across transactional storefront/cart/checkout/order APIs
 * while keeping health checks, auth recovery, Razorpay webhooks, and admin/super-admin operations online.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class MaintenanceModeFilter extends OncePerRequestFilter {

    private final ObjectProvider<BusinessSettingsService> settingsServiceProvider;
    private final JsonMapper jsonMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/api/")
                || uri.startsWith("/api/v1/health")
                || uri.startsWith("/api/v1/auth/")
                || uri.startsWith("/api/v1/public/")
                || uri.startsWith("/api/v1/admin/")
                || uri.startsWith("/api/v1/super-admin/")
                || uri.startsWith("/api/v1/payments/razorpay/webhook");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            BusinessSettingsService settingsService = settingsServiceProvider.getIfAvailable();
            if (settingsService == null) {
                filterChain.doFilter(request, response);
                return;
            }
            BusinessSettings settings = settingsService.getOrInitializeSettings();
            if (settings.isMaintenanceMode()) {
                response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                String msg = settings.getMaintenanceMessage() != null && !settings.getMaintenanceMessage().isBlank()
                        ? settings.getMaintenanceMessage()
                        : "Arun Wholesale Mandi is temporarily undergoing scheduled maintenance.";
                response.getWriter().write(jsonMapper.writeValueAsString(ApiResponse.error(
                        "MAINTENANCE_MODE",
                        msg,
                        Map.of("estimatedEnd", settings.getMaintenanceEstimatedEnd() != null ? settings.getMaintenanceEstimatedEnd() : "")
                )));
                return;
            }
        } catch (Exception ignored) {
            // Do not crash normal requests if DB settings table hasn't initialized in lightweight unit tests
        }
        filterChain.doFilter(request, response);
    }
}
