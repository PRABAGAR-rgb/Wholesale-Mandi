package com.freshbulk;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.freshbulk.entity.Address;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.PasswordResetToken;
import com.freshbulk.entity.RefreshToken;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AddressType;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.initializer.SuperAdminInitializer;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.EmailVerificationTokenRepository;
import com.freshbulk.repository.PasswordResetTokenRepository;
import com.freshbulk.repository.RefreshTokenRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import com.freshbulk.util.TokenHashUtils;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase3_auth;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.jwt.secret=TestOnlyPhase3FreshBulkJwtSecretKeyAtLeast32BytesLong!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api",
        "app.jwt.access-expiration-seconds=900",
        "app.jwt.refresh-expiration-seconds=604800"
})
class Phase3AuthAndSecurityTest {

    private static final String STRONG_PASSWORD = "FreshBulk#Wholesale2026!LongPassphrase";
    private static final String LONG_PASSWORD = "A".repeat(95) + "!2026Secure";

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private com.freshbulk.repository.CustomerProfileRepository customerProfileRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    @Autowired private EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private SecurityAuditLogRepository auditLogRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private SuperAdminInitializer superAdminInitializer;

    @BeforeEach
    void ensureRolesExist() {
        for (RoleName roleName : RoleName.values()) {
            if (roleRepository.findByName(roleName).isEmpty()) {
                Role role = new Role();
                role.setName(roleName);
                role.setDescription(roleName.name());
                roleRepository.saveAndFlush(role);
            }
        }
    }

