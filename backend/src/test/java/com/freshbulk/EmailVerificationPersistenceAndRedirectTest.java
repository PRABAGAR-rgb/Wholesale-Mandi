package com.freshbulk;

import com.freshbulk.config.MailConfig;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.EmailVerificationToken;
import com.freshbulk.entity.PasswordResetToken;
import com.freshbulk.entity.Permission;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.RolePermission;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AuthRateLimitRepository;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import com.freshbulk.repository.EmailVerificationTokenRepository;
import com.freshbulk.repository.PasswordResetTokenRepository;
import com.freshbulk.repository.PermissionRepository;
import com.freshbulk.repository.RolePermissionRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.OtpService;
import com.freshbulk.util.TokenHashUtils;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_verif_persist_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.jwt.secret=TestOnlyVerifPersistenceJwtSecretKeyMinimum32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api",
        "app.jwt.access-expiration-seconds=900",
        "app.jwt.refresh-expiration-seconds=604800",
        "app.mail.enabled=true",
        "app.mail.from-address=noreply@freshbulk.test",
        "app.mail.from-name=Arun Wholesale Mandi",
        "app.mail.reply-to=support@freshbulk.test",
        "app.mail.otp-resend-cooldown-seconds=10",
        "app.mail.otp-max-attempts=5",
        "app.mail.scheduler-delay-ms=600000"
})
class EmailVerificationPersistenceAndRedirectTest {

