package com.freshbulk.security;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Set;

/**
 * Validates Bearer JWT access tokens, verifies live server-side {@code AuthSession} binding
 * and {@code AccountStatus.ACTIVE}, and prevents cross-tab session substitution attacks.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> PASSWORD_CHANGE_ALLOWED_PATHS = Set.of(
            "/api/v1/auth/change-password",
            "/api/v1/auth/logout",
            "/api/v1/auth/logout-all",
            "/api/v1/auth/refresh",
            "/api/v1/auth/me",
            "/api/v1/users/me",
            "/api/v1/health",
            "/actuator/health"
    );

    private final JwtService jwtService;
    private final AuthSessionService authSessionService;
    private final CustomUserDetailsService userDetailsService;
    private final JsonMapper jsonMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7).trim();
        if (!StringUtils.hasText(token)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtService.parseAndValidateClaims(token);
            Long userId = Long.parseLong(claims.getSubject());
            String sessionIdentifier = jwtService.extractSessionIdentifier(claims);

            String headerSessionId = request.getHeader("X-Auth-Session-Id");
            String headerTabInstanceId = request.getHeader("X-Tab-Instance-Id");

            authSessionService.validateActiveSessionForJwt(
                    sessionIdentifier,
                    userId,
                    headerSessionId,
                    headerTabInstanceId,
                    request
            );

            CustomUserDetails userDetails = userDetailsService
                    .loadUserById(userId)
                    .withSessionIdentifier(sessionIdentifier);

            if (userDetails.getAccountStatus() != AccountStatus.ACTIVE) {
                SecurityContextHolder.clearContext();
                writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Account is not active");
                return;
            }

            String requestUri = request.getRequestURI();
            if (userDetails.isPasswordChangeRequired() && !PASSWORD_CHANGE_ALLOWED_PATHS.contains(requestUri)) {
                writeJsonError(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "Password change is required before accessing this resource"
                );
                return;
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities()
                    );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            log.debug("JWT authentication rejected: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getWriter(), ApiResponse.error(message));
    }
}
