package com.freshbulk.security;

import com.freshbulk.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Arrays;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

/**
 * Configurable sliding-window HTTP rate limiter for report exports, business assistant queries,
 * and general API endpoints. Honors X-Forwarded-For only from explicitly trusted reverse proxies.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
@RequiredArgsConstructor
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private final JsonMapper jsonMapper;

    @Value("${app.security.reports-rate-limit-per-min:10}")
    private int reportsLimitPerMin;

    @Value("${app.security.assistant-rate-limit-per-min:20}")
    private int assistantLimitPerMin;

    @Value("${app.security.general-rate-limit-per-min:180}")
    private int generalLimitPerMin;

    @Value("${app.security.trusted-proxies:127.0.0.1,::1}")
    private String trustedProxiesRaw;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") || "/api/v1/health".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        int limit;
        String bucketGroup;
        if (path.startsWith("/api/v1/admin/reports/generate")) {
            limit = reportsLimitPerMin;
            bucketGroup = "REPORTS";
        } else if (path.startsWith("/api/v1/admin/assistant/query")) {
            limit = assistantLimitPerMin;
            bucketGroup = "ASSISTANT";
        } else {
            limit = generalLimitPerMin;
            bucketGroup = "GENERAL";
        }

        if (limit <= 0) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = resolveClientIp(request);
        String key = bucketGroup + ":" + clientIp;
        long now = System.currentTimeMillis();
        long cutoff = now - 60_000L;

        Deque<Long> deque = buckets.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= limit) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader("Retry-After", "60");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write(jsonMapper.writeValueAsString(
                        ApiResponse.errorWithCode("RATE_LIMIT_EXCEEDED",
                                "Rate limit exceeded for " + bucketGroup + ". Please retry after 60 seconds.")));
                return;
            }
            deque.addLast(now);
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        Set<String> trusted = Arrays.stream(trustedProxiesRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        if (trusted.contains(remoteAddr)) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
        }
        return remoteAddr != null ? remoteAddr : "unknown";
    }
}
