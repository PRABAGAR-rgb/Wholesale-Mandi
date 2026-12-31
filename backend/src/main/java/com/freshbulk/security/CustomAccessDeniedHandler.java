package com.freshbulk.security;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.service.SecurityAuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final JsonMapper jsonMapper;
    private final SecurityAuditService auditService;
    private final UserRepository userRepository;

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof CustomUserDetails principal) {
                userRepository.findById(principal.getId()).ifPresent(user ->
                        auditService.recordEventInNewTransaction(
                                user,
                                SecurityEventType.UNAUTHORIZED_ACCESS_ATTEMPT,
                                SecurityEventStatus.BLOCKED,
                                request,
                                "Denied access to " + request.getMethod() + " " + request.getRequestURI()
                        ));
            }
        } catch (Exception ignored) {
            // Do not mask the HTTP 403 response if audit logging fails
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(
                response.getWriter(),
                ApiResponse.error("You do not have permission to access this resource")
        );
    }
}
