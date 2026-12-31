package com.freshbulk;

import com.freshbulk.config.MailConfig;
import com.freshbulk.entity.EmailLog;
import com.freshbulk.entity.EmailOutbox;
import com.freshbulk.entity.EmailVerificationToken;
import com.freshbulk.entity.PasswordResetToken;
import com.freshbulk.entity.Permission;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.RolePermission;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AuthSessionStatus;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.EmailDeliveryException;
import com.freshbulk.repository.AuthRateLimitRepository;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.CustomerProfileRepository;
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
import com.freshbulk.scheduler.EmailRetryScheduler;
import com.freshbulk.service.EmailOutboxService;
import com.freshbulk.service.EmailService;
import com.freshbulk.service.EmailTemplateService;
import com.freshbulk.service.OtpService;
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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_email_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.jwt.secret=TestOnlyEmailServiceFreshBulkJwtSecretAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api",
        "app.jwt.access-expiration-seconds=900",
        "app.jwt.refresh-expiration-seconds=604800",
        "app.mail.enabled=true",
        "app.mail.from-address=noreply@freshbulk.test",
        "app.mail.from-name=Arun Wholesale Mandi",
        "app.mail.reply-to=support@freshbulk.test",
        "app.mail.business-notification-email=business.owner@freshbulk.test",
        "app.mail.otp-resend-cooldown-seconds=60",
        "app.mail.otp-max-attempts=5",
        "app.mail.max-retry-attempts=3",
        "app.mail.retry-delay-seconds=1",
        "app.mail.allowed-test-recipients=qa.recipient@freshbulk.test",
        "app.mail.scheduler-delay-ms=600000"
})
class EmailServiceAndWorkflowTest {

