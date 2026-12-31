package com.freshbulk;

import com.freshbulk.config.ProductionConfigValidator;
import com.freshbulk.entity.BusinessSettings;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.repository.BusinessSettingsRepository;
import com.freshbulk.repository.MfaRecoveryCodeRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import com.freshbulk.service.TotpMfaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase10;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.security.assistant-rate-limit-per-min=3",
        "app.jwt.secret=TestOnlyPhase10FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase10ProductionHardeningTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private TotpMfaService totpMfaService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private BusinessSettingsRepository settingsRepository;
    @Autowired private MfaRecoveryCodeRepository recoveryCodeRepository;

    private User superAdmin;
    private User customer;

    @BeforeEach
    void setUp() {
        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                roleRepository.save(r);
            }
        }
        BusinessSettings bs = settingsRepository.findTopByOrderByIdAsc().orElseGet(BusinessSettings::new);
        bs.setMaintenanceMode(false);
        settingsRepository.save(bs);

        superAdmin = getOrCreateUser("Super Admin P10", "super10@freshbulk.test", "+919100000001", RoleName.SUPER_ADMIN);
        customer = getOrCreateUser("Buyer P10", "buyer10@freshbulk.test", "+919100000002", RoleName.CUSTOMER);
    }

    @Test
    void requestCorrelationHeadersMaintenanceModeMfaPrivacyAndRateLimitingWorkCleanly() throws Exception {
        String superToken = tokenFor(superAdmin, RoleName.SUPER_ADMIN);
        String custToken = tokenFor(customer, RoleName.CUSTOMER);

        // 1. X-Request-ID correlation header + response body field + security headers
        mockMvc.perform(get("/api/v1/health").header("X-Request-ID", "test-req-123456"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-ID", "test-req-123456"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(jsonPath("$.requestId").value("test-req-123456"));

        // 2. Opt-in TOTP MFA enrollment, verification, recovery code, and disable
        assertThat(superAdmin.isMfaEnabled()).isFalse();
        MvcResult enrollRes = mockMvc.perform(post("/api/v1/account/mfa/enroll")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andReturn();
        String base32Secret = objectMapper.readTree(enrollRes.getResponse().getContentAsString())
                .path("data").path("secret").asText();

        long currentBucket = Instant.now().getEpochSecond() / 30L;
        String liveOtp = totpMfaService.generateCodeForStep(TotpMfaService.decodeBase32(base32Secret), currentBucket);

        MvcResult confirmRes = mockMvc.perform(post("/api/v1/account/mfa/confirm")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", liveOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mfaEnabled").value(true))
                .andReturn();
        String firstRecoveryCode = objectMapper.readTree(confirmRes.getResponse().getContentAsString())
                .path("data").path("recoveryCodes").get(0).asText();
        assertThat(recoveryCodeRepository.findByUserIdAndUsedAtIsNull(superAdmin.getId())).hasSize(8);

        mockMvc.perform(post("/api/v1/account/mfa/disable")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", firstRecoveryCode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mfaEnabled").value(false));

        // 3. Privacy data export + submission + Admin completion
        mockMvc.perform(get("/api/v1/account/privacy/export-data").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.account.email").value("buyer10@freshbulk.test"))
                .andExpect(jsonPath("$.data.retentionPolicyNote").exists());

        MvcResult prSubmit = mockMvc.perform(post("/api/v1/account/privacy/requests")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requestType", "DATA_CORRECTION", "reason", "Fix GST spelling"))))
                .andExpect(status().isOk())
                .andReturn();
        Long prId = objectMapper.readTree(prSubmit.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/privacy-requests/" + prId + "/process")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "resolutionNotes", "Updated cleanly"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requestStatus").value("COMPLETED"));

        // 4. Super Admin System Overview + Maintenance Mode (blocks storefront/cart with 503, keeps admin/health open)
        mockMvc.perform(get("/api/v1/super-admin/system/overview").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationVersion").exists())
                .andExpect(jsonPath("$.data.jvmMemoryUsedMb").exists());

        mockMvc.perform(post("/api/v1/super-admin/system/maintenance")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", true, "message", "Upgrading indexes", "estimatedEnd", "02:00 IST"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/public/maintenance-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maintenanceMode").value(true));

        mockMvc.perform(get("/api/v1/cart").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_MODE"));

        mockMvc.perform(post("/api/v1/super-admin/system/maintenance")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isOk());

        // 5. Rate Limit Filter triggers HTTP 429 cleanly after configured threshold
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/admin/assistant/query")
                            .header("Authorization", "Bearer " + superToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("question", "sales today"))))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/admin/assistant/query")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "sales today"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void productionConfigValidatorRejectsWeakSecrets() {
        ProductionConfigValidator validator = new ProductionConfigValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "short");
        ReflectionTestUtils.setField(validator, "dbPassword", "secret");
        assertThatThrownBy(validator::validateProductionSecrets)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    private User getOrCreateUser(String name, String email, String phone, RoleName roleName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPhoneNumber(phone);
            u.setPasswordHash(passwordEncoder.encode("StrongPass#2026"));
            u.setAccountStatus(AccountStatus.ACTIVE);
            u.setEmailVerified(true);
            u.setEmailVerifiedAt(Instant.now());
            u = userRepository.save(u);
            Role r = roleRepository.findByName(roleName).orElseThrow();
            userRoleRepository.save(new UserRole(u, r));
            return u;
        });
    }

    private String tokenFor(User user, RoleName role) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("User-Agent", "Phase10-JUnit");
        var session = authSessionService.createSession(user, "tab-p10-" + user.getId(), req);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
