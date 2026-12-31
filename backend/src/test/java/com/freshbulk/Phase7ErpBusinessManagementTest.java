package com.freshbulk;

import com.freshbulk.entity.Address;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.entity.ExpenseCategory;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AddressType;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.enums.WastageReason;
import com.freshbulk.repository.*;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase7;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "app.jwt.secret=TestOnlyPhase7FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase7ErpBusinessManagementTest {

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
    @Autowired private AddressRepository addressRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private BulkPricingRepository bulkPricingRepository;
    @Autowired private InventoryBatchRepository batchRepository;
    @Autowired private InventoryMovementRepository movementRepository;
    @Autowired private WastageRecordRepository wastageRecordRepository;
    @Autowired private DeliveryZoneRepository zoneRepository;
    @Autowired private DeliverySlotRepository slotRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private CheckoutQuoteRepository quoteRepository;
    @Autowired private OrderIdempotencyKeyRepository idempotencyKeyRepository;
    @Autowired private InventoryReservationItemRepository reservationItemRepository;
    @Autowired private InventoryReservationRepository reservationRepository;
    @Autowired private OrderStatusHistoryRepository statusHistoryRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private OrderFulfillmentRepository fulfillmentRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderNumberSequenceRepository sequenceRepository;

    // Phase 7 repositories
    @Autowired private PaymentDueReminderRepository paymentDueReminderRepository;
    @Autowired private PurchaseReturnItemRepository purchaseReturnItemRepository;
    @Autowired private PurchaseReturnRepository purchaseReturnRepository;
    @Autowired private CustomerReturnItemRepository customerReturnItemRepository;
    @Autowired private CustomerReturnRepository customerReturnRepository;
    @Autowired private InventoryCostRecordRepository inventoryCostRecordRepository;
    @Autowired private BusinessExpenseRepository businessExpenseRepository;
    @Autowired private ExpenseCategoryRepository expenseCategoryRepository;
    @Autowired private CustomerLedgerEntryRepository customerLedgerEntryRepository;
    @Autowired private SupplierLedgerEntryRepository supplierLedgerEntryRepository;
    @Autowired private PaymentAllocationRepository paymentAllocationRepository;
    @Autowired private BusinessPaymentRepository businessPaymentRepository;
    @Autowired private CustomerCreditCommitmentRepository creditCommitmentRepository;
    @Autowired private CustomerCreditAccountRepository creditAccountRepository;
    @Autowired private QuotationVersionRepository quotationVersionRepository;
    @Autowired private QuotationItemRepository quotationItemRepository;
    @Autowired private QuotationRequestRepository quotationRequestRepository;
    @Autowired private GoodsReceiptItemRepository goodsReceiptItemRepository;
    @Autowired private GoodsReceiptRepository goodsReceiptRepository;
    @Autowired private PurchaseOrderHistoryRepository purchaseOrderHistoryRepository;
    @Autowired private PurchaseOrderItemRepository purchaseOrderItemRepository;
    @Autowired private PurchaseOrderRepository purchaseOrderRepository;
    @Autowired private ErpAuditLogRepository erpAuditLogRepository;
    @Autowired private CatalogAuditLogRepository catalogAuditLogRepository;
    @Autowired private BusinessSettingsRepository businessSettingsRepository;
    @Autowired private ErpNumberSequenceRepository erpNumberSequenceRepository;

    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SecurityAuditLogRepository securityAuditLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;

    private User superAdminUser;
    private User adminUser;
    private User customerUser;
    private User secondCustomerUser;
    private User supplierUserA;
    private User supplierUserB;
    private SupplierProfile supplierA;
    private SupplierProfile supplierB;
    private Product tomatoProduct;
    private Address customerChennaiAddress;
    private ExpenseCategory transportExpenseCat;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        paymentDueReminderRepository.deleteAll();
        purchaseReturnItemRepository.deleteAll();
        purchaseReturnRepository.deleteAll();
        customerReturnItemRepository.deleteAll();
        customerReturnRepository.deleteAll();
        inventoryCostRecordRepository.deleteAll();
        customerLedgerEntryRepository.deleteAll();
        supplierLedgerEntryRepository.deleteAll();
        paymentAllocationRepository.deleteAll();
        businessPaymentRepository.deleteAll();
        businessExpenseRepository.deleteAll();
        expenseCategoryRepository.deleteAll();
        creditCommitmentRepository.deleteAll();
        creditAccountRepository.deleteAll();
        quotationVersionRepository.deleteAll();
        quotationItemRepository.deleteAll();
        quotationRequestRepository.deleteAll();
        goodsReceiptItemRepository.deleteAll();
        goodsReceiptRepository.deleteAll();
        purchaseOrderHistoryRepository.deleteAll();
        purchaseOrderItemRepository.deleteAll();
        purchaseOrderRepository.deleteAll();
        erpAuditLogRepository.deleteAll();
        catalogAuditLogRepository.deleteAll();
        businessSettingsRepository.deleteAll();
        erpNumberSequenceRepository.deleteAll();

        emailLogRepository.deleteAll();
        emailOutboxRepository.deleteAll();
        notificationRepository.deleteAll();
        securityAuditLogRepository.deleteAll();
        wastageRecordRepository.deleteAll();
        statusHistoryRepository.deleteAll();
        paymentRepository.deleteAll();
        reservationItemRepository.deleteAll();
        reservationRepository.deleteAll();
        idempotencyKeyRepository.deleteAll();
        orderItemRepository.deleteAll();
        fulfillmentRepository.deleteAll();
        orderRepository.deleteAll();
        sequenceRepository.deleteAll();
        quoteRepository.deleteAll();
        cartItemRepository.deleteAll();
        cartRepository.deleteAll();
        movementRepository.deleteAll();
        batchRepository.deleteAll();
        bulkPricingRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        slotRepository.deleteAll();
        zoneRepository.deleteAll();
        addressRepository.deleteAll();
        customerProfileRepository.deleteAll();
        supplierProfileRepository.deleteAll();
        authSessionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();

        ensureRolesExist();

        superAdminUser = createUser("Super Owner", "super7@freshbulk.test", "+919700000001", RoleName.SUPER_ADMIN);
        adminUser = createUser("Mandi Admin", "admin7@freshbulk.test", "+919700000002", RoleName.ADMIN);
        customerUser = createCustomer("Kovai Buyer", "buyer7a@freshbulk.test", "+919700000003", "Kovai Supermart");
        secondCustomerUser = createCustomer("Madras Buyer", "buyer7b@freshbulk.test", "+919700000004", "Madras Hotel");

        supplierUserA = createUser("Farmer A", "supplier7a@freshbulk.test", "+919700000005", RoleName.SUPPLIER);
        supplierA = new SupplierProfile();
        supplierA.setUser(supplierUserA);
        supplierA.setSupplierName("Cauvery Agro Farms");
        supplierA.setFarmName("Thanjavur");
        supplierA.setVerificationStatus(VerificationStatus.APPROVED);
        supplierA = supplierProfileRepository.save(supplierA);

        supplierUserB = createUser("Farmer B", "supplier7b@freshbulk.test", "+919700000006", RoleName.SUPPLIER);
        supplierB = new SupplierProfile();
        supplierB.setUser(supplierUserB);
        supplierB.setSupplierName("Nilgiri Greens");
        supplierB.setFarmName("Ooty");
        supplierB.setVerificationStatus(VerificationStatus.APPROVED);
        supplierB = supplierProfileRepository.save(supplierB);

        Category vegCat = new Category();
        vegCat.setName("Fresh Vegetables");
        vegCat.setSlug("fresh-veg-p7");
        vegCat.setActive(true);
        vegCat = categoryRepository.save(vegCat);

        tomatoProduct = new Product();
        tomatoProduct.setSupplier(supplierA);
        tomatoProduct.setCategory(vegCat);
        tomatoProduct.setName("Country Tomatoes");
        tomatoProduct.setSlug("country-tomatoes-p7");
        tomatoProduct.setSku("AWM-TOM-7001");
        tomatoProduct.setBaseUnit(ProductUnit.KG);
        tomatoProduct.setInventoryUnit(ProductUnit.KG);
        tomatoProduct.setUnitConversionFactor(new BigDecimal("1.000"));
        tomatoProduct.setBasePrice(new BigDecimal("35.00"));
        tomatoProduct.setTaxRate(new BigDecimal("0.00"));
        tomatoProduct.setMinimumOrderQuantity(new BigDecimal("5.000"));
        tomatoProduct.setQuantityIncrement(new BigDecimal("5.000"));
        tomatoProduct.setQualityGrade(QualityGrade.GRADE_A);
        tomatoProduct.setProductStatus(ProductStatus.ACTIVE);
        tomatoProduct = productRepository.save(tomatoProduct);

        DeliveryZone chennaiZone = new DeliveryZone();
        chennaiZone.setZoneName("Chennai Central");
        chennaiZone.setZoneCode("CHN-CEN");
        chennaiZone.setCity("Chennai");
        chennaiZone.setState("Tamil Nadu");
        chennaiZone.setServiceablePincodes("600001,600002");
        chennaiZone.setBaseDeliveryCharge(new BigDecimal("100.00"));
        chennaiZone.setFreeDeliveryThreshold(new BigDecimal("10000.00"));
        chennaiZone.setActive(true);
        zoneRepository.save(chennaiZone);

        customerChennaiAddress = new Address();
        customerChennaiAddress.setUser(customerUser);
        customerChennaiAddress.setAddressType(AddressType.BUSINESS);
        customerChennaiAddress.setRecipientName("Kovai Buyer");
        customerChennaiAddress.setPhoneNumber("+919700000003");
        customerChennaiAddress.setAddressLine1("12 Koyambedu Market Road");
        customerChennaiAddress.setCity("Chennai");
        customerChennaiAddress.setState("Tamil Nadu");
        customerChennaiAddress.setPostalCode("600001");
        customerChennaiAddress.setCountry("India");
        customerChennaiAddress.setDefault(true);
        customerChennaiAddress = addressRepository.save(customerChennaiAddress);

        ExpenseCategory cat = new ExpenseCategory();
        cat.setName("Transport & Freight");
        cat.setCode("TRANSPORT_FREIGHT");
        cat.setActive(true);
        transportExpenseCat = expenseCategoryRepository.save(cat);
    }

    @Test
    void purchaseOrderWorkflowAndPartialThenCompleteGrnWithProportionalLandedCost() throws Exception {
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);

        // 1. Create PO for 100 kg @ Rs. 20 + Rs. 200 transport -> expected landed cost 22.00/kg
        Map<String, Object> poPayload = Map.of(
                "supplierId", supplierA.getId(),
                "purchaseDate", LocalDate.now().toString(),
                "expectedDeliveryDate", LocalDate.now().plusDays(1).toString(),
                "transportationCharges", new BigDecimal("200.00"),
                "submitImmediately", true,
                "items", List.of(Map.of(
                        "productId", tomatoProduct.getId(),
                        "orderedQuantity", new BigDecimal("100.000"),
                        "purchasingUnit", "KG",
                        "unitPurchasePrice", new BigDecimal("20.00"),
                        "qualityGrade", "GRADE_A"
                ))
        );

        MvcResult createPoRes = mockMvc.perform(post("/api/v1/admin/purchases")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.purchaseStatus").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.data.grandTotal").value(2200.0))
                .andReturn();

        JsonNode poJson = objectMapper.readTree(createPoRes.getResponse().getContentAsString()).get("data");
        long poId = poJson.get("id").asLong();
        long poItemId = poJson.get("items").get(0).get("id").asLong();

        // Approve & Send PO
        mockMvc.perform(post("/api/v1/admin/purchases/" + poId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sendToSupplierImmediately\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purchaseStatus").value("SENT_TO_SUPPLIER"));

        // 2. Partial GRN #1: 70 received, 60 accepted, 10 rejected -> only 60 enters sellable stock
        Map<String, Object> grn1 = Map.of(
                "purchaseOrderId", poId,
                "idempotencyKey", "grn-idem-1",
                "items", List.of(Map.of(
                        "purchaseOrderItemId", poItemId,
                        "receivedQuantity", new BigDecimal("70.000"),
                        "acceptedQuantity", new BigDecimal("60.000"),
                        "rejectedQuantity", new BigDecimal("10.000"),
                        "damagedQuantity", BigDecimal.ZERO
                ))
        );

        mockMvc.perform(post("/api/v1/admin/goods-receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAcceptedQuantity").value(60.0))
                .andExpect(jsonPath("$.data.totalRejectedQuantity").value(10.0))
                .andExpect(jsonPath("$.data.allocatedProcurementCost").value(120.0))
                .andExpect(jsonPath("$.data.totalLandedCost").value(1320.0))
                .andExpect(jsonPath("$.data.items[0].landedUnitCost").value(22.0));

        // Duplicate GRN idempotency key must be rejected cleanly
        mockMvc.perform(post("/api/v1/admin/goods-receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn1)))
                .andExpect(status().isConflict());

        // PO status should now be PARTIALLY_RECEIVED
        mockMvc.perform(get("/api/v1/admin/purchases/" + poId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purchaseStatus").value("PARTIALLY_RECEIVED"));

        // 3. Remaining GRN #2: 30 received & accepted -> PO transitions to RECEIVED
        Map<String, Object> grn2 = Map.of(
                "purchaseOrderId", poId,
                "idempotencyKey", "grn-idem-2",
                "items", List.of(Map.of(
                        "purchaseOrderItemId", poItemId,
                        "receivedQuantity", new BigDecimal("30.000"),
                        "acceptedQuantity", new BigDecimal("30.000"),
                        "rejectedQuantity", BigDecimal.ZERO
                ))
        );

        mockMvc.perform(post("/api/v1/admin/goods-receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.allocatedProcurementCost").value(60.0));

        mockMvc.perform(get("/api/v1/admin/purchases/" + poId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purchaseStatus").value("RECEIVED"));

        // Verify accepted inventory sum = 90 (rejected 10 never added!)
        List<InventoryBatch> batches = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(tomatoProduct.getId());
        BigDecimal totalAvailable = batches.stream().map(InventoryBatch::getAvailableQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalAvailable).isEqualByComparingTo("90.000");
        assertThat(batches.get(0).getLandedUnitCost()).isEqualByComparingTo("22.00");

        // Supplier Ledger payable must reflect accepted goods value = 90 * 20 = 1800 (transport 180 is landed cost, not payable to supplier)
        mockMvc.perform(get("/api/v1/admin/ledgers/suppliers/" + supplierA.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingPayable").value(1800.0));

        // Supplier performance should show 10% rejection
        mockMvc.perform(get("/api/v1/supplier/performance")
                        .header("Authorization", "Bearer " + issueAccessToken(supplierUserA, RoleName.SUPPLIER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAcceptedQuantity").value(90.0))
                .andExpect(jsonPath("$.data.rejectionPercentage").value(10.0));
    }

    @Test
    void quotationVersioningExpiryAcceptanceSingleConversionAndCrossCustomerIsolation() throws Exception {
        createBatch(tomatoProduct, "B-QT-01", new BigDecimal("200.000"), new BigDecimal("20.00"));
        String custAToken = issueAccessToken(customerUser, RoleName.CUSTOMER);
        String custBToken = issueAccessToken(secondCustomerUser, RoleName.CUSTOMER);
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);

        // Customer A submits RFQ
        MvcResult rfqRes = mockMvc.perform(post("/api/v1/quotations")
                        .header("Authorization", "Bearer " + custAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerNotes", "Need bulk restaurant rate",
                                "items", List.of(Map.of(
                                        "productId", tomatoProduct.getId(),
                                        "requestedQuantity", new BigDecimal("50.000"),
                                        "unit", "KG",
                                        "targetUnitPrice", new BigDecimal("28.00")
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andReturn();

        JsonNode qJson = objectMapper.readTree(rfqRes.getResponse().getContentAsString()).get("data");
        long qId = qJson.get("id").asLong();
        long qItemId = qJson.get("items").get(0).get("id").asLong();

        // Cross-customer isolation: Customer B must be denied!
        mockMvc.perform(get("/api/v1/quotations/" + qId)
                        .header("Authorization", "Bearer " + custBToken))
                .andExpect(status().isForbidden());

        // Admin sends v1 quote at Rs. 30/kg
        mockMvc.perform(post("/api/v1/admin/quotations/" + qId + "/respond")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "discountAmount", BigDecimal.ZERO,
                                "validUntil", Instant.now().plus(2, ChronoUnit.DAYS).toString(),
                                "items", List.of(Map.of(
                                        "quotationItemId", qItemId,
                                        "offeredQuantity", new BigDecimal("50.000"),
                                        "offeredUnitPrice", new BigDecimal("30.00")
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("QUOTED"))
                .andExpect(jsonPath("$.data.currentVersion").value(2));

        // Customer requests revision -> Admin revises to Rs. 29/kg (v3)
        mockMvc.perform(post("/api/v1/quotations/" + qId + "/request-revision")
                        .header("Authorization", "Bearer " + custAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Lower to 29 please\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVISION_REQUESTED"));

        mockMvc.perform(post("/api/v1/admin/quotations/" + qId + "/revise")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "discountAmount", new BigDecimal("50.00"),
                                "validUntil", Instant.now().plus(2, ChronoUnit.DAYS).toString(),
                                "items", List.of(Map.of(
                                        "quotationItemId", qItemId,
                                        "offeredQuantity", new BigDecimal("50.000"),
                                        "offeredUnitPrice", new BigDecimal("29.00")
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentVersion").value(3))
                .andExpect(jsonPath("$.data.grandTotal").value(1400.0));

        // Customer accepts and converts to wholesale order once
        mockMvc.perform(post("/api/v1/quotations/" + qId + "/accept")
                        .header("Authorization", "Bearer " + custAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));

        Map<String, Object> convertReq = Map.of(
                "deliveryAddressId", customerChennaiAddress.getId(),
                "deliveryMethod", DeliveryMethod.SELF_PICKUP.name(),
                "paymentMethod", "CASH_ON_DELIVERY",
                "idempotencyKey", "qt-convert-1"
        );

        mockMvc.perform(post("/api/v1/quotations/" + qId + "/convert-to-order")
                        .header("Authorization", "Bearer " + custAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(convertReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sourceQuotationId").value(qId))
                .andExpect(jsonPath("$.data.totalAmount").value(1400.0));

        // Duplicate conversion attempt rejected cleanly
        mockMvc.perform(post("/api/v1/quotations/" + qId + "/convert-to-order")
                        .header("Authorization", "Bearer " + custAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(convertReq)))
                .andExpect(status().isConflict());
    }

    @Test
    void customerCreditConcurrencyCheckDeliveryRecognitionManualPaymentAndReversal() throws Exception {
        createBatch(tomatoProduct, "B-CR-01", new BigDecimal("500.000"), new BigDecimal("20.00"));
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);
        String custToken = issueAccessToken(customerUser, RoleName.CUSTOMER);

        // Credit is disabled by default -> customer cannot approve own credit
        mockMvc.perform(put("/api/v1/admin/credit/customers/" + customerUser.getId())
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditEnabled\":true,\"creditStatus\":\"ACTIVE\",\"creditLimit\":5000,\"creditPeriodDays\":15}"))
                .andExpect(status().isForbidden());

        // Admin approves Rs. 2500 credit limit
        mockMvc.perform(put("/api/v1/admin/credit/customers/" + customerUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditEnabled\":true,\"creditStatus\":\"ACTIVE\",\"creditLimit\":2500,\"creditPeriodDays\":15,\"maxOverdueGraceDays\":3,\"blockOnOverdue\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableCredit").value(2500.0));

        // Add 50 kg (50 * 35 = 1750) to cart via quote & fire two concurrent orders against Rs. 2500 limit -> one must fail!
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + tomatoProduct.getId() + ",\"quantity\":50,\"unit\":\"KG\"}"))
                .andExpect(status().isOk());

        MvcResult q1 = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CREDIT\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String qt1 = objectMapper.readTree(q1.getResponse().getContentAsString()).get("data").get("quoteToken").asString();

        MvcResult q2 = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CREDIT\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String qt2 = objectMapper.readTree(q2.getResponse().getContentAsString()).get("data").get("quoteToken").asString();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> c1 = () -> mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteToken\":\"" + qt1 + "\",\"idempotencyKey\":\"cr-1\",\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CREDIT\"}"))
                .andReturn().getResponse().getStatus();
        Callable<Integer> c2 = () -> mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteToken\":\"" + qt2 + "\",\"idempotencyKey\":\"cr-2\",\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CREDIT\"}"))
                .andReturn().getResponse().getStatus();

        List<Future<Integer>> futures = pool.invokeAll(List.of(c1, c2));
        pool.shutdown();
        List<Integer> statuses = List.of(futures.get(0).get(), futures.get(1).get());
        assertThat(statuses).containsExactlyInAnyOrder(201, 400);

        // Fetch placed order, progress to DELIVERED -> verify debit ledger & available credit recalculation
        Order placedOrder = orderRepository.findAll().get(0);
        for (String next : List.of("CONFIRMED", "PACKED", "DISPATCHED", "DELIVERED")) {
            mockMvc.perform(patch("/api/v1/admin/orders/" + placedOrder.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetStatus\":\"" + next + "\"}"))
                    .andExpect(status().isOk());
        }

        // Delivered Rs. 1750 -> outstandingReceivables = 1750, availableCredit = 750
        mockMvc.perform(get("/api/v1/customer/credit")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingReceivables").value(1750.0))
                .andExpect(jsonPath("$.data.availableCredit").value(750.0));

        // Record manual payment of Rs. 1000
        MvcResult payRes = mockMvc.perform(post("/api/v1/admin/payments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyType", "CUSTOMER",
                                "customerId", customerUser.getId(),
                                "paymentMethod", "BANK_TRANSFER",
                                "amount", new BigDecimal("1000.00"),
                                "externalReference", "UTR-99887766",
                                "confirmImmediately", true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long paymentId = objectMapper.readTree(payRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        // Duplicate external reference must be rejected cleanly
        mockMvc.perform(post("/api/v1/admin/payments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyType", "CUSTOMER",
                                "customerId", customerUser.getId(),
                                "paymentMethod", "BANK_TRANSFER",
                                "amount", new BigDecimal("1000.00"),
                                "externalReference", "UTR-99887766",
                                "confirmImmediately", true
                        ))))
                .andExpect(status().isConflict());

        // Outstanding should now be 750
        mockMvc.perform(get("/api/v1/customer/credit")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingReceivables").value(750.0));

        // Reversing payment restores outstanding to 1750 without mutating original entry
        mockMvc.perform(post("/api/v1/admin/payments/" + paymentId + "/reverse")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cheque bounced\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("REVERSED"));

        mockMvc.perform(get("/api/v1/customer/credit")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outstandingReceivables").value(1750.0));
    }

    @Test
    void expensesSeparationOfDutiesReturnsWastageAndProfitLossAccountingAccuracy() throws Exception {
        InventoryBatch batch = createBatch(tomatoProduct, "B-PL-01", new BigDecimal("200.000"), new BigDecimal("20.00"));
        String superToken = issueAccessToken(superAdminUser, RoleName.SUPER_ADMIN);
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);
        String custToken = issueAccessToken(customerUser, RoleName.CUSTOMER);

        // 1. Admin creates expense of Rs. 200 -> cannot self-approve when separateExpenseApprover=true!
        MvcResult expRes = mockMvc.perform(post("/api/v1/admin/expenses")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", transportExpenseCat.getId(),
                                "amount", new BigDecimal("200.00"),
                                "paymentMethod", "CASH",
                                "description", "Diesel for morning dispatch van",
                                "submitForApproval", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.approvalStatus").value("PENDING_APPROVAL"))
                .andReturn();
        long expId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/admin/expenses/" + expId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Super Admin approves expense
        mockMvc.perform(post("/api/v1/admin/expenses/" + expId + "/approve")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));

        // 2. Customer orders 20 kg @ Rs. 35 (= 700), COGS = 20 * 20 = 400, delivered
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + tomatoProduct.getId() + ",\"quantity\":20,\"unit\":\"KG\"}"))
                .andExpect(status().isOk());
        MvcResult qRes = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CASH_ON_DELIVERY\"}"))
                .andReturn();
        String qt = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("data").get("quoteToken").asString();
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteToken\":\"" + qt + "\",\"idempotencyKey\":\"pl-ord-1\",\"deliveryMethod\":\"SELF_PICKUP\",\"paymentMethod\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isCreated());

        Order order = orderRepository.findAll().get(0);
        for (String next : List.of("CONFIRMED", "PACKED", "DISPATCHED", "DELIVERED")) {
            mockMvc.perform(patch("/api/v1/admin/orders/" + order.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetStatus\":\"" + next + "\"}"))
                    .andExpect(status().isOk());
        }

        // 3. Customer returns 4 kg (= Rs. 140 credit), 2 kg SELLABLE (restored) + 2 kg DAMAGED
        MvcResult retRes = mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", order.getId(),
                                "reason", "DAMAGED_VEGETABLES",
                                "items", List.of(Map.of(
                                        "orderItemId", orderItemRepository.findAll().get(0).getId(),
                                        "returnedQuantity", new BigDecimal("4.000")
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long retId = objectMapper.readTree(retRes.getResponse().getContentAsString()).get("data").get("id").asLong();
        long retItemId = objectMapper.readTree(retRes.getResponse().getContentAsString()).get("data").get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/admin/returns/customers/" + retId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mockMvc.perform(post("/api/v1/admin/returns/customers/" + retId + "/inspect")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "adminNotes", "Verified return",
                                "items", List.of(Map.of(
                                        "returnItemId", retItemId,
                                        "disposition", "SELLABLE"
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.totalRefundCredit").value(140.0));

        // 4. Enable wastage approval policy, Supplier records 5 kg wastage (@ 20 = Rs. 100), Admin approves
        mockMvc.perform(put("/api/v1/super-admin/business-settings")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wastageApprovalRequired\":true}"))
                .andExpect(status().isOk());

        String supAToken = issueAccessToken(supplierUserA, RoleName.SUPPLIER);
        MvcResult wasRes = mockMvc.perform(post("/api/v1/supplier/inventory/wastage")
                        .header("Authorization", "Bearer " + supAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "batchId", batch.getId(),
                                "wastedQuantity", new BigDecimal("5.000"),
                                "reason", WastageReason.SPOILED.name(),
                                "wastageDate", LocalDate.now().toString()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.approvalStatus").value("PENDING_APPROVAL"))
                .andReturn();
        long wastageId = objectMapper.readTree(wasRes.getResponse().getContentAsString()).get("data").get("id").asLong();
        mockMvc.perform(post("/api/v1/admin/inventory/wastage/" + wastageId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));

        // 5. Verify GAAP-accurate Profit & Loss math:
        // Gross Sales = 700, Return Credits = 140 => Net Sales = 560 (16 kg net @ 35)
        // Delivered COGS = 400 (20 kg @ 20), Restored SELLABLE Return COGS reversal = -80 (4 kg @ 20) => Net COGS = 320
        // Gross Profit = 560 - 320 = 240 (16 kg * 15 margin)
        // Expenses = 200, Wastage = 100 => Operating Profit = 240 - 300 = -60
        mockMvc.perform(get("/api/v1/admin/business-reports/profit-loss")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recognizedGrossSales").value(700.0))
                .andExpect(jsonPath("$.data.customerReturnCredits").value(140.0))
                .andExpect(jsonPath("$.data.netSales").value(560.0))
                .andExpect(jsonPath("$.data.costOfGoodsSold").value(320.0))
                .andExpect(jsonPath("$.data.grossProfit").value(240.0))
                .andExpect(jsonPath("$.data.operatingExpenses").value(200.0))
                .andExpect(jsonPath("$.data.recognizedWastageLoss").value(100.0))
                .andExpect(jsonPath("$.data.operatingProfit").value(-60.0));

        // Business dashboard & CSV export respond cleanly
        mockMvc.perform(get("/api/v1/admin/business-dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recognizedSales").value(560.0));

        mockMvc.perform(get("/api/v1/admin/business-reports/profit-loss/export")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NetSales,560.00")))
                .andExpect(content().string(containsString("OperatingProfit,'-60.00")));

        // Verify email outbox notification was queued for centralized SMTP delivery
        assertThat(emailOutboxRepository.count()).isGreaterThan(0);
    }

    @Test
    void rbacIsolationAndBusinessSettingsGovernance() throws Exception {
        String custToken = issueAccessToken(customerUser, RoleName.CUSTOMER);
        String supBToken = issueAccessToken(supplierUserB, RoleName.SUPPLIER);
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);
        String superToken = issueAccessToken(superAdminUser, RoleName.SUPER_ADMIN);

        // Customer cannot open Admin ERP routes
        mockMvc.perform(get("/api/v1/admin/business-dashboard")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isForbidden());

        // Supplier B cannot inspect Supplier A's admin ledger
        mockMvc.perform(get("/api/v1/admin/ledgers/suppliers/" + supplierA.getId())
                        .header("Authorization", "Bearer " + supBToken))
                .andExpect(status().isForbidden());

        // Admin cannot modify Super Admin Business Settings
        mockMvc.perform(put("/api/v1/super-admin/business-settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"Unauthorized Change\"}"))
                .andExpect(status().isForbidden());

        // Super Admin updates Business Settings cleanly
        mockMvc.perform(put("/api/v1/super-admin/business-settings")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"Arun Wholesale Mandi\",\"timezone\":\"Asia/Kolkata\",\"quotationValidityDays\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quotationValidityDays").value(5));
    }

    private void ensureRolesExist() {
        for (RoleName rn : RoleName.values()) {
            roleRepository.findByName(rn).orElseGet(() -> {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                return roleRepository.save(r);
            });
        }
    }

    private User createUser(String fullName, String email, String phone, RoleName roleName) {
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhoneNumber(phone);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setEmailVerified(true);
        u = userRepository.save(u);
        Role role = roleRepository.findByName(roleName).orElseThrow();
        userRoleRepository.save(new UserRole(u, role));
        return u;
    }

    private User createCustomer(String fullName, String email, String phone, String businessName) {
        User u = createUser(fullName, email, phone, RoleName.CUSTOMER);
        CustomerProfile cp = new CustomerProfile();
        cp.setUser(u);
        cp.setBusinessName(businessName);
        cp.setBusinessType(BusinessType.SUPERMARKET);
        cp.setContactPerson(fullName);
        cp.setBusinessPhone(phone);
        cp.setVerificationStatus(VerificationStatus.APPROVED);
        customerProfileRepository.save(cp);
        return u;
    }

    private InventoryBatch createBatch(Product product, String batchNumber, BigDecimal qty, BigDecimal cost) {
        InventoryBatch b = new InventoryBatch();
        b.setProduct(product);
        b.setSupplier(product.getSupplier());
        b.setBatchNumber(batchNumber);
        b.setReceivedQuantity(qty);
        b.setAvailableQuantity(qty);
        b.setReservedQuantity(BigDecimal.ZERO.setScale(3));
        b.setPurchasePrice(cost);
        b.setLandedUnitCost(cost);
        b.setReceivedDate(LocalDate.now());
        b.setExpiryDate(LocalDate.now().plusDays(10));
        b.setBatchStatus(BatchStatus.AVAILABLE);
        return batchRepository.save(b);
    }

    private String issueAccessToken(User user, RoleName role) {
        MockHttpServletRequest mockReq = new MockHttpServletRequest();
        mockReq.setRemoteAddr("127.0.0.1");
        var session = authSessionService.createSession(user, "tab-" + user.getId(), mockReq);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
