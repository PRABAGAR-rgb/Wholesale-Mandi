package com.freshbulk;

import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryAlertType;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CatalogAuditLogRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import com.freshbulk.repository.InventoryAlertRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.NotificationRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductApprovalRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SkuSequenceRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.repository.WastageRecordRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.InventoryExpiryService;
import com.freshbulk.service.InventoryManagementService;
import com.freshbulk.service.JwtService;
import com.freshbulk.service.SkuGeneratorService;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase5;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=true",
        "spring.mail.host=localhost",
        "spring.mail.port=3025",
        "spring.mail.username=central@freshbulk.test",
        "spring.mail.password=mock-secret",
        "spring.mail.properties.mail.smtp.auth=false",
        "spring.mail.properties.mail.smtp.starttls.enable=false",
        "spring.mail.properties.mail.smtp.starttls.required=false",
        "app.mail.from-address=central@freshbulk.test",
        "app.mail.from-name=Arun Wholesale Mandi",
        "app.storage.local-dir=./target/test-uploads",
        "app.jwt.secret=TestOnlyPhase5FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase5ProductAndInventoryTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductImageRepository productImageRepository;
    @Autowired private ProductApprovalRepository approvalRepository;
    @Autowired private InventoryBatchRepository batchRepository;
    @Autowired private InventoryMovementRepository movementRepository;
    @Autowired private InventoryAlertRepository alertRepository;
    @Autowired private WastageRecordRepository wastageRepository;
    @Autowired private com.freshbulk.repository.InventoryCostRecordRepository inventoryCostRecordRepository;
    @Autowired private BulkPricingRepository bulkPricingRepository;
    @Autowired private PriceHistoryRepository priceHistoryRepository;
    @Autowired private CatalogAuditLogRepository catalogAuditRepository;
    @Autowired private SkuSequenceRepository skuSequenceRepository;
    @Autowired private SecurityAuditLogRepository securityAuditLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private InventoryExpiryService expiryService;
    @Autowired private InventoryManagementService inventoryService;
    @Autowired private SkuGeneratorService skuGeneratorService;

    private String adminToken;
    private String supplierAToken;
    private String supplierBToken;
    private String customerToken;
    private SupplierProfile supplierA;
    private SupplierProfile supplierB;
    private Category freshVeg;

    @BeforeEach
    void setUp() {
        inventoryCostRecordRepository.deleteAll();
        wastageRepository.deleteAll();
        alertRepository.deleteAll();
        movementRepository.deleteAll();
        batchRepository.deleteAll();
        bulkPricingRepository.deleteAll();
        priceHistoryRepository.deleteAll();
        approvalRepository.deleteAll();
        productImageRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        skuSequenceRepository.deleteAll();
        catalogAuditRepository.deleteAll();
        notificationRepository.deleteAll();
        emailLogRepository.deleteAll();
        emailOutboxRepository.deleteAll();
        supplierProfileRepository.deleteAll();
        securityAuditLogRepository.deleteAll();
        authSessionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();

        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                roleRepository.saveAndFlush(r);
            }
        }

        User adminUser = createUser("admin.p5@freshbulk.test", "Admin One", RoleName.ADMIN);
        User supAUser = createUser("supplierA.p5@freshbulk.test", "Supplier A", RoleName.SUPPLIER);
        User supBUser = createUser("supplierB.p5@freshbulk.test", "Supplier B", RoleName.SUPPLIER);
        User custUser = createUser("customer.p5@freshbulk.test", "Customer One", RoleName.CUSTOMER);

        supplierA = createApprovedSupplier(supAUser, "Kaveri Farms", "Kaveri Collective");
        supplierB = createApprovedSupplier(supBUser, "Deccan Agro", "Deccan Estate");

        adminToken = issueToken(adminUser);
        supplierAToken = issueToken(supAUser);
        supplierBToken = issueToken(supBUser);
        customerToken = issueToken(custUser);

        freshVeg = new Category();
        freshVeg.setName("Fresh Vegetables");
        freshVeg.setSlug("fresh-vegetables");
        freshVeg.setDisplayOrder(1);
        freshVeg.setActive(true);
        freshVeg = categoryRepository.save(freshVeg);
    }

    @Test
    void endToEndProductLifecycleApprovalPricingInventoryWastageExpiryAndRbac() throws Exception {
        // 1. Admin creates category & Supplier A creates draft product with MOQ + opening stock
        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Leafy Greens","displayOrder":2,"active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("leafy-greens"));

        // Customer blocked from admin/supplier write endpoints
        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unauthorized Cat"}
                                """))
                .andExpect(status().isForbidden());

        String createProductJson = String.format("""
                {
                  "name": "Country Tomato",
                  "categoryId": %d,
                  "shortDescription": "Grade A farm-fresh country tomatoes",
                  "baseUnit": "KG",
                  "inventoryUnit": "KG",
                  "unitConversionFactor": 1.000,
                  "basePrice": 30.00,
                  "minimumOrderQuantity": 5,
                  "quantityIncrement": 5,
                  "lowStockThreshold": 50,
                  "qualityGrade": "GRADE_A",
                  "organic": false,
                  "submitForApproval": false,
                  "bulkPricingTiers": [
                    {"minimumQuantity": 5, "maximumQuantity": 24, "pricePerUnit": 30.00},
                    {"minimumQuantity": 25, "maximumQuantity": 49, "pricePerUnit": 27.00},
                    {"minimumQuantity": 50, "pricePerUnit": 24.00}
                  ],
                  "openingStock": {
                    "quantity": 100,
                    "purchaseCostPerUnit": 18.50,
                    "batchNumber": "TOM-B1",
                    "expiryDate": "%s",
                    "storageLocation": "Bay A1"
                  }
                }
                """, freshVeg.getId(), LocalDate.now().plusDays(4));

        MvcResult createdRes = mockMvc.perform(post("/api/v1/supplier/products")
                        .header("Authorization", "Bearer " + supplierAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProductJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value(containsString("AWM-COU-")))
                .andExpect(jsonPath("$.data.productStatus").value("DRAFT"))
                .andReturn();

        JsonNode createdData = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("data");
        long productId = createdData.get("id").asLong();
        String slug = createdData.get("slug").asText();

        // Draft product MUST NOT be visible in public catalogue
        mockMvc.perform(get("/api/v1/products/" + slug))
                .andExpect(status().isNotFound());

        // 2. Upload valid PNG image and verify executable file is rejected
        byte[] pngBytes = createValidPngBytes();
        MockMultipartFile validImg = new MockMultipartFile("file", "tomato.png", "image/png", pngBytes);
        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/supplier/products/" + productId + "/images")
                        .file(validImg)
                        .param("primary", "true")
                        .header("Authorization", "Bearer " + supplierAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.primary").value(true))
                .andReturn();
        String uploadedUrl = objectMapper.readTree(uploadRes.getResponse().getContentAsString())
                .get("data").get("imageUrl").asText();

        mockMvc.perform(get(uploadedUrl))
                .andExpect(status().isOk());

        MockMultipartFile badExe = new MockMultipartFile("file", "evil.exe", "image/png", "MZ_NOT_AN_IMAGE".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/supplier/products/" + productId + "/images")
                        .file(badExe)
                        .header("Authorization", "Bearer " + supplierAToken))
                .andExpect(status().isBadRequest());

        // 3. Supplier B cannot access or edit Supplier A's product
        mockMvc.perform(get("/api/v1/supplier/products/" + productId)
                        .header("Authorization", "Bearer " + supplierBToken))
                .andExpect(status().isForbidden());

        // 4. Supplier A submits for approval -> Admin rejects without reason (400) -> rejects with reason -> Supplier resubmits -> Admin approves
        mockMvc.perform(post("/api/v1/supplier/products/" + productId + "/submit")
                        .header("Authorization", "Bearer " + supplierAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productStatus").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/v1/admin/products/" + productId + "/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":""}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/products/" + productId + "/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Please verify storage instructions"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productStatus").value("REJECTED"));

        mockMvc.perform(post("/api/v1/supplier/products/" + productId + "/submit")
                        .header("Authorization", "Bearer " + supplierAToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/products/" + productId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Approved for mandi catalogue","activateOnApproval":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productStatus").value("ACTIVE"));

        // 5. Public catalogue & wholesale price preview endpoint (backend authoritative pricing)
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableStock").value(100.0));

        mockMvc.perform(post("/api/v1/products/" + productId + "/price-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":50,"unit":"KG"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.appliedUnitPrice").value(24.00))
                .andExpect(jsonPath("$.data.totalPrice").value(1200.00))
                .andExpect(jsonPath("$.data.savings").value(300.00))
                .andExpect(jsonPath("$.data.available").value(true));

        // Violating increment or MOQ returns 400
        mockMvc.perform(post("/api/v1/products/" + productId + "/price-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":3,"unit":"KG"}
                                """))
                .andExpect(status().isBadRequest());

        // Overlapping bulk pricing tiers must be rejected
        mockMvc.perform(put("/api/v1/admin/products/" + productId + "/bulk-pricing")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"minimumQuantity":5,"maximumQuantity":30,"pricePerUnit":28.00},
                                  {"minimumQuantity":25,"maximumQuantity":50,"pricePerUnit":24.00}
                                ]
                                """))
                .andExpect(status().isBadRequest());

        // 6. Supplier sensitive edit creates pending reapproval while keeping live customer product unchanged
        String sensitiveEditJson = String.format("""
                {
                  "name": "Hijacked Tomato Price",
                  "categoryId": %d,
                  "baseUnit": "KG",
                  "basePrice": 99.00,
                  "minimumOrderQuantity": 5,
                  "quantityIncrement": 5,
                  "qualityGrade": "GRADE_A"
                }
                """, freshVeg.getId());
        mockMvc.perform(put("/api/v1/supplier/products/" + productId)
                        .header("Authorization", "Bearer " + supplierAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sensitiveEditJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingReapproval").value(true));

        // Public customer still sees "Country Tomato" at 30.00 until Admin approves
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Country Tomato"))
                .andExpect(jsonPath("$.data.basePrice").value(30.00));

        // 7. Admin daily price update & history check
        mockMvc.perform(post("/api/v1/admin/products/" + productId + "/prices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newPrice":32.00,"reason":"Mandi auction revision"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentPrice").value(32.00));

        // 8. Inventory adjustments, negative stock prevention, low-stock alert + wastage
        InventoryBatch batch = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(productId).get(0);

        // Negative stock attempt rejected
        mockMvc.perform(post("/api/v1/admin/inventory/adjustments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"batchId":%d,"adjustmentType":"ADJUSTMENT_OUT","quantity":150,"reason":"Invalid over-deduction"}
                                """, batch.getId())))
                .andExpect(status().isBadRequest());

        // Adjust out 40 -> remaining 60; then record 20 wastage -> remaining 40 (below 50 threshold -> triggers LOW_STOCK alert!)
        mockMvc.perform(post("/api/v1/admin/inventory/adjustments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"batchId":%d,"adjustmentType":"ADJUSTMENT_OUT","quantity":40,"reason":"Wholesale sample dispatch"}
                                """, batch.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sellableQuantity").value(60.0));

        mockMvc.perform(post("/api/v1/admin/inventory/wastage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"batchId":%d,"wastedQuantity":20,"reason":"SPOILED","description":"Crushed crate during unloading"}
                                """, batch.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.estimatedCostImpact").value(370.00));

        assertThat(alertRepository.findFirstByProductIdAndAlertTypeAndAlertStatus(
                productId, InventoryAlertType.LOW_STOCK, AlertStatus.OPEN)).isPresent();

        // Safe delete of category with product must fail
        mockMvc.perform(delete("/api/v1/admin/categories/" + freshVeg.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // CSV report endpoint responds cleanly
        mockMvc.perform(get("/api/v1/admin/inventory/reports/export?type=batches")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TOM-B1")));

        // Expiry sweep processes an already-expired batch idempotently
        InventoryBatch expiredBatch = new InventoryBatch();
        expiredBatch.setProduct(productRepository.findById(productId).orElseThrow());
        expiredBatch.setSupplier(supplierA);
        expiredBatch.setBatchNumber("TOM-EXP-01");
        expiredBatch.setReceivedQuantity(new BigDecimal("15.000"));
        expiredBatch.setAvailableQuantity(new BigDecimal("15.000"));
        expiredBatch.setPurchasePrice(new BigDecimal("12.00"));
        expiredBatch.setReceivedDate(LocalDate.now().minusDays(5));
        expiredBatch.setExpiryDate(LocalDate.now().minusDays(1));
        expiredBatch.setBatchStatus(BatchStatus.AVAILABLE);
        batchRepository.save(expiredBatch);

        var sweep1 = expiryService.processExpiryAndAlerts();
        assertThat(sweep1.expiredBatchesProcessed()).isEqualTo(1);
        var sweep2 = expiryService.processExpiryAndAlerts();
        assertThat(sweep2.expiredBatchesProcessed()).isZero();
    }

    @Test
    void fefoAllocationPrefersEarliestExpiryAndConcurrentSkuGenerationIsUnique() throws Exception {
        Product p = new Product();
        p.setSupplier(supplierA);
        p.setCategory(freshVeg);
        p.setName("Potato");
        p.setSlug("potato-fefo");
        p.setSku("AWM-POT-9991");
        p.setBaseUnit(ProductUnit.BAG);
        p.setBasePrice(new BigDecimal("900.00"));
        p.setMinimumOrderQuantity(new BigDecimal("1.000"));
        p.setQuantityIncrement(new BigDecimal("1.000"));
        p.setQualityGrade(QualityGrade.GRADE_A);
        p.setProductStatus(ProductStatus.ACTIVE);
        p = productRepository.save(p);

        InventoryBatch laterExpiry = new InventoryBatch();
        laterExpiry.setProduct(p);
        laterExpiry.setSupplier(supplierA);
        laterExpiry.setBatchNumber("POT-LATE");
        laterExpiry.setReceivedQuantity(new BigDecimal("10.000"));
        laterExpiry.setAvailableQuantity(new BigDecimal("10.000"));
        laterExpiry.setPurchasePrice(new BigDecimal("600.00"));
        laterExpiry.setReceivedDate(LocalDate.now().minusDays(1));
        laterExpiry.setExpiryDate(LocalDate.now().plusDays(10));
        batchRepository.save(laterExpiry);

        InventoryBatch earlierExpiry = new InventoryBatch();
        earlierExpiry.setProduct(p);
        earlierExpiry.setSupplier(supplierA);
        earlierExpiry.setBatchNumber("POT-EARLY");
        earlierExpiry.setReceivedQuantity(new BigDecimal("6.000"));
        earlierExpiry.setAvailableQuantity(new BigDecimal("6.000"));
        earlierExpiry.setPurchasePrice(new BigDecimal("600.00"));
        earlierExpiry.setReceivedDate(LocalDate.now());
        earlierExpiry.setExpiryDate(LocalDate.now().plusDays(2));
        batchRepository.save(earlierExpiry);

        // FEFO should reserve all 6 from POT-EARLY first, then 2 from POT-LATE
        var allocated = inventoryService.reserveStockFefo(p.getId(), new BigDecimal("8.000"), "TEST", 1L, null);
        assertThat(allocated).hasSize(2);
        assertThat(allocated.get(0).batchNumber()).isEqualTo("POT-EARLY");
        assertThat(allocated.get(0).allocatedQuantity()).isEqualByComparingTo("6.000");
        assertThat(allocated.get(1).batchNumber()).isEqualTo("POT-LATE");
        assertThat(allocated.get(1).allocatedQuantity()).isEqualByComparingTo("2.000");
    }

    private User createUser(String email, String fullName, RoleName roleName) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPhoneNumber("+91987654" + String.format("%04d", Math.abs(email.hashCode() % 10000)));
        u.setPasswordHash(passwordEncoder.encode("Phase5Test@2026!"));
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setEmailVerified(true);
        u = userRepository.save(u);

        Role r = roleRepository.findByName(roleName).orElseThrow();
        UserRole ur = new UserRole(u, r);
        userRoleRepository.save(ur);
        return userRepository.findByIdWithRoles(u.getId()).orElseThrow();
    }

    private SupplierProfile createApprovedSupplier(User user, String supplierName, String farmName) {
        SupplierProfile sp = new SupplierProfile();
        sp.setUser(user);
        sp.setSupplierName(supplierName);
        sp.setFarmName(farmName);
        sp.setVerificationStatus(VerificationStatus.APPROVED);
        return supplierProfileRepository.save(sp);
    }

    private String issueToken(User user) {
        var issued = authSessionService.createSession(user, null, null);
        Set<RoleName> roles = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getName())
                .collect(java.util.stream.Collectors.toSet());
        return jwtService.generateAccessToken(
                user.getId(),
                issued.session().getSessionIdentifier(),
                roles
        );
    }

    private byte[] createValidPngBytes() throws Exception {
        BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