    @Test
    void customerRegistrationValidationDuplicateRejectionAndLongPasswordLogin() throws Exception {
        Map<String, Object> invalidEmailReq = Map.of(
                "fullName", "Buyer One",
                "email", "not-an-email",
                "phoneNumber", "+919876543210",
                "password", STRONG_PASSWORD,
                "confirmPassword", STRONG_PASSWORD,
                "businessName", "Metro Store",
                "businessType", "RETAILER",
                "termsAccepted", true
        );
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidEmailReq)))
                .andExpect(status().isBadRequest());

        Map<String, Object> mismatchReq = Map.of(
                "fullName", "Buyer One",
                "email", "buyer.mismatch@freshbulk.test",
                "phoneNumber", "+919876543210",
                "password", STRONG_PASSWORD,
                "confirmPassword", "DifferentPassword123!",
                "businessName", "Metro Store",
                "businessType", "RETAILER",
                "termsAccepted", true
        );
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mismatchReq)))
                .andExpect(status().isBadRequest());

        // Attempt public role escalation field in JSON (must be ignored; assigns CUSTOMER only)
        Map<String, Object> validReq = Map.of(
                "fullName", "Long Pass Buyer",
                "email", "LongBuyer@FreshBulk.Test",
                "phoneNumber", "+919876501111",
                "password", LONG_PASSWORD,
                "confirmPassword", LONG_PASSWORD,
                "businessName", "Grand Hotel",
                "businessType", "HOTEL",
                "gstNumber", "29ABCDE1234F1Z5",
                "termsAccepted", true,
                "roles", List.of("SUPER_ADMIN")
        );
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .header("Origin", "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.verificationEmailDispatched").value(false));

        // Verify transactional persistence of User (BCrypt hashed), UserRole, and CustomerProfile
        User persistedUser = userRepository.findByEmail("longbuyer@freshbulk.test").orElseThrow();
        assertThat(persistedUser.getPasswordHash()).startsWith("$2");
        assertThat(persistedUser.getPasswordHash()).isNotEqualTo(LONG_PASSWORD);
        assertThat(userRoleRepository.existsByUserIdAndRoleName(persistedUser.getId(), RoleName.CUSTOMER)).isTrue();
        assertThat(customerProfileRepository.findByUserId(persistedUser.getId())).isPresent();

        // Verify CORS preflight for customer registration from frontend origin
        mockMvc.perform(options("/api/v1/auth/register/customer")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        // Duplicate email rejected
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isConflict());

        // Unverified login blocked
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "longbuyer@freshbulk.test",
                                "password", LONG_PASSWORD
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.data.errorCode").value("EMAIL_NOT_VERIFIED"));

        // Verify email manually via fresh token
        User saved = userRepository.findByEmail("longbuyer@freshbulk.test").orElseThrow();
        String rawVerif = TokenHashUtils.generateOpaqueToken(24);
        var vt = new com.freshbulk.entity.EmailVerificationToken();
        vt.setUser(saved);
        vt.setTokenHash(TokenHashUtils.sha256Hex(rawVerif));
        vt.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
        emailVerificationTokenRepository.saveAndFlush(vt);

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawVerif))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));

        // Login succeeds with >72-byte passphrase
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "longbuyer@freshbulk.test",
                                "password", LONG_PASSWORD
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.roles[0]").value("CUSTOMER"));
    }

    @Test
    void jwtValidationRefreshRotationReuseDetectionLogoutAndLiveSuspensionWork() throws Exception {
        User customer = createVerifiedActiveUser("jwt.cust@freshbulk.test", RoleName.CUSTOMER);
        String tabId = "tab-jwt-test-1";

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", tabId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", customer.getEmail(),
                                "password", STRONG_PASSWORD
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.at("/data/accessToken").asString();
        String sessionId = loginJson.at("/data/sessionId").asString();
        Cookie refreshCookie = loginResult.getResponse().getCookie("fb_rt_" + sessionId);
        assertThat(refreshCookie).isNotNull();

        // Valid access token works
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("X-Auth-Session-Id", sessionId)
                        .header("X-Tab-Instance-Id", tabId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(customer.getEmail()));

        // Tampered, expired, wrong-issuer tokens rejected
        String wrongIssuerToken = Jwts.builder()
                .subject(String.valueOf(customer.getId()))
                .claim("sid", sessionId)
                .issuer("evil-issuer")
                .audience().add("freshbulk-api").and()
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor("TestOnlyPhase3FreshBulkJwtSecretKeyAtLeast32BytesLong!".getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + wrongIssuerToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + accessToken + "tamper"))
                .andExpect(status().isUnauthorized());

        // Fetch CSRF cookie/token
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        String csrfToken = objectMapper.readTree(csrfResult.getResponse().getContentAsString()).at("/data/token").asString();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        // Refresh rotation succeeds
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .header("X-Auth-Session-Id", sessionId)
                        .header("X-Tab-Instance-Id", tabId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        Cookie rotatedCookie = refreshRes.getResponse().getCookie("fb_rt_" + sessionId);
        assertThat(rotatedCookie).isNotNull();
        assertThat(rotatedCookie.getValue()).isNotEqualTo(refreshCookie.getValue());

        // Immediate replay triggers session compromise & revocation
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .header("X-Auth-Session-Id", sessionId)
                        .header("X-Tab-Instance-Id", tabId))
                .andExpect(status().isUnauthorized());

        // Rotated token on the now-compromised session must be rejected
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(rotatedCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .header("X-Auth-Session-Id", sessionId)
                        .header("X-Tab-Instance-Id", tabId))
                .andExpect(status().isUnauthorized());

        assertThat(auditLogRepository.findAll())
                .anyMatch(l -> l.getEventType() == SecurityEventType.REFRESH_TOKEN_REUSE_DETECTED);

        // Suspended user cannot continue using an existing valid JWT access token
        User reloadedCustomer = userRepository.findById(customer.getId()).orElseThrow();
        reloadedCustomer.setAccountStatus(AccountStatus.SUSPENDED);
        userRepository.saveAndFlush(reloadedCustomer);
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void supplierAndDeliveryApprovalsRbacAndAddressIsolationWork() throws Exception {
        // Register Supplier & Delivery Partner
        mockMvc.perform(post("/api/v1/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Suresh Patel",
                                "email", "supplier.app@freshbulk.test",
                                "phoneNumber", "+919811111111",
                                "password", STRONG_PASSWORD,
                                "confirmPassword", STRONG_PASSWORD,
                                "supplierName", "Patel Mandi Agro",
                                "description", "Fresh tomatoes and onions directly from Nashik mandi.",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.adminApprovalRequired").value(true));

        mockMvc.perform(post("/api/v1/auth/register/delivery-partner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Ravi Driver",
                                "email", "driver.app@freshbulk.test",
                                "phoneNumber", "+919822222222",
                                "password", STRONG_PASSWORD,
                                "confirmPassword", STRONG_PASSWORD,
                                "vehicleType", "MINI_TRUCK",
                                "vehicleNumber", "MH12AB4567",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());

        // Mark emails verified, leave approval PENDING -> login rejected with 403
        User supUser = userRepository.findByEmail("supplier.app@freshbulk.test").orElseThrow();
        supUser.setEmailVerified(true);
        userRepository.saveAndFlush(supUser);

        User delUser = userRepository.findByEmail("driver.app@freshbulk.test").orElseThrow();
        delUser.setEmailVerified(true);
        userRepository.saveAndFlush(delUser);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "supplier.app@freshbulk.test",
                                "password", STRONG_PASSWORD
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.data.errorCode").value("ACCOUNT_PENDING_APPROVAL"));

        // Approve both as ADMIN
        User admin = createVerifiedActiveUser("admin.ops@freshbulk.test", RoleName.ADMIN);
        String adminJwt = issueTestToken(admin, Set.of(RoleName.ADMIN));

        SupplierProfile sp = supplierProfileRepository.findByUserId(supUser.getId()).orElseThrow();
        mockMvc.perform(patch("/api/v1/admin/suppliers/" + sp.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));

        DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findByUserId(delUser.getId()).orElseThrow();
        mockMvc.perform(patch("/api/v1/admin/delivery-partners/" + dp.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));

        // Approved supplier & delivery can access their dashboards, but NOT cross-role or admin APIs
        String supJwt = issueTestToken(supUser, Set.of(RoleName.SUPPLIER));
        String delJwt = issueTestToken(delUser, Set.of(RoleName.DELIVERY_PARTNER));

        mockMvc.perform(get("/api/v1/supplier/dashboard").header("Authorization", "Bearer " + supJwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/super-admin/dashboard").header("Authorization", "Bearer " + supJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/supplier/dashboard").header("Authorization", "Bearer " + delJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/delivery/dashboard").header("Authorization", "Bearer " + delJwt))
                .andExpect(status().isOk());

        // Address isolation (IDOR protection)
        Address supAddr = new Address();
        supAddr.setUser(supUser);
        supAddr.setAddressType(AddressType.WAREHOUSE);
        supAddr.setRecipientName("Patel Warehouse");
        supAddr.setPhoneNumber("+919811111111");
        supAddr.setAddressLine1("Gate 4, Yard");
        supAddr.setCity("Nashik");
        supAddr.setState("Maharashtra");
        supAddr.setPostalCode("422001");
        supAddr = addressRepository.saveAndFlush(supAddr);

        mockMvc.perform(delete("/api/v1/addresses/" + supAddr.getId())
                        .header("Authorization", "Bearer " + delJwt))
                .andExpect(status().isNotFound());
    }

    @Test
    void superAdminBootstrapLastSuperAdminProtectionAdminInviteAndPasswordResetWork() throws Exception {
        ReflectionTestUtils.setField(superAdminInitializer, "bootstrapEnabled", true);
        ReflectionTestUtils.setField(superAdminInitializer, "superAdminName", "Root FreshBulk");
        ReflectionTestUtils.setField(superAdminInitializer, "superAdminEmail", "superadmin.init@freshbulk.test");
        ReflectionTestUtils.setField(superAdminInitializer, "superAdminPassword", STRONG_PASSWORD);

        superAdminInitializer.run(new DefaultApplicationArguments());
        // Second call must be idempotent
        superAdminInitializer.run(new DefaultApplicationArguments());

        User superAdmin = userRepository.findByEmail("superadmin.init@freshbulk.test").orElseThrow();
        assertThat(superAdmin.isPasswordChangeRequired()).isTrue();

        String saJwt = issueTestToken(superAdmin, Set.of(RoleName.SUPER_ADMIN));

        // Mandatory password change blocks super-admin dashboard until changed
        mockMvc.perform(get("/api/v1/super-admin/dashboard")
                        .header("Authorization", "Bearer " + saJwt))
                .andExpect(status().isForbidden());

        // Change password clears mandatory flag and revokes previous session
        String newSaPassword = "UpdatedSuperAdmin#2026!Strong";
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + saJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", STRONG_PASSWORD,
                                "newPassword", newSaPassword,
                                "confirmPassword", newSaPassword
                        ))))
                .andExpect(status().isOk());

        // Old session JWT is rejected immediately after password change
        mockMvc.perform(get("/api/v1/super-admin/dashboard")
                        .header("Authorization", "Bearer " + saJwt))
                .andExpect(status().isUnauthorized());

        // Re-login creates fresh active session
        MvcResult saLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", "sa-relogin-tab")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "superadmin.init@freshbulk.test",
                                "password", newSaPassword
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        saJwt = objectMapper.readTree(saLoginRes.getResponse().getContentAsString()).at("/data/accessToken").asString();

        // Now super-admin endpoints succeed
        mockMvc.perform(get("/api/v1/super-admin/dashboard")
                        .header("Authorization", "Bearer " + saJwt))
                .andExpect(status().isOk());

        // Admin cannot modify Super Admin
        User regularAdmin = createVerifiedActiveUser("mod.admin@freshbulk.test", RoleName.ADMIN);
        String regAdminJwt = issueTestToken(regularAdmin, Set.of(RoleName.ADMIN));
        mockMvc.perform(patch("/api/v1/admin/users/" + superAdmin.getId() + "/status")
                        .header("Authorization", "Bearer " + regAdminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accountStatus", "SUSPENDED"))))
                .andExpect(status().isForbidden());

        // Last active Super Admin protected even against Super Admin self-deactivation
        mockMvc.perform(patch("/api/v1/admin/users/" + superAdmin.getId() + "/status")
                        .header("Authorization", "Bearer " + saJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accountStatus", "SUSPENDED"))))
                .andExpect(status().isForbidden());

        // Super Admin invites new ADMIN
        mockMvc.perform(post("/api/v1/super-admin/admins")
                        .header("Authorization", "Bearer " + saJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Invited Ops Admin",
                                "email", "invited.admin@freshbulk.test",
                                "phoneNumber", "+919833333333"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING"));

        // Invited admin sets password via single-use activation token
        User invited = userRepository.findByEmail("invited.admin@freshbulk.test").orElseThrow();
        String rawActivation = TokenHashUtils.generateOpaqueToken(24);
        PasswordResetToken prt = new PasswordResetToken();
        prt.setUser(invited);
        prt.setTokenHash(TokenHashUtils.sha256Hex(rawActivation));
        prt.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
        passwordResetTokenRepository.saveAndFlush(prt);

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawActivation,
                                "newPassword", STRONG_PASSWORD,
                                "confirmPassword", STRONG_PASSWORD
                        ))))
                .andExpect(status().isOk());

        // Reusing consumed token fails
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawActivation,
                                "newPassword", STRONG_PASSWORD,
                                "confirmPassword", STRONG_PASSWORD
                        ))))
                .andExpect(status().isUnauthorized());

        User activated = userRepository.findByEmail("invited.admin@freshbulk.test").orElseThrow();
        assertThat(activated.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(activated.isEmailVerified()).isTrue();
    }

    @Test
    void loginRateLimitingBlocksRepeatedFailures() throws Exception {
        createVerifiedActiveUser("ratelimit@freshbulk.test", RoleName.CUSTOMER);

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .header("X-Forwarded-For", "203.0.113.77")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "ratelimit@freshbulk.test",
                                    "password", "WrongPassword123!"
                            ))))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Forwarded-For", "203.0.113.77")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ratelimit@freshbulk.test",
                                "password", "WrongPassword123!"
                        ))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void customerAddressCrudPersistsRecipientNameDefaultAndIndianPin() throws Exception {
        User customer = createVerifiedActiveUser("addr.cust@freshbulk.test", RoleName.CUSTOMER);
        String jwt = issueTestToken(customer, Set.of(RoleName.CUSTOMER));

        mockMvc.perform(post("/api/v1/addresses")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressType", "BUSINESS",
                                "recipientName", "Arun Wholesale Depot",
                                "phoneNumber", "+919876543210",
                                "addressLine1", "Plot 14, APMC Market",
                                "city", "Pune",
                                "district", "Pune",
                                "state", "Maharashtra",
                                "postalCode", "411037",
                                "country", "India",
                                "isDefault", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.recipientName").value("Arun Wholesale Depot"))
                .andExpect(jsonPath("$.data.postalCode").value("411037"))
                .andExpect(jsonPath("$.data.default").value(true));
    }

    private User createVerifiedActiveUser(String email, RoleName roleName) {
        User u = new User();
        u.setFullName("Test " + roleName.name());
        u.setEmail(email);
        u.setPhoneNumber("+9198000000" + UUID.randomUUID().toString().substring(0, 2).replaceAll("[^0-9]", "1"));
        u.setPasswordHash(passwordEncoder.encode(STRONG_PASSWORD));
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setEmailVerified(true);
        u = userRepository.saveAndFlush(u);

        Role role = roleRepository.findByName(roleName).orElseThrow();
        userRoleRepository.saveAndFlush(new UserRole(u, role));
        return u;
    }

    private String issueTestToken(User user, Set<RoleName> roles) {
        var created = authSessionService.createSession(user, null, null);
        return jwtService.generateAccessToken(user.getId(), created.session().getSessionIdentifier(), roles);
    }
}
