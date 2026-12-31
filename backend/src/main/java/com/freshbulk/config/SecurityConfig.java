package com.freshbulk.config;

import com.freshbulk.security.CustomAccessDeniedHandler;
import com.freshbulk.security.JwtAuthenticationEntryPoint;
import com.freshbulk.security.JwtAuthenticationFilter;
import com.freshbulk.security.Sha256PreHashingBCryptPasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Stateless JWT + Cookie-CSRF Spring Security configuration with endpoint and method-level RBAC.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    @Value("${app.swagger.enabled:false}")
    private boolean swaggerEnabled;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new Sha256PreHashingBCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Apply CSRF token verification strictly to cookie-authenticated state-changing endpoints
        RequestMatcher cookieAuthCsrfMatcher = request ->
                HttpMethod.POST.matches(request.getMethod())
                        && ("/api/v1/auth/refresh".equals(request.getRequestURI())
                        || "/api/v1/auth/logout".equals(request.getRequestURI())
                        || "/api/v1/auth/logout-all".equals(request.getRequestURI()));

        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookiePath("/");

        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfRequestHandler)
                        .requireCsrfProtectionMatcher(cookieAuthCsrfMatcher)
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .contentTypeOptions(Customizer.withDefaults())
                        .referrerPolicy(ref -> ref.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; frame-ancestors 'none'"))
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    auth.requestMatchers("/api/v1/health", "/actuator/health").permitAll();
                    auth.requestMatchers("/actuator/prometheus", "/actuator/info").hasRole("SUPER_ADMIN");
                    auth.requestMatchers(HttpMethod.GET,
                            "/api/v1/public/**",
                            "/api/v1/categories/**",
                            "/api/v1/products/**",
                            "/api/v1/search/**",
                            "/api/v1/prices/**",
                            "/api/v1/delivery-zones/**",
                            "/api/v1/delivery/zones",
                            "/api/v1/delivery/slots",
                            "/api/v1/uploads/**"
                    ).permitAll();
                    auth.requestMatchers(HttpMethod.POST,
                            "/api/v1/products/*/price-preview",
                            "/api/v1/delivery/check-serviceability",
                            "/api/v1/delivery/calculate-charge",
                            "/api/v1/payments/razorpay/webhook"
                    ).permitAll();
                    auth.requestMatchers(
                            "/api/v1/auth/csrf",
                            "/api/v1/auth/login",
                            "/api/v1/auth/register/**",
                            "/api/v1/auth/verify-email",
                            "/api/v1/auth/resend-verification",
                            "/api/v1/auth/email/verify",
                            "/api/v1/auth/email/resend",
                            "/api/v1/auth/forgot-password",
                            "/api/v1/auth/verify-reset-otp",
                            "/api/v1/auth/reset-password",
                            "/api/v1/auth/invitation/**",
                            "/api/v1/auth/refresh",
                            "/api/v1/auth/logout",
                            "/api/v1/auth/logout-all"
                    ).permitAll();

                    if (swaggerEnabled) {
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll();
                    }

                    auth.requestMatchers("/api/v1/super-admin/**").hasRole("SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN");
                    auth.requestMatchers(
                            "/api/v1/orders/*/invoice",
                            "/api/v1/orders/*/payments",
                            "/api/v1/orders/*/tracking",
                            "/api/v1/orders/track/*",
                            "/api/v1/invoices/**",
                            "/api/v1/refunds/**"
                    ).hasAnyRole("CUSTOMER", "ADMIN", "SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/payments/**").hasAnyRole("CUSTOMER", "ADMIN", "SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/customer/**", "/api/v1/wishlist/**", "/api/v1/cart/**", "/api/v1/checkout/**", "/api/v1/orders/**").hasRole("CUSTOMER");
                    auth.requestMatchers("/api/v1/supplier/**").hasAuthority("ROLE_SUPPLIER_APPROVED");
                    auth.requestMatchers("/api/v1/delivery-partner/kyc/**").hasRole("DELIVERY_PARTNER");
                    auth.requestMatchers("/api/v1/delivery/**", "/api/v1/delivery-partner/**").hasAuthority("ROLE_DELIVERY_APPROVED");

                    auth.requestMatchers(
                            "/api/v1/users/**",
                            "/api/v1/profile/**",
                            "/api/v1/account/**",
                            "/api/v1/addresses/**",
                            "/api/v1/notifications/**",
                            "/api/v1/sessions/**",
                            "/api/v1/auth/me",
                            "/api/v1/auth/sessions/**",
                            "/api/v1/auth/change-password"
                    ).authenticated();

                    auth.anyRequest().authenticated();
                });

        return http.build();
    }
}
