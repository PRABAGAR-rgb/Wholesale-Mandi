package com.freshbulk;

import com.freshbulk.entity.Category;
import com.freshbulk.entity.CodCollection;
import com.freshbulk.entity.CodSettlement;
import com.freshbulk.entity.CodSettlementAllocation;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.CodCollectionRepository;
import com.freshbulk.repository.CodSettlementAllocationRepository;
import com.freshbulk.repository.CodSettlementRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.ErpAuditLogRepository;
import com.freshbulk.repository.ErpNumberSequenceRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_del_report;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.jwt.secret=TestOnlyDeliveryReportFreshBulkJwtSecretKeyAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class DeliveryPartnerReportTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository partnerProfileRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private DeliveryRepository deliveryRepository;
    @Autowired private CodCollectionRepository codCollectionRepository;
    @Autowired private CodSettlementRepository codSettlementRepository;
    @Autowired private CodSettlementAllocationRepository allocationRepository;
    @Autowired private ErpAuditLogRepository erpAuditLogRepository;
    @Autowired private ErpNumberSequenceRepository sequenceRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private JwtService jwtService;

    private User adminUser;
    private User superAdminUser;
    private User customerUser;
    private DeliveryPartnerProfile partnerA;
    private DeliveryPartnerProfile partnerB;

    private String adminToken;
    private String superAdminToken;
    private String customerToken;
    private String partnerAToken;
    private String partnerBToken;

    @BeforeEach
    void setUp() {
        erpAuditLogRepository.deleteAll();
        allocationRepository.deleteAll();
        codSettlementRepository.deleteAll();
        codCollectionRepository.deleteAll();
        deliveryRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        partnerProfileRepository.deleteAll();
        supplierProfileRepository.deleteAll();
        customerProfileRepository.deleteAll();
        sequenceRepository.deleteAll();

        adminUser = ensureUser("Report Admin", "rpt-admin@freshbulk.test", "+919811100001", RoleName.ADMIN);
        superAdminUser = ensureUser("Report Super", "rpt-super@freshbulk.test", "+919811100002", RoleName.SUPER_ADMIN);
        customerUser = ensureCustomer("Hotel Spice Palace", "rpt-cust@freshbulk.test", "+919811100003");
        User supplierUser = ensureUser("Green Farm Supplier", "rpt-sup@freshbulk.test", "+919811100004", RoleName.SUPPLIER);
        SupplierProfile supplierProfile = supplierProfileRepository.findByUserId(supplierUser.getId()).orElseGet(() -> {
            SupplierProfile sp = new SupplierProfile();
            sp.setUser(supplierUser);
            sp.setSupplierName("Green Farm Co");
            sp.setVerificationStatus(VerificationStatus.APPROVED);
            return supplierProfileRepository.save(sp);
        });

        partnerA = ensurePartner("Ramesh Kumar", "rpt-partner-a@freshbulk.test", "+919811100005", "TN09AB1234", VerificationStatus.APPROVED);
        partnerB = ensurePartner("Suresh Babu", "rpt-partner-b@freshbulk.test", "+919811100006", "TN09CD5678", VerificationStatus.APPROVED);

        Category cat = new Category();
        cat.setName("Fresh Veg");
        cat.setSlug("fresh-veg-rpt");
        cat.setActive(true);
        cat = categoryRepository.save(cat);

        Product tomato = createProduct("Country Tomato", "TOM-RPT-1", new BigDecimal("40.00"), cat, supplierProfile);
        Product onion = createProduct("Bellary Onion", "ONI-RPT-1", new BigDecimal("50.00"), cat, supplierProfile);

        Instant now = Instant.now();
        Instant yesterday = now.minus(1, ChronoUnit.DAYS);

        // Order 1: COD Delivered & Settled (1200.00)
        Order o1 = createOrder("AWM-ORD-RPT-001", new BigDecimal("1200.00"), PaymentMethod.CASH_ON_DELIVERY, PaymentStatus.PAID, OrderStatus.DELIVERED, yesterday);
        addOrderItem(o1, tomato, supplierProfile, new BigDecimal("30.000"), new BigDecimal("40.00"));
        Delivery d1 = createDelivery(o1, partnerA, "AWM-TRK-RPT-001", DeliveryStatus.DELIVERED, yesterday, new BigDecimal("1200.00"), new BigDecimal("1200.00"));
        CodCollection c1 = recordCodCollection(d1, o1, partnerA, new BigDecimal("1200.00"), yesterday, "SETTLED");
        recordSettlement(partnerA, "AWM-CODS-20261230-000001", LocalDate.now(ZoneId.of("Asia/Kolkata")).minusDays(1), c1, new BigDecimal("1200.00"), CodSettlementStatus.SETTLED);

        // Order 2: COD Delivered & Unsettled (850.00 -> Pending Settlement)
        Order o2 = createOrder("AWM-ORD-RPT-002", new BigDecimal("850.00"), PaymentMethod.CASH_ON_DELIVERY, PaymentStatus.PAID, OrderStatus.DELIVERED, now);
        addOrderItem(o2, onion, supplierProfile, new BigDecimal("17.000"), new BigDecimal("50.00"));
        Delivery d2 = createDelivery(o2, partnerA, "AWM-TRK-RPT-002", DeliveryStatus.DELIVERED, now, new BigDecimal("850.00"), new BigDecimal("850.00"));
        recordCodCollection(d2, o2, partnerA, new BigDecimal("850.00"), now, "COLLECTED");

        // Order 3: Online Paid Delivered (2500.00 -> Must NOT count in COD cash!)
        Order o3 = createOrder("AWM-ORD-RPT-003", new BigDecimal("2500.00"), PaymentMethod.RAZORPAY_ONLINE, PaymentStatus.PAID, OrderStatus.DELIVERED, now);
        addOrderItem(o3, onion, supplierProfile, new BigDecimal("50.000"), new BigDecimal("50.00"));
        createDelivery(o3, partnerA, "AWM-TRK-RPT-003", DeliveryStatus.DELIVERED, now, BigDecimal.ZERO, BigDecimal.ZERO);

        // Order 4: COD Cancelled (400.00 -> 0 collected)
        Order o4 = createOrder("AWM-ORD-RPT-004", new BigDecimal("400.00"), PaymentMethod.CASH_ON_DELIVERY, PaymentStatus.CANCELLED, OrderStatus.CANCELLED, now);
        addOrderItem(o4, tomato, supplierProfile, new BigDecimal("10.000"), new BigDecimal("40.00"));
        createDelivery(o4, partnerA, "AWM-TRK-RPT-004", DeliveryStatus.CANCELLED, null, new BigDecimal("400.00"), BigDecimal.ZERO);

        // Order 5: Partner B COD Delivered (999.00) — must stay strictly isolated from Partner A!
        Order o5 = createOrder("AWM-ORD-RPT-005", new BigDecimal("999.00"), PaymentMethod.CASH_ON_DELIVERY, PaymentStatus.PAID, OrderStatus.DELIVERED, now);
        addOrderItem(o5, tomato, supplierProfile, new BigDecimal("20.000"), new BigDecimal("49.95"));
        Delivery d5 = createDelivery(o5, partnerB, "AWM-TRK-RPT-005", DeliveryStatus.DELIVERED, now, new BigDecimal("999.00"), new BigDecimal("999.00"));
        recordCodCollection(d5, o5, partnerB, new BigDecimal("999.00"), now, "COLLECTED");

        adminToken = issueToken(adminUser, RoleName.ADMIN);
        superAdminToken = issueToken(superAdminUser, RoleName.SUPER_ADMIN);
        customerToken = issueToken(customerUser, RoleName.CUSTOMER);
        partnerAToken = issueToken(partnerA.getUser(), RoleName.DELIVERY_PARTNER);
        partnerBToken = issueToken(partnerB.getUser(), RoleName.DELIVERY_PARTNER);
    }

    @Test
    void partnerSeesOnlyOwnOrdersAndAccurateBigDecimalTotalsWithOnlineSeparatedFromCod() throws Exception {
        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.businessName").value("Arun Wholesale Mandi"))
                .andExpect(jsonPath("$.data.deliveryPartnerName").value("Ramesh Kumar"))
                .andExpect(jsonPath("$.data.summary.totalOrders").value(4))
                .andExpect(jsonPath("$.data.summary.deliveredOrders").value(3))
                .andExpect(jsonPath("$.data.summary.cancelledOrders").value(1))
                .andExpect(jsonPath("$.data.summary.totalOrderValue").value(4950.00))
                .andExpect(jsonPath("$.data.summary.onlinePaidOrderCount").value(1))
                .andExpect(jsonPath("$.data.summary.onlinePaidOrderValue").value(2500.00))
                .andExpect(jsonPath("$.data.summary.totalCodCollected").value(2050.00))
                .andExpect(jsonPath("$.data.summary.totalSettledAmount").value(1200.00))
                .andExpect(jsonPath("$.data.summary.pendingSettlementAmount").value(850.00))
                .andExpect(jsonPath("$.data.settlements[0].settlementReference").value("AWM-CODS-20261230-000001"));

        // Partner B sees only Order 5 (not any of Partner A's 4 orders)
        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.totalOrders").value(1))
                .andExpect(jsonPath("$.data.summary.totalCodCollected").value(999.00))
                .andExpect(jsonPath("$.data.orders[0].orderNumber").value("AWM-ORD-RPT-005"));
    }

    @Test
    void supportsFiltersAcrossDatePresetsPaymentMethodStatusAndSettlementStatus() throws Exception {
        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .param("datePreset", "ALL_TIME")
                        .param("paymentMethod", "RAZORPAY_ONLINE")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.totalOrders").value(1))
                .andExpect(jsonPath("$.data.summary.onlinePaidOrderValue").value(2500.00))
                .andExpect(jsonPath("$.data.summary.totalCodCollected").value(0.00));

        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .param("datePreset", "ALL_TIME")
                        .param("codSettlementStatus", "PENDING_SETTLEMENT")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.totalOrders").value(1))
                .andExpect(jsonPath("$.data.orders[0].orderNumber").value("AWM-ORD-RPT-002"))
                .andExpect(jsonPath("$.data.summary.pendingSettlementAmount").value(850.00));

        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .param("datePreset", "YESTERDAY")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.totalOrders").value(1))
                .andExpect(jsonPath("$.data.orders[0].orderNumber").value("AWM-ORD-RPT-001"));
    }

    @Test
    void exportsValidPdfExcelAndCsvWithLogoAuditLogsAndNoSensitivePii() throws Exception {
        // 1. PDF Export
        MvcResult pdfRes = mockMvc.perform(get("/api/v1/delivery-partner/reports/export")
                        .param("format", "PDF")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("Arun Wholesale Mandi");
            assertThat(text).contains("Ramesh Kumar");
            assertThat(text).contains("AWM-ORD-RPT-001");
            assertThat(text).contains("Financial Summary");
            assertThat(text).contains("AWM-CODS-20261230-000001");
            assertThat(text).doesNotContain("rpt-cust@freshbulk.test");
            assertThat(text).doesNotContain("+919811100003");
        }

        // 2. Excel Export (.xlsx)
        MvcResult xlsxRes = mockMvc.perform(get("/api/v1/delivery-partner/reports/export")
                        .param("format", "EXCEL")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] xlsxBytes = xlsxRes.getResponse().getContentAsByteArray();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            assertThat(wb.getAllPictures()).isNotEmpty(); // embedded logo PNG
            assertThat(wb.getSheetAt(0).getSheetName()).isEqualTo("Delivery Orders Report");
            assertThat(wb.getSheetAt(1).getSheetName()).isEqualTo("COD Settlement History");
        }

        // 3. CSV Export
        MvcResult csvRes = mockMvc.perform(get("/api/v1/delivery-partner/reports/export")
                        .param("format", "CSV")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andReturn();
        String csvText = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csvText).contains("Arun Wholesale Mandi");
        assertThat(csvText).contains("AWM-ORD-RPT-002");
        assertThat(csvText).contains("FINANCIAL SUMMARY");
        assertThat(csvText).doesNotContain("rpt-cust@freshbulk.test");

        // 4. Print Audit endpoint
        mockMvc.perform(post("/api/v1/delivery-partner/reports/print-audit")
                        .param("datePreset", "ALL_TIME")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk());

        // 5. Verify Audit Logs stored and viewable by Admin & Super Admin
        mockMvc.perform(get("/api/v1/admin/delivery-reports/audit-logs")
                        .param("partnerProfileId", String.valueOf(partnerA.getId()))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(4));
    }

    @Test
    void enforcesRbacAllowingAdminAndSuperAdminWhileBlockingCustomer() throws Exception {
        mockMvc.perform(get("/api/v1/delivery-partner/reports")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/delivery-reports/partner/" + partnerA.getId())
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/delivery-reports/partner/" + partnerA.getId())
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/delivery-reports/partner/" + partnerA.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryPartnerName").value("Ramesh Kumar"));

        mockMvc.perform(get("/api/v1/admin/delivery-reports/partner/" + partnerA.getId() + "/export")
                        .param("format", "PDF")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));
    }

    private User ensureUser(String name, String email, String phone, RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseGet(() -> {
            Role r = new Role();
            r.setName(roleName);
            r.setDescription(roleName.name());
            return roleRepository.save(r);
        });
        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPhoneNumber(phone);
            u.setPasswordHash(passwordEncoder.encode("StrongPass#2026"));
            u.setAccountStatus(AccountStatus.ACTIVE);
            u.setEmailVerified(true);
            u.setEmailVerifiedAt(Instant.now());
            return userRepository.save(u);
        });
        if (!userRoleRepository.existsByUserIdAndRoleName(user.getId(), roleName)) {
            userRoleRepository.save(new UserRole(user, role));
        }
        return user;
    }

    private User ensureCustomer(String name, String email, String phone) {
        User u = ensureUser(name, email, phone, RoleName.CUSTOMER);
        if (customerProfileRepository.findByUserId(u.getId()).isEmpty()) {
            CustomerProfile cp = new CustomerProfile();
            cp.setUser(u);
            cp.setBusinessName(name);
            cp.setBusinessType(BusinessType.HOTEL);
            cp.setContactPerson(name);
            cp.setBusinessPhone(phone);
            cp.setVerificationStatus(VerificationStatus.APPROVED);
            customerProfileRepository.save(cp);
        }
        return u;
    }

    private DeliveryPartnerProfile ensurePartner(String name, String email, String phone, String vehicle, VerificationStatus status) {
        User u = ensureUser(name, email, phone, RoleName.DELIVERY_PARTNER);
        DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
        dp.setUser(u);
        dp.setVehicleType("Mini Tempo");
        dp.setVehicleNumber(vehicle);
        dp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        dp.setVerificationStatus(status);
        dp.setMaxCapacityKg(new BigDecimal("1000.000"));
        dp.setActive(true);
        return partnerProfileRepository.save(dp);
    }

    private Product createProduct(String name, String sku, BigDecimal price, Category cat, SupplierProfile supplier) {
        Product p = new Product();
        p.setName(name);
        p.setSku(sku);
        p.setSlug(sku.toLowerCase());
        p.setCategory(cat);
        p.setSupplier(supplier);
        p.setBaseUnit(ProductUnit.KG);
        p.setInventoryUnit(ProductUnit.KG);
        p.setUnitConversionFactor(new BigDecimal("1.000"));
        p.setBasePrice(price);
        p.setMinimumOrderQuantity(new BigDecimal("1.000"));
        p.setQuantityIncrement(new BigDecimal("1.000"));
        p.setLowStockThreshold(new BigDecimal("5.000"));
        p.setQualityGrade(QualityGrade.GRADE_A);
        p.setProductStatus(ProductStatus.ACTIVE);
        return productRepository.save(p);
    }

    private Order createOrder(String orderNum, BigDecimal total, PaymentMethod pm, PaymentStatus ps, OrderStatus os, Instant placedAt) {
        Order o = new Order();
        o.setOrderNumber(orderNum);
        o.setCustomer(customerUser);
        o.setPaymentMethod(pm);
        o.setPaymentStatus(ps);
        o.setOrderStatus(os);
        o.setDeliveryMethod(DeliveryMethod.STANDARD);
        o.setSubtotal(total);
        o.setTotalAmount(total);
        o.setDeliveryAddressSnapshot("Koyambedu Market, Chennai");
        o.setBillingAddressSnapshot("Koyambedu Market, Chennai");
        o.setPlacedAt(placedAt);
        o.setDeliveredAt(os == OrderStatus.DELIVERED ? placedAt.plus(2, ChronoUnit.HOURS) : null);
        return orderRepository.save(o);
    }

    private void addOrderItem(Order o, Product p, SupplierProfile sp, BigDecimal qty, BigDecimal unitPrice) {
        OrderItem item = new OrderItem();
        item.setOrder(o);
        item.setProduct(p);
        item.setSupplier(sp);
        item.setProductNameSnapshot(p.getName());
        item.setSkuSnapshot(p.getSku());
        item.setQuantity(qty);
        item.setUnit(ProductUnit.KG);
        item.setBaseUnitPrice(unitPrice);
        item.setUnitPrice(unitPrice);
        item.setTotalPrice(qty.multiply(unitPrice));
        orderItemRepository.save(item);
    }

    private Delivery createDelivery(Order o, DeliveryPartnerProfile partner, String trk, DeliveryStatus status, Instant deliveredAt, BigDecimal codExp, BigDecimal codCol) {
        Delivery d = new Delivery();
        d.setOrder(o);
        d.setDeliveryPartner(partner);
        d.setTrackingNumber(trk);
        d.setDeliveryStatus(status);
        d.setDeliveredAt(deliveredAt != null ? deliveredAt.plus(2, ChronoUnit.HOURS) : null);
        d.setCodExpectedAmount(codExp);
        d.setCodCollectedAmount(codCol);
        d.setTotalPackageWeightKg(new BigDecimal("25.000"));
        return deliveryRepository.save(d);
    }

    private CodCollection recordCodCollection(Delivery d, Order o, DeliveryPartnerProfile partner, BigDecimal amt, Instant at, String status) {
        CodCollection c = new CodCollection();
        c.setDelivery(d);
        c.setOrder(o);
        c.setDeliveryPartner(partner);
        c.setExpectedAmount(amt);
        c.setCollectedAmount(amt);
        c.setCollectionMethod("CASH");
        c.setCollectedAt(at);
        c.setVerificationStatus(status);
        return codCollectionRepository.save(c);
    }

    private void recordSettlement(DeliveryPartnerProfile partner, String ref, LocalDate date, CodCollection c, BigDecimal amt, CodSettlementStatus status) {
        CodSettlement s = new CodSettlement();
        s.setSettlementReference(ref);
        s.setDeliveryPartner(partner);
        s.setTotalCollectedAmount(amt);
        s.setSettledAmount(amt);
        s.setSettlementMethod("CASH");
        s.setSettlementDate(date);
        s.setStatus(status);
        s.setVerifiedBy(adminUser);
        s.setVerifiedAt(Instant.now());
        s = codSettlementRepository.save(s);

        CodSettlementAllocation alloc = new CodSettlementAllocation();
        alloc.setSettlement(s);
        alloc.setCodCollection(c);
        alloc.setAllocatedAmount(amt);
        allocationRepository.save(alloc);
    }

    private String issueToken(User user, RoleName role) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("User-Agent", "DeliveryReport-Test");
        var session = authSessionService.createSession(user, "tab-rpt-" + user.getId(), req);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
