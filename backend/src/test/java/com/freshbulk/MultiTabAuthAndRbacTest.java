package com.freshbulk;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.freshbulk.entity.AuthSession;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AuthSessionStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_multitab_rbac;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.jwt.secret=TestOnlyMultiTabRbacSecretKeyAtLeast32BytesLong!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api",
        "app.jwt.access-expiration-seconds=900",
        "app.jwt.refresh-expiration-seconds=604800"
})
class MultiTabAuthAndRbacTest {

    private static final String PASS = "FreshBulk#MultiTab2026!";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private SecurityAuditLogRepository auditLogRepository;

    private record TabLogin(String tabId, String sessionId, String accessToken, Cookie cookie) {}

    @BeforeEach
    void setupRoles() {
        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                roleRepository.saveAndFlush(r);
            }
        }
    }

    @Test
    void simultaneousFiveRoleTabsOperateIndependentlyResistSubstitutionAndIsolateLogout() throws Exception {
        User superAdmin = createActiveUser("sa.mt@freshbulk.test", RoleName.SUPER_ADMIN);
        User admin = createActiveUser("admin.mt@freshbulk.test", RoleName.ADMIN);
        User customer = createActiveUser("cust.mt@freshbulk.test", RoleName.CUSTOMER);
        User supplier = createActiveUser("sup.mt@freshbulk.test", RoleName.SUPPLIER);
        SupplierProfile sp = new SupplierProfile();
        sp.setUser(supplier);
        sp.setSupplierName("MultiTab Agro");
        sp.setVerificationStatus(VerificationStatus.APPROVED);
        supplierProfileRepository.saveAndFlush(sp);
        User delivery = createActiveUser("del.mt@freshbulk.test", RoleName.DELIVERY_PARTNER);
        DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
        dp.setUser(delivery);
        dp.setVehicleType("TRUCK");
        dp.setVehicleNumber("MH14XY9999");
        dp.setVerificationStatus(VerificationStatus.APPROVED);
        deliveryPartnerProfileRepository.saveAndFlush(dp);

        // Log in all 5 distinct tabs within the same browser cookie jar
        TabLogin tab1 = loginTab(superAdmin.getEmail(), "tab-1-sa");
        TabLogin tab2 = loginTab(admin.getEmail(), "tab-2-admin");
        TabLogin tab3 = loginTab(customer.getEmail(), "tab-3-cust");
        TabLogin tab4 = loginTab(supplier.getEmail(), "tab-4-sup");
        TabLogin tab5 = loginTab(delivery.getEmail(), "tab-5-del");

        // All 5 cookies have distinct names and coexist in a shared jar
        Cookie[] sharedJar = new Cookie[]{tab1.cookie(), tab2.cookie(), tab3.cookie(), tab4.cookie(), tab5.cookie()};

        // Verify /auth/me & /auth/sessions return isolated identities & granular permissions
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tab1.accessToken())
                        .header("X-Auth-Session-Id", tab1.sessionId())
                        .header("X-Tab-Instance-Id", tab1.tabId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(superAdmin.getEmail()))
                .andExpect(jsonPath("$.data.user.permissions", hasItem("MANAGE_ADMINS")));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tab3.accessToken())
                        .header("X-Auth-Session-Id", tab3.sessionId())
                        .header("X-Tab-Instance-Id", tab3.tabId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(customer.getEmail()))
                .andExpect(jsonPath("$.data.user.permissions", hasItem("MANAGE_OWN_WISHLIST")));

        // Admin cannot access Super Admin endpoints (RBAC + audit log recorded)
        mockMvc.perform(get("/api/v1/super-admin/admins")
                        .header("Authorization", "Bearer " + tab2.accessToken())
                        .header("X-Auth-Session-Id", tab2.sessionId())
                        .header("X-Tab-Instance-Id", tab2.tabId()))
                .andExpect(status().isForbidden());
        assertThat(auditLogRepository.findAll())
                .anyMatch(l -> l.getEventType() == SecurityEventType.UNAUTHORIZED_ACCESS_ATTEMPT);

        // Session substitution attack: Customer sends Customer JWT with Super Admin sessionId header -> rejected
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tab3.accessToken())
                        .header("X-Auth-Session-Id", tab1.sessionId())
                        .header("X-Tab-Instance-Id", tab3.tabId()))
                .andExpect(status().isUnauthorized());

        // Refresh substitution attack: Customer tries refreshing Super Admin's sessionId -> rejected, SA cookie NOT destroyed
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        String csrf = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).at("/data/token").asString();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");

        Cookie[] jarWithCsrf = new Cookie[]{tab1.cookie(), tab2.cookie(), tab3.cookie(), tab4.cookie(), tab5.cookie(), xsrfCookie};
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(jarWithCsrf)
                        .header("X-XSRF-TOKEN", csrf)
                        .header("X-Auth-Session-Id", tab1.sessionId())
                        .header("X-Tab-Instance-Id", tab3.tabId()))
                .andExpect(status().isUnauthorized());

        // Super Admin can STILL legitimately refresh tab1 despite Customer's substitution attempt
        MvcResult saRefresh = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(jarWithCsrf)
                        .header("X-XSRF-TOKEN", csrf)
                        .header("X-Auth-Session-Id", tab1.sessionId())
                        .header("X-Tab-Instance-Id", tab1.tabId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(superAdmin.getEmail()))
                .andReturn();
        Cookie saRotated = saRefresh.getResponse().getCookie("fb_rt_" + tab1.sessionId());
        assertThat(saRotated).isNotNull();

        // Independent logout on Tab 3 (Customer) leaves Tab 1, Tab 2, Tab 4, Tab 5 intact
        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(sharedJar[2], xsrfCookie)
                        .header("X-XSRF-TOKEN", csrf)
                        .header("X-Auth-Session-Id", tab3.sessionId())
                        .header("X-Tab-Instance-Id", tab3.tabId()))
                .andExpect(status().isOk());

        // Tab 3's old JWT is now rejected immediately because AuthSession is REVOKED
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tab3.accessToken())
                        .header("X-Auth-Session-Id", tab3.sessionId())
                        .header("X-Tab-Instance-Id", tab3.tabId()))
                .andExpect(status().isUnauthorized());

        // Tab 4 (Supplier) and Tab 5 (Delivery) still operate uninterrupted
        mockMvc.perform(get("/api/v1/supplier/dashboard")
                        .header("Authorization", "Bearer " + tab4.accessToken())
                        .header("X-Auth-Session-Id", tab4.sessionId())
                        .header("X-Tab-Instance-Id", tab4.tabId()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/delivery/dashboard")
                        .header("Authorization", "Bearer " + tab5.accessToken())
                        .header("X-Auth-Session-Id", tab5.sessionId())
                        .header("X-Tab-Instance-Id", tab5.tabId()))
                .andExpect(status().isOk());

        // Scenario K: Two tabs logged into same customer account -> logout-all revokes both, preserves SA
        TabLogin custA = loginTab(customer.getEmail(), "tab-cust-a");
        TabLogin custB = loginTab(customer.getEmail(), "tab-cust-b");

        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", csrf)
                        .header("Authorization", "Bearer " + custA.accessToken())
                        .header("X-Auth-Session-Id", custA.sessionId())
                        .header("X-Tab-Instance-Id", custA.tabId()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + custB.accessToken())
                        .header("X-Auth-Session-Id", custB.sessionId())
                        .header("X-Tab-Instance-Id", custB.tabId()))
                .andExpect(status().isUnauthorized());

        // Expired session rejected promptly
        AuthSession expired = authSessionRepository.findBySessionIdentifier(tab4.sessionId()).orElseThrow();
        expired.setExpiresAt(Instant.now().minusSeconds(60));
        authSessionRepository.saveAndFlush(expired);
        mockMvc.perform(get("/api/v1/supplier/dashboard")
                        .header("Authorization", "Bearer " + tab4.accessToken()))
                .andExpect(status().isUnauthorized());

        // Super Admin can administratively revoke Tab 5's session
        String freshSaToken = objectMapper.readTree(saRefresh.getResponse().getContentAsString()).at("/data/accessToken").asString();
        mockMvc.perform(delete("/api/v1/super-admin/sessions/" + tab5.sessionId())
                        .header("Authorization", "Bearer " + freshSaToken)
                        .header("X-Auth-Session-Id", tab1.sessionId())
                        .header("X-Tab-Instance-Id", tab1.tabId()))
                .andExpect(status().isOk());
        AuthSession revokedTab5 = authSessionRepository.findBySessionIdentifier(tab5.sessionId()).orElseThrow();
        assertThat(revokedTab5.getStatus()).isEqualTo(AuthSessionStatus.REVOKED);
    }

    private TabLogin loginTab(String email, String tabId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tab-Instance-Id", tabId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASS))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        String sid = root.at("/data/sessionId").asString();
        String jwt = root.at("/data/accessToken").asString();
        Cookie cookie = res.getResponse().getCookie("fb_rt_" + sid);
        assertThat(cookie).isNotNull();
        return new TabLogin(tabId, sid, jwt, cookie);
    }

    private User createActiveUser(String email, RoleName roleName) {
        User u = new User();
        u.setFullName("MultiTab " + roleName.name());
        u.setEmail(email);
        u.setPhoneNumber("+91980000" + UUID.randomUUID().toString().replaceAll("[^0-9]", "1").substring(0, 4));
        u.setPasswordHash(passwordEncoder.encode(PASS));
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setEmailVerified(true);
        u = userRepository.saveAndFlush(u);
        Role r = roleRepository.findByName(roleName).orElseThrow();
        userRoleRepository.saveAndFlush(new UserRole(u, r));
        return u;
    }
}