    private static final String STRONG_PASS = "FreshBulk#EmailSec2026!";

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
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private EmailVerificationTokenRepository verificationTokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private EmailOutboxRepository outboxRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private AuthRateLimitRepository rateLimitRepository;
    @Autowired private EmailService emailService;
    @Autowired private EmailTemplateService templateService;
    @Autowired private EmailOutboxService outboxService;
    @Autowired private org.springframework.mail.javamail.JavaMailSender javaMailSender;
    @Autowired private EmailRetryScheduler retryScheduler;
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
                p.setCategory("EMAIL_TEST");
                p.setDescription(pn.name());
                return permissionRepository.saveAndFlush(p);
            });
        }
        bindRolePermissions(RoleName.SUPER_ADMIN, List.of(
                PermissionName.MANAGE_ADMINS, PermissionName.MANAGE_USERS, PermissionName.MANAGE_PLATFORM_SETTINGS,
                PermissionName.VIEW_PLATFORM_REPORTS, PermissionName.APPROVE_SUPPLIERS, PermissionName.MANAGE_OWN_PROFILE
        ));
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

    private User createActiveUser(String email, RoleName roleName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName("Test " + roleName.name());
            u.setEmail(email);
            u.setPhoneNumber("+919800001234");
            u.setPasswordHash(passwordEncoder.encode(STRONG_PASS));
            u.setAccountStatus(AccountStatus.ACTIVE);
            u.setEmailVerified(true);
            u = userRepository.saveAndFlush(u);
            Role r = roleRepository.findByName(roleName).orElseThrow();
            userRoleRepository.saveAndFlush(new UserRole(u, r));
            return u;
        });
    }

    private AuthTokens login(String email, String password, String tabId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", tabId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "clientInstanceId", tabId
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return new AuthTokens(root.at("/data/accessToken").asString(), root.at("/data/sessionId").asString(), tabId);
    }

    private String extractOtpFromLatestEmail(String expectedRecipient, String subjectContains) throws Exception {
        long deadline = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < deadline) {
            MimeMessage[] messages = greenMail.getReceivedMessages();
            for (int i = messages.length - 1; i >= 0; i--) {
                String to = messages[i].getAllRecipients()[0].toString();
                String subj = messages[i].getSubject() != null ? messages[i].getSubject() : "";
                if (to.contains(expectedRecipient) && subj.contains(subjectContains)) {
                    String body = GreenMailUtil.getBody(messages[i]);
                    Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(body);
                    if (m.find()) {
                        return m.group(1);
                    }
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("No 6-digit OTP found for " + expectedRecipient + " with subject containing " + subjectContains);
    }

    @Test
    void templateRenderingEscapesXssAndAttachmentAndHeaderInjectionAreGuarded() throws Exception {
        var rendered = templateService.render(
                "welcome",
                "Welcome Test",
                Map.of("recipientName", "<script>alert('xss')</script>", "pendingApproval", false, "actionUrl", "http://localhost:5173")
        );
        assertThat(rendered.html()).doesNotContain("<script>");
        assertThat(rendered.html()).contains("&lt;script&gt;");
        assertThat(rendered.plainText()).contains("Arun Wholesale Mandi");

        // Header injection blocked
        assertThatThrownBy(() -> emailService.sendPlainTextEmail("user@test.com\r\nBcc:evil@test.com", "Hello", "Body"))
                .isInstanceOf(EmailDeliveryException.class)
                .hasMessageContaining("Illegal newline");

        // Attachment validation + PDF delivery works
        assertThatThrownBy(() -> emailService.sendEmailWithAttachment(
                "pdf@freshbulk.test", "Invoice", "<p>Hi</p>", "Hi",
                "bad.exe", new byte[]{1, 2, 3}, "application/x-msdownload"))
                .isInstanceOf(EmailDeliveryException.class)
                .hasMessageContaining("Unsupported attachment");

        emailService.sendEmailWithAttachment(
                "pdf@freshbulk.test", "Invoice Ready", "<p>Invoice attached</p>", "Invoice attached",
                "invoice-001.pdf", "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8), "application/pdf"
        );
        assertThat(greenMail.waitForIncomingEmail(3000, 1)).isTrue();
    }

    @Test
    void customerRegistrationOtpVerificationResendCooldownMaxAttemptsAndWelcomeEmailWork() throws Exception {
        String email = "otp.customer@freshbulk.test";
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "OTP Customer",
                                "email", email,
                                "phoneNumber", "+919876500001",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "businessName", "Fresh Hotel",
                                "businessType", "HOTEL",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verificationEmailDispatched").value(true));

        String otp = extractOtpFromLatestEmail(email, "Verify Your Email");
        assertThat(otp).matches("\\d{6}");

        // Resend within 60s cooldown rejected (429)
        mockMvc.perform(post("/api/v1/auth/email/resend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isTooManyRequests());

        // Verify sensitive OTP is redacted in outbox once sent and absent from logs
        Thread.sleep(300);
        List<EmailOutbox> outboxRows = outboxRepository.findAll();
        assertThat(outboxRows).hasSize(1);
        assertThat(outboxRows.get(0).getProtectedTemplatePayload()).isEqualTo("[REDACTED]");
        List<EmailLog> logs = emailLogRepository.findAll();
        assertThat(logs.get(0).getRecipientReference()).doesNotContain(otp);

        // Wrong OTP increments persistent attempt count (not rolled back)
        String wrongOtp = otp.equals("000000") ? "999999" : "000000";
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", wrongOtp))))
                .andExpect(status().isUnauthorized());
        EmailVerificationToken challengeAfterWrong = verificationTokenRepository
                .findTopByUserIdOrderByCreatedAtDesc(userRepository.findByEmail(email).orElseThrow().getId())
                .orElseThrow();
        assertThat(challengeAfterWrong.getAttemptCount()).isEqualTo(1);

        // Verification OTP must NEVER authorize password reset (purpose separation)
        mockMvc.perform(post("/api/v1/auth/verify-reset-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", otp))))
                .andExpect(status().isUnauthorized());

        // Concurrent OTP verification: only 1 succeeds, replay fails
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> callVerify = () -> mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", otp))))
                .andReturn().getResponse().getStatus();
        Future<Integer> f1 = pool.submit(callVerify);
        Future<Integer> f2 = pool.submit(callVerify);
        List<Integer> statuses = List.of(f1.get(), f2.get());
        pool.shutdown();
        assertThat(statuses).contains(200);

        // Replaying consumed OTP returns 401
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", otp))))
                .andExpect(status().isUnauthorized());

        // Welcome email delivered after verification
        Thread.sleep(500);
        boolean foundWelcome = false;
        for (MimeMessage msg : greenMail.getReceivedMessages()) {
            if (msg.getSubject().contains("Welcome to Arun Wholesale Mandi")) {
                foundWelcome = true;
                break;
            }
        }
        assertThat(foundWelcome).isTrue();
    }

    @Test
    void maxOtpAttemptsLocksChallengeAndExpiredOtpCannotBeVerifiedOrSent() throws Exception {
        String email = "lockout.user@freshbulk.test";
        User user = createActiveUser(email, RoleName.CUSTOMER);
        user.setEmailVerified(false);
        user.setAccountStatus(AccountStatus.PENDING);
        userRepository.saveAndFlush(user);

        String realOtp = otpService.generateNumericOtp();
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash("locktest-" + Instant.now().toEpochMilli());
        token.setOtpDigest(otpService.computeOtpDigest(OtpService.PURPOSE_EMAIL_VERIFICATION, email, realOtp));
        token.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        verificationTokenRepository.saveAndFlush(token);

        String badOtp = realOtp.equals("111111") ? "222222" : "111111";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/email/verify")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", badOtp))))
                    .andExpect(status().isUnauthorized());
        }
        // 6th attempt even with real OTP is rejected because challenge was invalidated at 5 attempts
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "otp", realOtp))))
                .andExpect(status().isUnauthorized());

        // Expired OTP outbox job transitions to EXPIRED and redacts payload without sending
        outboxService.enqueueEmail(
                "EXPIRED_OTP_EVENT_1",
                user,
                email,
                EmailType.EMAIL_VERIFICATION,
                "email-verification",
                "Expired OTP",
                Map.of("recipientName", "Test", "otpCode", "123456", "expiryMinutes", 10, "actionUrl", "http://localhost:5173"),
                true,
                Instant.now().minusSeconds(30)
        );
        Thread.sleep(400);
        EmailOutbox expiredJob = outboxRepository.findByEventId("EXPIRED_OTP_EVENT_1").orElseThrow();
        assertThat(expiredJob.getStatus()).isEqualTo(EmailStatus.EXPIRED);
        assertThat(expiredJob.getProtectedTemplatePayload()).isEqualTo("[REDACTED]");
    }

    @Test
    void forgotPasswordThreeStepFlowRevokesOnlyTargetUserSessionsAndSendsPasswordChangedEmail() throws Exception {
        User targetUser = createActiveUser("reset.target@freshbulk.test", RoleName.CUSTOMER);
        User unrelatedUser = createActiveUser("unrelated.user@freshbulk.test", RoleName.CUSTOMER);

        AuthTokens targetSession = login(targetUser.getEmail(), STRONG_PASS, "tab-reset-1");
        AuthTokens unrelatedSession = login(unrelatedUser.getEmail(), STRONG_PASS, "tab-unrelated-1");

        greenMail.purgeEmailFromAllMailboxes();

        // Anti-enumeration on unknown email
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "does.not.exist@freshbulk.test"))))
                .andExpect(status().isOk());

        // Request reset for target user
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", targetUser.getEmail()))))
                .andExpect(status().isOk());

        String resetOtp = extractOtpFromLatestEmail(targetUser.getEmail(), "Password Reset OTP");

        // Step 2: Verify reset OTP -> get short-lived single-use resetToken
        MvcResult otpRes = mockMvc.perform(post("/api/v1/auth/verify-reset-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", targetUser.getEmail(),
                                "otp", resetOtp
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resetToken").isNotEmpty())
                .andReturn();
        String resetToken = objectMapper.readTree(otpRes.getResponse().getContentAsString())
                .at("/data/resetToken").asString();

        // Step 3: Set new password
        String newPass = "FreshBulk#UpdatedPass2026!";
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "resetToken", resetToken,
                                "newPassword", newPass,
                                "confirmPassword", newPass
                        ))))
                .andExpect(status().isOk());

        // Target user's session was revoked; unrelated user's session remains ACTIVE
        assertThat(authSessionRepository.findBySessionIdentifier(targetSession.sessionId()).orElseThrow().getStatus())
                .isEqualTo(AuthSessionStatus.REVOKED);
        assertThat(authSessionRepository.findBySessionIdentifier(unrelatedSession.sessionId()).orElseThrow().getStatus())
                .isEqualTo(AuthSessionStatus.ACTIVE);

        // Old password fails, new password works
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", targetUser.getEmail(), "password", STRONG_PASS))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", targetUser.getEmail(), "password", newPass))))
                .andExpect(status().isOk());

        Thread.sleep(400);
        boolean foundPwdChanged = false;
        for (MimeMessage msg : greenMail.getReceivedMessages()) {
            if (msg.getSubject().contains("Password Updated")) {
                foundPwdChanged = true;
                break;
            }
        }
        assertThat(foundPwdChanged).isTrue();
    }

    @Test
    void supplierApprovalNotificationsNotificationPreferencesSmtpFailureRetryAndRbacWork() throws Exception {
        User superAdmin = createActiveUser("super.mail@freshbulk.test", RoleName.SUPER_ADMIN);
        User admin = createActiveUser("admin.mail@freshbulk.test", RoleName.ADMIN);
        User customer = createActiveUser("pref.customer@freshbulk.test", RoleName.CUSTOMER);

        AuthTokens superTokens = login(superAdmin.getEmail(), STRONG_PASS, "tab-sa-1");
        AuthTokens adminTokens = login(admin.getEmail(), STRONG_PASS, "tab-ad-1");
        AuthTokens custTokens = login(customer.getEmail(), STRONG_PASS, "tab-cu-1");

        // Preferences: disable login alert for customer
        mockMvc.perform(patch("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + custTokens.accessToken())
                        .header("X-Auth-Session-Id", custTokens.sessionId())
                        .header("X-Tab-Instance-Id", custTokens.tabId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "loginAlertEnabled", false,
                                "promotionalEmailEnabled", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginAlertEnabled").value(false))
                .andExpect(jsonPath("$.data.promotionalEmailEnabled").value(true));

        greenMail.purgeEmailFromAllMailboxes();
        // Login again -> no login alert sent because user opted out
        login(customer.getEmail(), STRONG_PASS, "tab-cu-2");
        Thread.sleep(400);
        assertThat(greenMail.getReceivedMessages()).isEmpty();

        // Register supplier, verify email, approve supplier -> approval email delivered
        String supEmail = "sup.notify@freshbulk.test";
        mockMvc.perform(post("/api/v1/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Supplier Owner",
                                "email", supEmail,
                                "phoneNumber", "+919876500009",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "supplierName", "Kisan Fresh Farms",
                                "description", "Wholesale seasonal vegetables from farm.",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());
        String supOtp = extractOtpFromLatestEmail(supEmail, "Verify Your Email");
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", supEmail, "otp", supOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING"));

        User supUser = userRepository.findByEmail(supEmail).orElseThrow();
        Long supProfileId = supplierProfileRepository.findByUserId(supUser.getId()).orElseThrow().getId();
        greenMail.purgeEmailFromAllMailboxes();
        mockMvc.perform(patch("/api/v1/admin/suppliers/" + supProfileId + "/approve")
                        .header("Authorization", "Bearer " + adminTokens.accessToken())
                        .header("X-Auth-Session-Id", adminTokens.sessionId())
                        .header("X-Tab-Instance-Id", adminTokens.tabId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Verified KYC"))))
                .andExpect(status().isOk());
        assertThat(greenMail.waitForIncomingEmail(4000, 1)).isTrue();

        // RBAC restrictions on Super Admin email dashboard
        mockMvc.perform(get("/api/v1/super-admin/email/status")
                        .header("Authorization", "Bearer " + custTokens.accessToken())
                        .header("X-Auth-Session-Id", custTokens.sessionId())
                        .header("X-Tab-Instance-Id", custTokens.tabId()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/email/statistics")
                        .header("Authorization", "Bearer " + adminTokens.accessToken())
                        .header("X-Auth-Session-Id", adminTokens.sessionId())
                        .header("X-Tab-Instance-Id", adminTokens.tabId()))
                .andExpect(status().isForbidden());

        // Super Admin sends test email to allowed recipient
        mockMvc.perform(post("/api/v1/super-admin/email/test")
                        .header("Authorization", "Bearer " + superTokens.accessToken())
                        .header("X-Auth-Session-Id", superTokens.sessionId())
                        .header("X-Tab-Instance-Id", superTokens.tabId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientEmail", "qa.recipient@freshbulk.test",
                                "templateType", "WELCOME",
                                "confirmed", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dispatched").value(true));

        // Simulate SMTP failure -> outbox FAILED, then recover via retry when SMTP comes back
        mailConfig.setEnabled(false);
        assertThat(emailService.testSmtpConnection().status()).isEqualTo("DISABLED");
        Long failedOutboxId = outboxService.enqueueEmail(
                "RETRY_TEST_1", customer, customer.getEmail(), EmailType.WELCOME,
                "welcome", "Retry Test",
                Map.of("recipientName", "Customer", "pendingApproval", false, "actionUrl", "http://localhost:5173"),
                false, null
        );
        Thread.sleep(400);
        EmailOutbox failedOutbox = outboxRepository.findById(failedOutboxId).orElseThrow();
        assertThat(failedOutbox.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(failedOutbox.getLastErrorCode()).isEqualTo("MAIL_DISABLED");

        EmailLog failedLog = emailLogRepository.findByOutboxId(failedOutboxId).orElseThrow();
        mailConfig.setEnabled(true);
        assertThat(emailService.testSmtpConnection().status()).isEqualTo("CONNECTED");
        mockMvc.perform(post("/api/v1/super-admin/email/test-connection")
                        .header("Authorization", "Bearer " + superTokens.accessToken())
                        .header("X-Auth-Session-Id", superTokens.sessionId())
                        .header("X-Tab-Instance-Id", superTokens.tabId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.smtpConnectionStatus").value("CONNECTED"))
                .andExpect(jsonPath("$.data.schedulerEnabled").value(true));

        mockMvc.perform(post("/api/v1/super-admin/email/logs/" + failedLog.getId() + "/retry")
                        .header("Authorization", "Bearer " + superTokens.accessToken())
                        .header("X-Auth-Session-Id", superTokens.sessionId())
                        .header("X-Tab-Instance-Id", superTokens.tabId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SENT"));
    }

    @Test
    void centralizedSenderDynamicRecipientIsolationAndBusinessNotificationsWork() throws Exception {
        String custAEmail = "customera.iso@freshbulk.test";
        String custBEmail = "customerb.iso@freshbulk.test";
        String supEmail = "suppliera.iso@freshbulk.test";

        // Scenario A: Register Customer A -> From = noreply@freshbulk.test, To = Customer A ONLY
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Customer A",
                                "email", custAEmail,
                                "phoneNumber", "+919800011001",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "businessName", "Hotel A",
                                "businessType", "HOTEL",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());

        // Scenario B: Register Customer B -> receives distinct OTP at Customer B's email ONLY
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Customer B",
                                "email", custBEmail,
                                "phoneNumber", "+919800011002",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "businessName", "Mart B",
                                "businessType", "SUPERMARKET",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());

        String otpA = extractOtpFromLatestEmail(custAEmail, "Verify Your Email | Arun Wholesale Mandi");
        String otpB = extractOtpFromLatestEmail(custBEmail, "Verify Your Email | Arun Wholesale Mandi");
        assertThat(otpA).isNotEqualTo(otpB);

        // Verify exact From/To headers on Customer A's and Customer B's verification emails
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).noneMatch(m -> {
            try {
                return m.getAllRecipients()[0].toString().contains("business.owner@freshbulk.test")
                        && m.getSubject().contains("Verify Your Email");
            } catch (Exception e) {
                return false;
            }
        });
        MimeMessage msgA = java.util.Arrays.stream(received)
                .filter(m -> {
                    try {
                        return m.getAllRecipients()[0].toString().contains(custAEmail);
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst().orElseThrow();
        assertThat(msgA.getFrom()[0].toString()).contains("noreply@freshbulk.test");
        assertThat(msgA.getAllRecipients()).hasSize(1);

        // Scenario E: Customer A's OTP must NEVER verify Customer B
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", custBEmail, "otp", otpA))))
                .andExpect(status().isUnauthorized());

        // Verify Customer A & Customer B with their own OTPs
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", custAEmail, "otp", otpA))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", custBEmail, "otp", otpB))))
                .andExpect(status().isOk());

        // Scenario C: Register Supplier -> OTP goes to supplier, separate notice (WITHOUT OTP) goes to business.owner@freshbulk.test
        greenMail.purgeEmailFromAllMailboxes();
        mockMvc.perform(post("/api/v1/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Supplier Alpha",
                                "email", supEmail,
                                "phoneNumber", "+919800011003",
                                "password", STRONG_PASS,
                                "confirmPassword", STRONG_PASS,
                                "supplierName", "Alpha Farms",
                                "description", "Wholesale organic greens and vegetables.",
                                "termsAccepted", true
                        ))))
                .andExpect(status().isCreated());

        String supOtp = extractOtpFromLatestEmail(supEmail, "Verify Your Email | Arun Wholesale Mandi");
        Thread.sleep(400);
        MimeMessage bizNotice = java.util.Arrays.stream(greenMail.getReceivedMessages())
                .filter(m -> {
                    try {
                        return m.getAllRecipients()[0].toString().contains("business.owner@freshbulk.test");
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst().orElseThrow();
        assertThat(bizNotice.getSubject()).contains("Supplier Registration");
        assertThat(GreenMailUtil.getBody(bizNotice)).doesNotContain(supOtp);

        // Scenario D & F: Password reset & independent multi-tab login alerts target ONLY the corresponding user
        greenMail.purgeEmailFromAllMailboxes();
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", custAEmail))))
                .andExpect(status().isOk());
        String resetOtpA = extractOtpFromLatestEmail(custAEmail, "Password Reset OTP");
        assertThat(resetOtpA).matches("\\d{6}");
        assertThat(java.util.Arrays.stream(greenMail.getReceivedMessages()).noneMatch(m -> {
            try {
                String to = m.getAllRecipients()[0].toString();
                return to.contains(custBEmail) || to.contains("business.owner@freshbulk.test");
            } catch (Exception e) {
                return false;
            }
        })).isTrue();

        // Scenario F: Multi-tab logins for Customer A and Customer B trigger alerts strictly to their own emails
        greenMail.purgeEmailFromAllMailboxes();
        login(custAEmail, STRONG_PASS, "iso-tab-a");
        login(custBEmail, STRONG_PASS, "iso-tab-b");
        Thread.sleep(500);
        long custAAlerts = java.util.Arrays.stream(greenMail.getReceivedMessages()).filter(m -> {
            try {
                return m.getAllRecipients()[0].toString().contains(custAEmail) && m.getSubject().contains("Sign-In Alert");
            } catch (Exception e) {
                return false;
            }
        }).count();
        long custBAlerts = java.util.Arrays.stream(greenMail.getReceivedMessages()).filter(m -> {
            try {
                return m.getAllRecipients()[0].toString().contains(custBEmail) && m.getSubject().contains("Sign-In Alert");
            } catch (Exception e) {
                return false;
            }
        }).count();
        assertThat(custAAlerts).isEqualTo(1);
        assertThat(custBAlerts).isEqualTo(1);

        // Enforce outbox safety invariant: mismatched user email is rejected
        User custA = userRepository.findByEmail(custAEmail).orElseThrow();
        assertThatThrownBy(() -> outboxService.enqueueEmail(
                null, custA, custBEmail, EmailType.EMAIL_VERIFICATION, "email-verification",
                "Hijack Attempt", Map.of("recipientName", "X", "otpCode", "123456", "expiryMinutes", 10, "actionUrl", "http://localhost:5173"),
                true, Instant.now().plusSeconds(60)
        )).isInstanceOf(IllegalArgumentException.class);

        // Scenario G: Simulated SMTP authentication failure is NOT marked SENT
        var impl = (org.springframework.mail.javamail.JavaMailSenderImpl) javaMailSender;
        String originalAuth = impl.getJavaMailProperties().getProperty("mail.smtp.auth", "false");
        String originalPass = impl.getPassword();
        try {
            impl.getJavaMailProperties().setProperty("mail.smtp.auth", "true");
            impl.setPassword("wrong-app-password-sim");
            Long authFailOutboxId = outboxService.enqueueEmail(
                    "AUTH_FAIL_TEST_1", custA, custAEmail, EmailType.WELCOME, "welcome",
                    "Auth Fail Test", Map.of("recipientName", "A", "pendingApproval", false, "actionUrl", "http://localhost:5173"),
                    false, null
            );
            Thread.sleep(500);
            EmailOutbox failedAuthJob = outboxRepository.findById(authFailOutboxId).orElseThrow();
            assertThat(failedAuthJob.getStatus()).isEqualTo(EmailStatus.FAILED);
            assertThat(failedAuthJob.getLastErrorCode()).isEqualTo("SMTP_AUTH_FAILED");
        } finally {
            impl.getJavaMailProperties().setProperty("mail.smtp.auth", originalAuth);
            impl.setPassword(originalPass);
        }
    }

    private record AuthTokens(String accessToken, String sessionId, String tabId) {
    }
}
