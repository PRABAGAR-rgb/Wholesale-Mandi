package com.freshbulk;

import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.entity.*;
import com.freshbulk.enums.*;
import com.freshbulk.repository.*;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase9;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=true",
        "spring.mail.host=localhost",
        "spring.mail.username=central@freshbulk.test",
        "spring.mail.password=mock-secret",
        "spring.mail.properties.mail.smtp.auth=false",
        "spring.mail.properties.mail.smtp.starttls.enable=false",
        "spring.mail.properties.mail.smtp.starttls.required=false",
        "app.mail.from-address=central@freshbulk.test",
        "app.mail.from-name=Arun Wholesale Mandi",
        "app.analytics.forecast-min-history-days=7",
        "app.analytics.smart-alerts-enabled=true",
        "app.analytics.scheduled-reports-enabled=true",
        "app.jwt.secret=TestOnlyPhase9FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase9AnalyticsForecastingBiTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("central@freshbulk.test", "mock-secret"))
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void overrideMailPort(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.port", () -> greenMail.getSmtp().getPort());
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthSessionService authSessionService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository partnerProfileRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryBatchRepository batchRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private PriceHistoryRepository priceHistoryRepository;
    @Autowired private WastageRecordRepository wastageRecordRepository;
    @Autowired private DeliveryRepository deliveryRepository;
    @Autowired private ReportTemplateRepository reportTemplateRepository;
    @Autowired private SmartAlertRepository smartAlertRepository;
    @Autowired private PurchaseOrderRepository purchaseOrderRepository;
    @Autowired private BusinessSettingsRepository businessSettingsRepository;

    private User superAdmin;
    private User adminUser;
    private User customerUser;
    private User supplierUser;
    private User deliveryPartnerUser;

    private SupplierProfile supplierProfile;
    private Product tomatoProduct;
    private Product carrotLowHistoryProduct;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                roleRepository.save(r);
            }
        }

        if (businessSettingsRepository.findTopByOrderByIdAsc().isEmpty()) {
            businessSettingsRepository.save(new BusinessSettings());
        }

        superAdmin = getOrCreateUser("Super Admin", "super9@freshbulk.test", "+919900000001", RoleName.SUPER_ADMIN);
        adminUser = getOrCreateUser("Ops Admin", "admin9@freshbulk.test", "+919900000002", RoleName.ADMIN);
        customerUser = getOrCreateCustomer("Hotel Saravana", "customer9@freshbulk.test", "+919900000003", "Hotel Saravana");
        supplierUser = getOrCreateUser("Nilgiri Farms", "supplier9@freshbulk.test", "+919900000004", RoleName.SUPPLIER);
        deliveryPartnerUser = getOrCreateUser("Suresh Driver", "driver9@freshbulk.test", "+919900000005", RoleName.DELIVERY_PARTNER);

        supplierProfile = supplierProfileRepository.findByUserId(supplierUser.getId()).orElseGet(() -> {
            SupplierProfile sp = new SupplierProfile();
            sp.setUser(supplierUser);
            sp.setSupplierName("Nilgiri Farms");
            sp.setFarmName("Ooty Belt");
            sp.setVerificationStatus(VerificationStatus.APPROVED);
            return supplierProfileRepository.save(sp);
        });

        partnerProfileRepository.findByUserId(deliveryPartnerUser.getId()).orElseGet(() -> {
            DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
            dp.setUser(deliveryPartnerUser);
            dp.setVehicleType("Eicher Mini");
            dp.setVehicleNumber("TN09XY9999");
            dp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
            dp.setVerificationStatus(VerificationStatus.APPROVED);
            dp.setActive(true);
            return partnerProfileRepository.save(dp);
        });

        Category vegCat = categoryRepository.findBySlug("fresh-vegetables-p9").orElseGet(() -> {
            Category c = new Category();
            c.setName("Fresh Vegetables");
            c.setSlug("fresh-vegetables-p9");
            c.setDisplayOrder(1);
            c.setActive(true);
            return categoryRepository.save(c);
        });

        tomatoProduct = productRepository.findBySku("TOM-P9-01").orElseGet(() -> {
            Product p = new Product();
            p.setName("=DangerousFormulaName Tomato");
            p.setSku("TOM-P9-01");
            p.setSlug("tomato-p9");
            p.setCategory(vegCat);
            p.setSupplier(supplierProfile);
            p.setBaseUnit(ProductUnit.KG);
            p.setInventoryUnit(ProductUnit.KG);
            p.setUnitConversionFactor(new BigDecimal("1.000"));
            p.setBasePrice(new BigDecimal("30.00"));
            p.setMinimumOrderQuantity(new BigDecimal("10.000"));
            p.setQuantityIncrement(new BigDecimal("5.000"));
            p.setLowStockThreshold(new BigDecimal("100.000"));
            p.setQualityGrade(QualityGrade.GRADE_A);
            p.setProductStatus(ProductStatus.ACTIVE);
            return productRepository.save(p);
        });

        carrotLowHistoryProduct = productRepository.findBySku("CAR-P9-02").orElseGet(() -> {
            Product p = new Product();
            p.setName("Hill Carrot");
            p.setSku("CAR-P9-02");
            p.setSlug("carrot-p9");
            p.setCategory(vegCat);
            p.setSupplier(supplierProfile);
            p.setBaseUnit(ProductUnit.CRATE);
            p.setInventoryUnit(ProductUnit.CRATE);
            p.setUnitConversionFactor(new BigDecimal("20.000"));
            p.setBasePrice(new BigDecimal("500.00"));
            p.setMinimumOrderQuantity(new BigDecimal("1.000"));
            p.setQuantityIncrement(new BigDecimal("1.000"));
            p.setLowStockThreshold(new BigDecimal("5.000"));
            p.setQualityGrade(QualityGrade.GRADE_A);
            p.setProductStatus(ProductStatus.ACTIVE);
            return productRepository.save(p);
        });

        InventoryBatch expiringBatch = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(tomatoProduct.getId())
                .stream().findFirst().orElseGet(() -> {
                    InventoryBatch b = new InventoryBatch();
                    b.setProduct(tomatoProduct);
                    b.setSupplier(supplierProfile);
                    b.setBatchNumber("BATCH-TOM-RISK");
                    b.setReceivedQuantity(new BigDecimal("50.000"));
                    b.setAvailableQuantity(new BigDecimal("40.000"));
                    b.setReservedQuantity(BigDecimal.ZERO.setScale(3));
                    b.setPurchasePrice(new BigDecimal("20.00"));
                    b.setLandedUnitCost(new BigDecimal("22.00"));
                    b.setReceivedDate(LocalDate.now().minusDays(2));
                    b.setExpiryDate(LocalDate.now().plusDays(1));
                    b.setBatchStatus(BatchStatus.AVAILABLE);
                    return batchRepository.save(b);
                });

        // Seed 12 days of historical orders for tomatoProduct so rolling-origin backtesting runs cleanly,
        // while leaving carrotLowHistoryProduct with <7 days so INSUFFICIENT_DATA is triggered.
        if (orderRepository.findByCustomerId(customerUser.getId()).isEmpty()) {
            for (int dayOffset = 12; dayOffset >= 1; dayOffset--) {
                Order o = new Order();
                o.setOrderNumber("AWM-P9-" + dayOffset);
                o.setCustomer(customerUser);
                o.setOrderStatus(OrderStatus.DELIVERED);
                o.setPaymentStatus(PaymentStatus.PAID);
                o.setPaymentMethod(PaymentMethod.CASH_ON_DELIVERY);
                o.setDeliveryMethod(DeliveryMethod.STANDARD);
                BigDecimal qty = BigDecimal.valueOf(20 + (12 - dayOffset) * 2);
                BigDecimal lineSubtotal = qty.multiply(new BigDecimal("30.00"));
                o.setSubtotal(lineSubtotal);
                o.setTaxAmount(BigDecimal.ZERO);
                o.setTotalAmount(lineSubtotal);
                o.setCogsAmount(qty.multiply(new BigDecimal("20.00")));
                o.setTotalWeightKg(qty);
                o.setDeliveryAddressSnapshot("Chennai Market");
                o.setBillingAddressSnapshot("Chennai Market");
                o.setPlacedAt(Instant.now().minus(dayOffset, ChronoUnit.DAYS));
                o = orderRepository.save(o);

                OrderItem item = new OrderItem();
                item.setOrder(o);
                item.setProduct(tomatoProduct);
                item.setSupplier(supplierProfile);
                item.setProductNameSnapshot(tomatoProduct.getName());
                item.setSkuSnapshot(tomatoProduct.getSku());
                item.setQuantity(qty);
                item.setUnit(ProductUnit.KG);
                item.setBaseUnitPrice(new BigDecimal("30.00"));
                item.setUnitPrice(new BigDecimal("30.00"));
                item.setTotalPrice(lineSubtotal);
                orderItemRepository.save(item);
            }
        }

        if (wastageRecordRepository.count() == 0) {
            WastageRecord w = new WastageRecord();
            w.setProduct(tomatoProduct);
            w.setInventoryBatch(expiringBatch);
            w.setSupplier(supplierProfile);
            w.setWastedQuantity(new BigDecimal("10.000"));
            w.setUnit(ProductUnit.KG);
            w.setUnitCost(new BigDecimal("20.00"));
            w.setEstimatedCostImpact(new BigDecimal("200.00"));
            w.setReason(WastageReason.SPOILED);
            w.setWastageDate(LocalDate.now().minusDays(1));
            w.setApprovalStatus(WastageApprovalStatus.APPROVED);
            wastageRecordRepository.save(w);
        }

        if (reportTemplateRepository.findByReportType(ReportType.EXECUTIVE_DAILY_DIGEST).isEmpty()) {
            reportTemplateRepository.save(ReportTemplate.builder()
                    .templateCode("RPT_EXEC_DIGEST")
                    .reportType(ReportType.EXECUTIVE_DAILY_DIGEST)
                    .displayName("Executive Daily Digest")
                    .defaultFormat(ReportFormat.PDF)
                    .requiredPermission("VIEW_BUSINESS_ANALYTICS")
                    .build());
        }
    }

    @Test
    void unitNormalizationConvertsCrateTonAndGramAccurately() {
        assertThat(UnitNormalizationUtil.toKilograms(new BigDecimal("3"), ProductUnit.CRATE, carrotLowHistoryProduct))
                .isEqualByComparingTo("60.000");
        assertThat(UnitNormalizationUtil.toKilograms(new BigDecimal("2500"), ProductUnit.GRAM, tomatoProduct))
                .isEqualByComparingTo("2.500");
        assertThat(UnitNormalizationUtil.toKilograms(new BigDecimal("1.5"), ProductUnit.TONNE, tomatoProduct))
                .isEqualByComparingTo("1500.000");
    }

    @Test
    void executiveDashboardForecastsReplenishmentRiskAlertsAssistantAndRbacWorkEndToEnd() throws Exception {
        String superToken = tokenFor(superAdmin, RoleName.SUPER_ADMIN);
        String adminToken = tokenFor(adminUser, RoleName.ADMIN);
        String custToken = tokenFor(customerUser, RoleName.CUSTOMER);
        String suppToken = tokenFor(supplierUser, RoleName.SUPPLIER);
        String dpToken = tokenFor(deliveryPartnerUser, RoleName.DELIVERY_PARTNER);

        // 1. RBAC Isolation: Customer cannot access Admin BI Overview
        mockMvc.perform(get("/api/v1/admin/analytics/overview").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isForbidden());

        // 2. Super Admin reads Executive Dashboard + Financial + Delivery + Wastage analytics
        mockMvc.perform(get("/api/v1/admin/analytics/overview?period=30D")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOrders").value(12))
                .andExpect(jsonPath("$.data.expiringSoonBatches").value(1));

        mockMvc.perform(get("/api/v1/admin/analytics/financials").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gstDisclaimer").exists());

        // 3. Forecasting: 12-day Tomato produces SUFFICIENT_DATA/LOW_HISTORY forecast + evaluations,
        // while 0-day Carrot produces INSUFFICIENT_DATA with no fabricated numbers
        MvcResult dfRes = mockMvc.perform(post("/api/v1/admin/forecasts/demand/generate?horizonDays=7")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode forecastsNode = objectMapper.readTree(dfRes.getResponse().getContentAsString()).path("data").path("forecasts");
        boolean foundCarrotInsufficient = false;
        boolean foundTomatoForecast = false;
        for (JsonNode n : forecastsNode) {
            if ("CAR-P9-02".equals(n.path("sku").asText()) && "INSUFFICIENT_DATA".equals(n.path("dataQuality").asText())) {
                foundCarrotInsufficient = true;
                assertThat(n.path("statusMessage").asText()).contains("Insufficient historical data");
            }
            if ("TOM-P9-01".equals(n.path("sku").asText()) && !"INSUFFICIENT_DATA".equals(n.path("dataQuality").asText())) {
                foundTomatoForecast = true;
            }
        }
        assertThat(foundCarrotInsufficient).isTrue();
        assertThat(foundTomatoForecast).isTrue();

        // Accuracy evaluation table populated
        mockMvc.perform(get("/api/v1/admin/forecasts/accuracy").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        // Price forecast advisory does NOT alter live basePrice
        mockMvc.perform(post("/api/v1/admin/forecasts/prices/generate?horizonDays=7")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk());
        assertThat(productRepository.findById(tomatoProduct.getId()).orElseThrow().getBasePrice())
                .isEqualByComparingTo("30.00");

        // 4. Smart Replenishment: suggests reorder, requires explicit approval to create DRAFT Purchase Order
        MvcResult repGen = mockMvc.perform(post("/api/v1/admin/intelligence/replenishment/generate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andReturn();
        Long recId = objectMapper.readTree(repGen.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/intelligence/replenishment/" + recId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("createDraftPurchaseOrder", true, "reviewNotes", "Approved"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONVERTED_TO_DRAFT_PO"))
                .andExpect(jsonPath("$.data.draftPurchaseOrderId").exists());
        PurchaseOrder createdDraft = purchaseOrderRepository.findAll().get(0);
        assertThat(createdDraft.getPurchaseStatus()).isEqualTo(PurchaseStatus.DRAFT);

        // 5. Expiry Risk & Smart Alerts with Cooldown Deduplication
        mockMvc.perform(post("/api/v1/admin/intelligence/inventory-risk/scan")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].batchNumber").value("BATCH-TOM-RISK"));

        mockMvc.perform(post("/api/v1/admin/intelligence/alerts/scan")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        long countAfterFirstScan = smartAlertRepository.count();
        mockMvc.perform(post("/api/v1/admin/intelligence/alerts/scan")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        assertThat(smartAlertRepository.count()).isEqualTo(countAfterFirstScan);

        // 6. Read-Only Business Assistant + SQL Injection Block
        mockMvc.perform(post("/api/v1/admin/assistant/query")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "Which vegetables had highest wastage?"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recognizedIntent").value("WASTAGE_ANALYSIS"))
                .andExpect(jsonPath("$.data.readOnlyVerified").value(true));

        mockMvc.perform(post("/api/v1/admin/assistant/query")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "DROP TABLE orders; SELECT * FROM users"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recognizedIntent").value("BLOCKED_UNSAFE_INPUT"));

        // 7. Report Center: CSV Formula Sanitization + Excel + PDF + EXPORT_FINANCIAL_REPORTS guard
        MvcResult csvRes = mockMvc.perform(post("/api/v1/admin/reports/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reportType", "PRODUCT_PERFORMANCE_REPORT", "reportFormat", "CSV"))))
                .andExpect(status().isOk())
                .andReturn();
        String csvText = csvRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csvText).contains("'=DangerousFormulaName Tomato");

        MvcResult pdfRes = mockMvc.perform(post("/api/v1/admin/reports/generate")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reportType", "PROFIT_AND_LOSS_STATEMENT", "reportFormat", "PDF"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        // Regular Admin lacks EXPORT_FINANCIAL_REPORTS for P&L export -> 403
        mockMvc.perform(post("/api/v1/admin/reports/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reportType", "PROFIT_AND_LOSS_STATEMENT", "reportFormat", "EXCEL"))))
                .andExpect(status().isForbidden());

        // 8. Scheduled Report Email Delivery ONLY to verified active Admin/SuperAdmin
        MvcResult schRes = mockMvc.perform(post("/api/v1/admin/reports/schedules")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "scheduleName", "Daily Morning Executive",
                                "reportType", "EXECUTIVE_DAILY_DIGEST",
                                "reportFormat", "PDF",
                                "frequency", "DAILY",
                                "recipientEmails", "super9@freshbulk.test, unknown-external@attacker.com"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        Long scheduleId = objectMapper.readTree(schRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        greenMail.purgeEmailFromAllMailboxes();
        mockMvc.perform(post("/api/v1/admin/reports/schedules/" + scheduleId + "/run-now")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sentCount").value(1))
                .andExpect(jsonPath("$.data.skippedUnverifiedCount").value(1));

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getAllRecipients()[0].toString()).isEqualTo("super9@freshbulk.test");
        assertThat(received[0].getSubject()).contains("Daily Morning Executive");

        // 9. Role-Scoped Self Analytics Endpoints
        mockMvc.perform(get("/api/v1/customer/analytics/my-purchases").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOrders").value(12));
        mockMvc.perform(get("/api/v1/customer/recommendations").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
        mockMvc.perform(get("/api/v1/supplier/analytics/my-performance").header("Authorization", "Bearer " + suppToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/delivery-partner/analytics/my-performance").header("Authorization", "Bearer " + dpToken))
                .andExpect(status().isOk());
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

    private User getOrCreateCustomer(String name, String email, String phone, String bizName) {
        User u = getOrCreateUser(name, email, phone, RoleName.CUSTOMER);
        if (customerProfileRepository.findByUserId(u.getId()).isEmpty()) {
            CustomerProfile cp = new CustomerProfile();
            cp.setUser(u);
            cp.setBusinessName(bizName);
            cp.setBusinessType(BusinessType.HOTEL);
            cp.setContactPerson(name);
            cp.setBusinessPhone(phone);
            cp.setVerificationStatus(VerificationStatus.APPROVED);
            cp.setCreditLimit(new BigDecimal("100000.00"));
            customerProfileRepository.save(cp);
        }
        return u;
    }

    private String tokenFor(User user, RoleName role) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("User-Agent", "Phase9-JUnit");
        var session = authSessionService.createSession(user, "tab-p9-" + user.getId(), req);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