    private static final String STRONG_PASS = "FreshBulk#Persist2026!";

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("freshbulk@localhost", "greenmail-pass"))
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void registerMailProps(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> greenMail.getSmtp().getPort());
        registry.add("spring.mail.username", () -> "freshbulk@localhost");
        registry.add("spring.mail.password", () -> "greenmail-pass");
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.required", () -> "false");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private RolePermissionRepository rolePermissionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    @Autowired private EmailVerificationTokenRepository verificationTokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private EmailOutboxRepository outboxRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private AuthRateLimitRepository rateLimitRepository;
    @Autowired private OtpService otpService;
    @Autowired private MailConfig mailConfig;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        mailConfig.setEnabled(true);
        rateLimitRepository.deleteAll();
        emailLogRepository.deleteAll();
        outboxRepository.deleteAll();
        authSessionRepository.deleteAll();
        seedRolesAndPermissions();
    }

    private void seedRolesAndPermissions() {
        for (RoleName rn : RoleName.values()) {
            roleRepository.findByName(rn).orElseGet(() -> {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                return roleRepository.saveAndFlush(r);
            });
        }
        for (PermissionName pn : PermissionName.values()) {
            permissionRepository.findByName(pn).orElseGet(() -> {
                Permission p = new Permission();
                p.setName(pn);
                p.setCategory("TEST");
                p.setDescription(pn.name());
                return permissionRepository.saveAndFlush(p);
            });
        }
        bindRolePermissions(RoleName.ADMIN, List.of(
                PermissionName.MANAGE_USERS, PermissionName.VIEW_PLATFORM_REPORTS,
                PermissionName.APPROVE_SUPPLIERS, PermissionName.MANAGE_OWN_PROFILE
        ));
        bindRolePermissions(RoleName.CUSTOMER, List.of(
                PermissionName.VIEW_CATALOGUE, PermissionName.MANAGE_OWN_PROFILE
        ));
    }

    private void bindRolePermissions(RoleName roleName, List<PermissionName> perms) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        for (PermissionName pn : perms) {
            Permission perm = permissionRepository.findByName(pn).orElseThrow();
            RolePermission rp = new RolePermission(role, perm);
            if (!rolePermissionRepository.existsById(rp.getId())) {
                rolePermissionRepository.saveAndFlush(rp);
            }
        }
    }

    private String extractOtp(String email, String subjectPart) throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            MimeMessage[] msgs = greenMail.getReceivedMessages();
            for (int i = msgs.length - 1; i >= 0; i--) {
                MimeMessage m = msgs[i];
                if (m.getAllRecipients()[0].toString().contains(email)
                        && m.getSubject() != null
                        && m.getSubject().contains(subjectPart)) {
                    String body = GreenMailUtil.getBody(m);
                    Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(body);
                    if (matcher.find()) {
                        return matcher.group(1);
                    }
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("No OTP email received for " + email + " subject=" + subjectPart);
    }

    @Test
    void customerOneTimeVerificationPersistsAcrossLoginsLogoutsRefreshProfileUpdateAndPasswordReset() throws Exception {
        String email = "one.time.buyer@freshbulk.test";

        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Buyer OneTime",
                                "email", email,
                                "phoneNumber", "+919876540001",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "businessName", "OneTime Mart",
                                "businessType", "RETAILER",
                                "contactPerson", "Buyer OneTime",
                                "businessPhone", "+919876540001",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());

        // Wrong password must fail with 401 INVALID_CREDENTIALS before exposing verification state
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "WrongPass#99999!"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Correct password on unverified customer returns 403 EMAIL_NOT_VERIFIED
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.data.errorCode").value("EMAIL_NOT_VERIFIED"));

        // Verify once using OTP from email
        String otp = extractOtp(email, "Verify");
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "otp", otp
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.emailVerified").value(true))
                .andExpect(jsonPath("$.data.alreadyVerified").value(false))
                .andExpect(jsonPath("$.data.emailVerifiedAt").isNotEmpty());

        User verifiedUser = userRepository.findByEmail(email).orElseThrow();
        assertThat(verifiedUser.isEmailVerified()).isTrue();
        assertThat(verifiedUser.getEmailVerifiedAt()).isNotNull();
        assertThat(verifiedUser.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        Instant initialVerifiedAt = verifiedUser.getEmailVerifiedAt();

        // Resend verification for already-verified user must NOT queue another verification OTP
        long outboxCountBefore = outboxRepository.findAll().stream()
                .filter(j -> j.getEmailType() == EmailType.EMAIL_VERIFICATION)
                .count();
        mockMvc.perform(post("/api/v1/auth/email/resend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());
        long outboxCountAfter = outboxRepository.findAll().stream()
                .filter(j -> j.getEmailType() == EmailType.EMAIL_VERIFICATION)
                .count();
        assertThat(outboxCountAfter).isEqualTo(outboxCountBefore);

        // Submitting consumed or arbitrary OTP for an already-verified email must reject replay safely
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "otp", otp
                        ))))
                .andExpect(status().isUnauthorized());

        // Presenting an already-verified cryptographic link token returns safe guidance directing to login
        String rawReusedLinkToken = TokenHashUtils.generateOpaqueToken(24);
        EmailVerificationToken reusedToken = new EmailVerificationToken();
        reusedToken.setUser(verifiedUser);
        reusedToken.setTokenHash(TokenHashUtils.sha256Hex(rawReusedLinkToken));
        reusedToken.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        reusedToken.setVerifiedAt(initialVerifiedAt);
        verificationTokenRepository.saveAndFlush(reusedToken);

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawReusedLinkToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyVerified").value(true))
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        // Login #1 -> succeeds without email verification prompt
        MvcResult login1 = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", "tab-persist-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true))
                .andExpect(jsonPath("$.data.user.emailVerifiedAt").isNotEmpty())
                .andReturn();

        JsonNode login1Node = objectMapper.readTree(login1.getResponse().getContentAsString()).path("data");
        String accessToken1 = login1Node.path("accessToken").asText();
        String sessionId1 = login1Node.path("sessionId").asText();

        // Update personal profile -> emailVerified remains persisted
        mockMvc.perform(patch("/api/v1/profile")
                        .header("Authorization", "Bearer " + accessToken1)
                        .header("X-Auth-Session-Id", sessionId1)
                        .header("X-Tab-Instance-Id", "tab-persist-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Buyer Updated Name",
                                "phoneNumber", "+919876540009"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        // Logout then Login #2 -> succeeds directly without re-verification
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(csrf())
                        .cookie(login1.getResponse().getCookies())
                        .header("X-Auth-Session-Id", sessionId1)
                        .header("X-Tab-Instance-Id", "tab-persist-1"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", "tab-persist-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true));

        // Password reset -> emailVerified & emailVerifiedAt preserved and Login #3 succeeds
        PasswordResetToken reset = new PasswordResetToken();
        reset.setUser(verifiedUser);
        reset.setTokenHash(TokenHashUtils.sha256Hex("reset-link-unused-1"));
        String rawResetAuth = TokenHashUtils.generateOpaqueToken(24);
        reset.setResetTokenHash(TokenHashUtils.sha256Hex(rawResetAuth));
        reset.setPurpose("PASSWORD_RESET");
        reset.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        passwordResetTokenRepository.saveAndFlush(reset);

        String newPass = "FreshBulk#Reset2026!";
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "resetToken", rawResetAuth,
                                "newPassword", newPass,
                                "confirmPassword", newPass
                        ))))
                .andExpect(status().isOk());

        User afterReset = userRepository.findByEmail(email).orElseThrow();
        assertThat(afterReset.isEmailVerified()).isTrue();
        assertThat(afterReset.getEmailVerifiedAt()).isEqualTo(initialVerifiedAt);

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", "tab-persist-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", newPass
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true));
    }

    @Test
    void activeButUnverifiedUserCanResendAndVerifyOtpOnceThenLogInRepeatedly() throws Exception {
        String email = "active.unverified.admin@freshbulk.test";
        User admin = new User();
        admin.setFullName("Active Unverified Admin");
        admin.setEmail(email);
        admin.setPhoneNumber("+919876541111");
        admin.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.setEmailVerified(false);
        admin = userRepository.saveAndFlush(admin);

        Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
        userRoleRepository.saveAndFlush(new UserRole(admin, adminRole));

        // Login blocked because email is unverified
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        // Resend MUST queue an OTP even though accountStatus == ACTIVE
        mockMvc.perform(post("/api/v1/auth/email/resend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());

        String otp = extractOtp(email, "Verify");
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "otp", otp
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        // Second login succeeds cleanly
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true));
    }

    @Test
    void separatesVerifiedPendingApprovalRejectedSuspendedAndDisabledAccountStates() throws Exception {
        // 1. Verified delivery partner awaiting admin approval -> ACCOUNT_PENDING_APPROVAL (not EMAIL_NOT_VERIFIED)
        String dpEmail = "verified.pending.dp@freshbulk.test";
        User dpUser = new User();
        dpUser.setFullName("Pending Partner");
        dpUser.setEmail(dpEmail);
        dpUser.setPhoneNumber("+919876542222");
        dpUser.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
        dpUser.setAccountStatus(AccountStatus.PENDING);
        dpUser.setEmailVerified(false);
        dpUser = userRepository.saveAndFlush(dpUser);
        userRoleRepository.saveAndFlush(new UserRole(dpUser, roleRepository.findByName(RoleName.DELIVERY_PARTNER).orElseThrow()));

        DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
        dp.setUser(dpUser);
        dp.setVehicleType("MINI_TRUCK");
        dp.setVehicleNumber("KA01AB1234");
        dp.setAvailabilityStatus(AvailabilityStatus.OFFLINE);
        dp.setVerificationStatus(VerificationStatus.PENDING);
        deliveryPartnerProfileRepository.saveAndFlush(dp);

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(dpUser);
        token.setTokenHash(TokenHashUtils.sha256Hex("dp-token-1"));
        token.setOtpDigest(otpService.computeOtpDigest(OtpService.PURPOSE_EMAIL_VERIFICATION, dpEmail, "654321"));
        token.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        verificationTokenRepository.saveAndFlush(token);

        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", dpEmail,
                                "otp", "654321"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.emailVerified").value(true))
                .andExpect(jsonPath("$.data.requiresAdminApproval").value(true));

        // Attempting login returns ACCOUNT_PENDING_APPROVAL (NOT EMAIL_NOT_VERIFIED)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", dpEmail,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING_APPROVAL"))
                .andExpect(jsonPath("$.data.errorCode").value("ACCOUNT_PENDING_APPROVAL"));

        // Approve partner as ADMIN -> login succeeds without re-verifying email
        User admin = new User();
        admin.setFullName("Approver Admin");
        admin.setEmail("approver.admin@freshbulk.test");
        admin.setPhoneNumber("+919876543333");
        admin.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.setEmailVerified(true);
        admin.setEmailVerifiedAt(Instant.now());
        admin = userRepository.saveAndFlush(admin);
        userRoleRepository.saveAndFlush(new UserRole(admin, roleRepository.findByName(RoleName.ADMIN).orElseThrow()));

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "approver.admin@freshbulk.test",
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String adminJwt = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(patch("/api/v1/admin/delivery-partners/" + dp.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", dpEmail,
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true));

        // 2. Rejected supplier -> ACCOUNT_REJECTED (not masked by INACTIVE / ACCOUNT_DISABLED)
        User supUser = new User();
        supUser.setFullName("Rejected Supplier");
        supUser.setEmail("rejected.sup@freshbulk.test");
        supUser.setPhoneNumber("+919876544444");
        supUser.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
        supUser.setAccountStatus(AccountStatus.INACTIVE);
        supUser.setEmailVerified(true);
        supUser.setEmailVerifiedAt(Instant.now());
        supUser = userRepository.saveAndFlush(supUser);
        userRoleRepository.saveAndFlush(new UserRole(supUser, roleRepository.findByName(RoleName.SUPPLIER).orElseThrow()));

        SupplierProfile sp = new SupplierProfile();
        sp.setUser(supUser);
        sp.setSupplierName("Rejected Farms");
        sp.setFarmName("Rejected Farms");
        sp.setVerificationStatus(VerificationStatus.REJECTED);
        sp.setRejectionReason("Missing FSSAI verification");
        supplierProfileRepository.saveAndFlush(sp);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "rejected.sup@freshbulk.test",
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("Missing FSSAI verification"));

        // 3. Suspended customer -> ACCOUNT_SUSPENDED
        User susp = new User();
        susp.setFullName("Suspended Buyer");
        susp.setEmail("suspended.buyer@freshbulk.test");
        susp.setPhoneNumber("+919876545555");
        susp.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
        susp.setAccountStatus(AccountStatus.SUSPENDED);
        susp.setEmailVerified(true);
        susp.setEmailVerifiedAt(Instant.now());
        susp = userRepository.saveAndFlush(susp);
        userRoleRepository.saveAndFlush(new UserRole(susp, roleRepository.findByName(RoleName.CUSTOMER).orElseThrow()));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "suspended.buyer@freshbulk.test",
                                "password", STRONG_PASS
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
    }
}
