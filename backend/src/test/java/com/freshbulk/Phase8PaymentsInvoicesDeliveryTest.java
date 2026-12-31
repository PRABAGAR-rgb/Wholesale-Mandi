package com.freshbulk;

import com.freshbulk.entity.Address;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AddressType;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.*;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import com.freshbulk.service.RazorpayGatewayService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase8;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "app.payment.gateway-enabled=true",
        "app.payment.mode=test",
        "app.payment.key-id=rzp_test_Phase8Key123",
        "app.payment.key-secret=rzp_test_secret_Phase8SecretKey",
        "app.payment.webhook-secret=whsec_phase8_test_secret",
        "app.payment.currency=INR",
        "app.payment.expiry-minutes=15",
        "app.delivery.otp-secret=Phase8DeliveryOtpSecretKey32Bytes!",
        "app.delivery.otp-resend-cooldown-seconds=0",
        "app.jwt.secret=TestOnlyPhase8FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase8PaymentsInvoicesDeliveryTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("central@freshbulk.test", "mock-secret"))
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void overrideMailPort(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.port", () -> greenMail.getSmtp().getPort());
    }

    @MockitoBean
    private RazorpayGatewayService razorpayGatewayService;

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
    @Autowired private AddressRepository addressRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryBatchRepository batchRepository;
    @Autowired private InventoryMovementRepository movementRepository;
    @Autowired private DeliveryZoneRepository zoneRepository;
    @Autowired private DeliverySlotRepository slotRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private CheckoutQuoteRepository quoteRepository;
    @Autowired private OrderIdempotencyKeyRepository idempotencyKeyRepository;
    @Autowired private InventoryReservationItemRepository reservationItemRepository;
    @Autowired private InventoryReservationRepository reservationRepository;
    @Autowired private OrderStatusHistoryRepository statusHistoryRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private OrderFulfillmentRepository fulfillmentRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderNumberSequenceRepository sequenceRepository;

    @Autowired private PaymentAttemptRepository paymentAttemptRepository;
    @Autowired private PaymentWebhookEventRepository webhookEventRepository;
    @Autowired private PaymentReconciliationRecordRepository reconciliationRecordRepository;
    @Autowired private RefundHistoryRepository refundHistoryRepository;
    @Autowired private RefundRepository refundRepository;
    @Autowired private CreditNoteRepository creditNoteRepository;
    @Autowired private InvoiceItemRepository invoiceItemRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private InvoiceNumberSequenceRepository invoiceSeqRepository;
    @Autowired private ProductTaxRateRepository productTaxRateRepository;
    @Autowired private TaxConfigurationRepository taxConfigurationRepository;

    @Autowired private CodSettlementAllocationRepository codSettlementAllocationRepository;
    @Autowired private CodSettlementRepository codSettlementRepository;
    @Autowired private CodCollectionRepository codCollectionRepository;
    @Autowired private DeliveryProofRepository deliveryProofRepository;
    @Autowired private DeliveryOtpRepository deliveryOtpRepository;
    @Autowired private DeliveryLocationUpdateRepository locationUpdateRepository;
    @Autowired private DeliveryStatusHistoryRepository deliveryStatusHistoryRepository;
    @Autowired private DeliveryAssignmentRepository deliveryAssignmentRepository;
    @Autowired private DeliveryRepository deliveryRepository;

    @Autowired private PaymentRepository paymentRepository;
    @Autowired private CatalogAuditLogRepository catalogAuditLogRepository;
    @Autowired private ErpAuditLogRepository erpAuditLogRepository;
    @Autowired private ErpNumberSequenceRepository erpNumberSequenceRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SecurityAuditLogRepository securityAuditLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;

    private User superAdmin;
    private User customerUser;
    private User otherCustomerUser;
    private User deliveryPartnerUser;
    private DeliveryPartnerProfile partnerProfile;
    private Product onionProduct;
    private Product spiceMixProduct;
    private Address tnAddress;
    private Address kaAddress;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        codSettlementAllocationRepository.deleteAll();
        codSettlementRepository.deleteAll();
        codCollectionRepository.deleteAll();
        deliveryProofRepository.deleteAll();
        deliveryOtpRepository.deleteAll();
        locationUpdateRepository.deleteAll();
        deliveryStatusHistoryRepository.deleteAll();
        deliveryAssignmentRepository.deleteAll();
        deliveryRepository.deleteAll();

        creditNoteRepository.deleteAll();
        refundHistoryRepository.deleteAll();
        refundRepository.deleteAll();
        invoiceItemRepository.deleteAll();
        invoiceRepository.deleteAll();
        invoiceSeqRepository.deleteAll();
        reconciliationRecordRepository.deleteAll();
        webhookEventRepository.deleteAll();
        paymentAttemptRepository.deleteAll();
        paymentRepository.deleteAll();

        statusHistoryRepository.deleteAll();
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
        productTaxRateRepository.deleteAll();
        taxConfigurationRepository.deleteAll();
        movementRepository.deleteAll();
        batchRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        slotRepository.deleteAll();
        zoneRepository.deleteAll();
        addressRepository.deleteAll();
        partnerProfileRepository.deleteAll();
        customerProfileRepository.deleteAll();
        supplierProfileRepository.deleteAll();
        erpAuditLogRepository.deleteAll();
        erpNumberSequenceRepository.deleteAll();
        catalogAuditLogRepository.deleteAll();
        emailLogRepository.deleteAll();
        emailOutboxRepository.deleteAll();
        notificationRepository.deleteAll();
        securityAuditLogRepository.deleteAll();
        authSessionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();

        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                Role r = new Role();
                r.setName(rn);
                r.setDescription(rn.name());
                roleRepository.save(r);
            }
        }

        superAdmin = createUser("Super Admin", "super8@freshbulk.test", "+919800000001", RoleName.SUPER_ADMIN);
        customerUser = createCustomer("Arjun Retail", "arjun@freshbulk.test", "+919800000002", "Arjun Stores");
        otherCustomerUser = createCustomer("Bala Mart", "bala@freshbulk.test", "+919800000003", "Bala Supermart");
        deliveryPartnerUser = createDeliveryPartner("Karthik Driver", "karthik@freshbulk.test", "+919800000004");

        User supUser = createUser("Mandi Farm", "farm8@freshbulk.test", "+919800000005", RoleName.SUPPLIER);
        SupplierProfile supplier = new SupplierProfile();
        supplier.setUser(supUser);
        supplier.setSupplierName("Cauvery Vegetable Co");
        supplier.setFarmName("Erode Farm");
        supplier.setVerificationStatus(VerificationStatus.APPROVED);
        supplier = supplierProfileRepository.save(supplier);

        Category cat = new Category();
        cat.setName("Vegetables & Produce");
        cat.setSlug("vegetables-produce");
        cat.setDisplayOrder(1);
        cat.setActive(true);
        cat = categoryRepository.save(cat);

        onionProduct = createApprovedProduct("Red Onion", "ONION-RED-P8", new BigDecimal("40.00"), cat, supplier);
        spiceMixProduct = createApprovedProduct("Processed Garlic Paste Pack", "GARLIC-PACK-P8", new BigDecimal("100.00"), cat, supplier);

        seedStock(onionProduct, new BigDecimal("500.000"));
        seedStock(spiceMixProduct, new BigDecimal("300.000"));

        DeliveryZone tnZone = new DeliveryZone();
        tnZone.setZoneName("Chennai Koyambedu");
        tnZone.setZoneCode("CHN-P8");
        tnZone.setCity("Chennai");
        tnZone.setState("Tamil Nadu");
        tnZone.setServiceablePincodes("600092,560001");
        tnZone.setBaseDeliveryCharge(new BigDecimal("100.00"));
        tnZone.setFreeDeliveryThreshold(new BigDecimal("5000.00"));
        tnZone.setMinimumOrderAmount(new BigDecimal("100.00"));
        tnZone.setPerKgCharge(new BigDecimal("2.00"));
        tnZone.setPerKmCharge(new BigDecimal("5.00"));
        tnZone.setActive(true);
        zoneRepository.save(tnZone);

        tnAddress = createAddress(customerUser, "Chennai", "Tamil Nadu", "600092", true);
        kaAddress = createAddress(customerUser, "Bengaluru", "Karnataka", "560001", false);
    }

    @Test
    void razorpayOnlinePaymentVerificationInvoicePdfAndAuthorizationGuard() throws Exception {
        String custToken = tokenFor(customerUser, RoleName.CUSTOMER);
        String otherToken = tokenFor(otherCustomerUser, RoleName.CUSTOMER);

        // Add 10 kg onions @ Rs 40 = Rs 400 + Rs 100 delivery = Rs 500
        Long orderId = placeOrderViaApi(custToken, onionProduct.getId(), "10.000", tnAddress.getId(), "RAZORPAY_ONLINE", "idem-rzp-1");

        when(razorpayGatewayService.createOrder(any(), anyString(), anyString()))
                .thenReturn(new RazorpayGatewayService.GatewayOrderResult("order_rzp_1001", 50000L, "INR", "created"));

        MvcResult initRes = mockMvc.perform(post("/api/v1/payments/razorpay/create-order")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("orderId", orderId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerOrderId").value("order_rzp_1001"))
                .andExpect(jsonPath("$.data.amountInPaise").value(50000))
                .andReturn();
        Long paymentId = objectMapper.readTree(initRes.getResponse().getContentAsString()).path("data").path("paymentId").asLong();

        // Tampered signature must fail
        when(razorpayGatewayService.verifyPaymentSignature("order_rzp_1001", "pay_rzp_bad", "bad_sig")).thenReturn(false);
        mockMvc.perform(post("/api/v1/payments/razorpay/verify")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "paymentId", paymentId,
                                "razorpayOrderId", "order_rzp_1001",
                                "razorpayPaymentId", "pay_rzp_bad",
                                "razorpaySignature", "bad_sig"
                        ))))
                .andExpect(status().isBadRequest());

        // Valid signature + gateway capture confirmation
        when(razorpayGatewayService.verifyPaymentSignature("order_rzp_1001", "pay_rzp_valid1", "sig_ok")).thenReturn(true);
        when(razorpayGatewayService.fetchPayment("pay_rzp_valid1"))
                .thenReturn(new RazorpayGatewayService.GatewayPaymentDetails("pay_rzp_valid1", "order_rzp_1001", "captured", 50000L, 1180L, "INR", true));

        mockMvc.perform(post("/api/v1/payments/razorpay/verify")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "paymentId", paymentId,
                                "razorpayOrderId", "order_rzp_1001",
                                "razorpayPaymentId", "pay_rzp_valid1",
                                "razorpaySignature", "sig_ok"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("CAPTURED"));

        // Invoice generated automatically; verify PDF starts with %PDF-
        MvcResult invRes = mockMvc.perform(get("/api/v1/orders/" + orderId + "/invoice")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentType").value("COMMERCIAL_INVOICE"))
                .andReturn();
        Long invoiceId = objectMapper.readTree(invRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult pdfRes = mockMvc.perform(get("/api/v1/invoices/" + invoiceId + "/download")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

        // Second customer cannot download first customer's invoice
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId + "/download")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void razorpayWebhookVerificationIdempotencyAndReconciliation() throws Exception {
        String custToken = tokenFor(customerUser, RoleName.CUSTOMER);
        String adminToken = tokenFor(superAdmin, RoleName.SUPER_ADMIN);

        Long orderId = placeOrderViaApi(custToken, onionProduct.getId(), "10.000", tnAddress.getId(), "RAZORPAY_ONLINE", "idem-wh-1");
        when(razorpayGatewayService.createOrder(any(), anyString(), anyString()))
                .thenReturn(new RazorpayGatewayService.GatewayOrderResult("order_rzp_wh1", 50000L, "INR", "created"));

        MvcResult initRes = mockMvc.perform(post("/api/v1/payments/razorpay/create-order")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("orderId", orderId))))
                .andExpect(status().isOk())
                .andReturn();
        Long paymentId = objectMapper.readTree(initRes.getResponse().getContentAsString()).path("data").path("paymentId").asLong();

        String whPayload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_wh_99\",\"order_id\":\"order_rzp_wh1\",\"amount\":50000,\"fee\":1000,\"status\":\"captured\"}}}}";

        // Reject invalid signature
        when(razorpayGatewayService.verifyWebhookSignature(whPayload, "invalid_sig")).thenReturn(false);
        mockMvc.perform(post("/api/v1/payments/razorpay/webhook")
                        .header("X-Razorpay-Signature", "invalid_sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(whPayload))
                .andExpect(status().isUnauthorized());

        // Accept valid signature and handle duplicate event idempotently
        when(razorpayGatewayService.verifyWebhookSignature(whPayload, "valid_wh_sig")).thenReturn(true);
        mockMvc.perform(post("/api/v1/payments/razorpay/webhook")
                        .header("X-Razorpay-Signature", "valid_wh_sig")
                        .header("X-Razorpay-Event-Id", "evt_rzp_unique_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(whPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"));

        mockMvc.perform(post("/api/v1/payments/razorpay/webhook")
                        .header("X-Razorpay-Signature", "valid_wh_sig")
                        .header("X-Razorpay-Event-Id", "evt_rzp_unique_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(whPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE"));

        // Admin reconciliation verifies MATCHED status
        when(razorpayGatewayService.fetchOrder("order_rzp_wh1"))
                .thenReturn(new RazorpayGatewayService.GatewayOrderResult("order_rzp_wh1", 50000L, "INR", "paid"));
        when(razorpayGatewayService.fetchPayment("pay_wh_99"))
                .thenReturn(new RazorpayGatewayService.GatewayPaymentDetails("pay_wh_99", "order_rzp_wh1", "captured", 50000L, 1000L, "INR", true));

        mockMvc.perform(post("/api/v1/admin/payments/" + paymentId + "/reconcile")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reconciliationStatus").value("MATCHED"));
    }

    @Test
    void indianGstEngineAndRefundWithCreditNoteLifecycle() throws Exception {
        String adminToken = tokenFor(superAdmin, RoleName.SUPER_ADMIN);
        String custToken = tokenFor(customerUser, RoleName.CUSTOMER);

        // Enabling GST without 15-char GSTIN must fail
        mockMvc.perform(put("/api/v1/super-admin/tax-settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("gstRegistered", true, "gstin", "SHORT"))))
                .andExpect(status().isBadRequest());

        // Configure valid GST registration & make spiceMixProduct 5% GST taxable while keeping onions EXEMPT (0%)
        mockMvc.perform(put("/api/v1/super-admin/tax-settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "gstRegistered", true,
                                "gstin", "33AABCU9603R1ZM",
                                "stateName", "Tamil Nadu",
                                "pricesTaxInclusive", false
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/tax-rates")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", spiceMixProduct.getId(),
                                "hsnCode", "2103",
                                "taxClassification", "TAXABLE",
                                "gstRate", 5.00
                        ))))
                .andExpect(status().isOk());

        // Place inter-state (Karnataka) mixed cart order -> should produce IGST & INVOICE_CUM_BILL_OF_SUPPLY
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", onionProduct.getId(), "quantity", 10, "sellingUnit", "KG"))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", spiceMixProduct.getId(), "quantity", 10, "sellingUnit", "KG"))))
                .andExpect(status().isOk());

        MvcResult qRes = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", kaAddress.getId(),
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "RAZORPAY_ONLINE"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String quoteToken = objectMapper.readTree(qRes.getResponse().getContentAsString()).path("data").path("quoteToken").asString();

        MvcResult ordRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quoteToken", quoteToken,
                                "idempotencyKey", "idem-gst-mix-1",
                                "addressId", kaAddress.getId(),
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "RAZORPAY_ONLINE"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.igstAmount").value(50.00))
                .andReturn();
        Long orderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        when(razorpayGatewayService.createOrder(any(), anyString(), anyString()))
                .thenReturn(new RazorpayGatewayService.GatewayOrderResult("order_rzp_gst1", 155000L, "INR", "created"));
        mockMvc.perform(post("/api/v1/payments/razorpay/create-order")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("orderId", orderId))))
                .andExpect(status().isOk());

        when(razorpayGatewayService.verifyPaymentSignature("order_rzp_gst1", "pay_rzp_gst1", "sig_gst")).thenReturn(true);
        when(razorpayGatewayService.fetchPayment("pay_rzp_gst1"))
                .thenReturn(new RazorpayGatewayService.GatewayPaymentDetails("pay_rzp_gst1", "order_rzp_gst1", "captured", 155000L, 2000L, "INR", true));

        mockMvc.perform(post("/api/v1/payments/razorpay/verify")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "razorpayOrderId", "order_rzp_gst1",
                                "razorpayPaymentId", "pay_rzp_gst1",
                                "razorpaySignature", "sig_gst"
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/orders/" + orderId + "/invoice")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentType").value("INVOICE_CUM_BILL_OF_SUPPLY"))
                .andExpect(jsonPath("$.data.igstAmount").value(50.00));

        // Partial refund request -> cap guard -> approve -> process -> Credit Note created
        mockMvc.perform(post("/api/v1/refunds")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "amount", 99999.00,
                                "reason", "Excessive refund attempt"
                        ))))
                .andExpect(status().isBadRequest());

        MvcResult rfRes = mockMvc.perform(post("/api/v1/refunds")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId,
                                "amount", 300.00,
                                "reason", "Partial damaged crate"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long refundId = objectMapper.readTree(rfRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/refunds/" + refundId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        when(razorpayGatewayService.createRefund(anyString(), any(), anyString()))
                .thenReturn(new RazorpayGatewayService.GatewayRefundResult("rfnd_rzp_1", 30000L, "processed"));

        mockMvc.perform(post("/api/v1/admin/refunds/" + refundId + "/process")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"));

        mockMvc.perform(get("/api/v1/invoices/credit-notes/my")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].totalAmount").value(300.00));
    }

    @Test
    void deliveryDispatchLocationOtpVerificationAndCodSettlementWorkflow() throws Exception {
        String adminToken = tokenFor(superAdmin, RoleName.SUPER_ADMIN);
        String custToken = tokenFor(customerUser, RoleName.CUSTOMER);
        String partnerToken = tokenFor(deliveryPartnerUser, RoleName.DELIVERY_PARTNER);

        // Place COD order (10 kg onions @ 40 + 100 delivery = 500)
        Long orderId = placeOrderViaApi(custToken, onionProduct.getId(), "10.000", tnAddress.getId(), "CASH_ON_DELIVERY", "idem-cod-del-1");

        // Calculate delivery charge endpoint verification (base 100 + 10kg*2 + 5km*5 = 145)
        mockMvc.perform(post("/api/v1/delivery/calculate-charge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "postalCode", "600092",
                                "subtotal", 400.00,
                                "totalWeightKg", 10.00,
                                "distanceKm", 5.00
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.calculatedCharge").value(145.00));

        // Admin creates delivery dispatch & assigns partner
        MvcResult delCreateRes = mockMvc.perform(post("/api/v1/admin/deliveries/order/" + orderId + "/create")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        Long deliveryId = objectMapper.readTree(delCreateRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/deliveries/" + deliveryId + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("deliveryPartnerId", partnerProfile.getId(), "reason", "Morning route"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryStatus").value("ASSIGNED"));

        // Partner accepts, picks up, marks OUT_FOR_DELIVERY, shares GPS coordinates
        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/status")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetStatus", "OUT_FOR_DELIVERY"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryStatus").value("OUT_FOR_DELIVERY"));

        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/location")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("latitude", 13.0715, "longitude", 80.1982, "accuracyMeters", 12.5))))
                .andExpect(status().isOk());

        // Partner MUST NOT be allowed to generate/read customer Delivery OTP endpoint
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/delivery-otp/generate")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());

        // Owning customer views tracking & generates fresh Delivery OTP
        mockMvc.perform(get("/api/v1/orders/" + orderId + "/tracking")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.latestLocation.latitude").value(13.0715));

        MvcResult otpRes = mockMvc.perform(post("/api/v1/orders/" + orderId + "/delivery-otp/generate")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andReturn();
        String customerOtp = objectMapper.readTree(otpRes.getResponse().getContentAsString()).path("data").path("otp").asString();
        assertThat(customerOtp).hasSize(6);

        // Partner cannot complete OTP verification before collecting COD cash
        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/verify-otp")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", customerOtp))))
                .andExpect(status().isBadRequest());

        // Partner collects COD cash (duplicate collection blocked)
        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/collect-cod")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("collectedAmount", 500.00, "collectionMethod", "CASH"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collectedAmount").value(500.00));

        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/collect-cod")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("collectedAmount", 500.00, "collectionMethod", "CASH"))))
                .andExpect(status().isConflict());

        // Partner fails wrong OTP then succeeds with real customer OTP
        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/verify-otp")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", "000000"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/delivery-partner/deliveries/" + deliveryId + "/verify-otp")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", customerOtp, "recipientName", "Arjun Store Manager"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryStatus").value("DELIVERED"));

        // Admin settles COD once; duplicate settlement rejected
        mockMvc.perform(post("/api/v1/admin/cod-settlements")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deliveryPartnerId", partnerProfile.getId(),
                                "settledAmount", 500.00,
                                "settlementMethod", "CASH"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SETTLED"));

        mockMvc.perform(post("/api/v1/admin/cod-settlements")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deliveryPartnerId", partnerProfile.getId(),
                                "settledAmount", 500.00,
                                "settlementMethod", "CASH"
                        ))))
                .andExpect(status().isBadRequest());
    }

    private Long placeOrderViaApi(String token, Long productId, String qty, Long addressId, String paymentMethod, String idemKey) throws Exception {
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", productId, "quantity", new BigDecimal(qty), "sellingUnit", "KG"))))
                .andExpect(status().isOk());

        MvcResult qRes = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", addressId,
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", paymentMethod
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String quoteToken = objectMapper.readTree(qRes.getResponse().getContentAsString()).path("data").path("quoteToken").asString();

        MvcResult oRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quoteToken", quoteToken,
                                "idempotencyKey", idemKey,
                                "addressId", addressId,
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", paymentMethod
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(oRes.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private User createUser(String fullName, String email, String phone, RoleName roleName) {
        User u = new User();
        u.setFullName(fullName);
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
    }

    private User createCustomer(String fullName, String email, String phone, String bizName) {
        User u = createUser(fullName, email, phone, RoleName.CUSTOMER);
        CustomerProfile cp = new CustomerProfile();
        cp.setUser(u);
        cp.setBusinessName(bizName);
        cp.setBusinessType(BusinessType.SUPERMARKET);
        cp.setContactPerson(fullName);
        cp.setBusinessPhone(phone);
        cp.setVerificationStatus(VerificationStatus.APPROVED);
        cp.setCreditLimit(new BigDecimal("50000.00"));
        customerProfileRepository.save(cp);
        return u;
    }

    private User createDeliveryPartner(String fullName, String email, String phone) {
        User u = createUser(fullName, email, phone, RoleName.DELIVERY_PARTNER);
        DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
        dp.setUser(u);
        dp.setVehicleType("Mini Tempo");
        dp.setVehicleNumber("TN09AB1234");
        dp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        dp.setVerificationStatus(VerificationStatus.APPROVED);
        dp.setMaxCapacityKg(new BigDecimal("1000.000"));
        dp.setActive(true);
        partnerProfile = partnerProfileRepository.save(dp);
        return u;
    }

    private Product createApprovedProduct(String name, String sku, BigDecimal price, Category cat, SupplierProfile supplier) {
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
        p.setLowStockThreshold(new BigDecimal("10.000"));
        p.setQualityGrade(QualityGrade.GRADE_A);
        p.setProductStatus(ProductStatus.ACTIVE);
        return productRepository.save(p);
    }

    private void seedStock(Product product, BigDecimal qty) {
        InventoryBatch b = new InventoryBatch();
        b.setProduct(product);
        b.setSupplier(product.getSupplier());
        b.setBatchNumber("B-" + product.getSku());
        b.setReceivedQuantity(qty);
        b.setAvailableQuantity(qty);
        b.setReservedQuantity(BigDecimal.ZERO.setScale(3));
        b.setPurchasePrice(new BigDecimal("25.00"));
        b.setReceivedDate(LocalDate.now());
        b.setExpiryDate(LocalDate.now().plusDays(14));
        b.setBatchStatus(BatchStatus.AVAILABLE);
        batchRepository.save(b);
    }

    private Address createAddress(User user, String city, String state, String pin, boolean isDefault) {
        Address a = new Address();
        a.setUser(user);
        a.setAddressType(AddressType.BUSINESS);
        a.setRecipientName(user.getFullName());
        a.setPhoneNumber(user.getPhoneNumber());
        a.setAddressLine1("10 Market Road");
        a.setCity(city);
        a.setState(state);
        a.setPostalCode(pin);
        a.setCountry("India");
        a.setDefault(isDefault);
        return addressRepository.save(a);
    }

    private String tokenFor(User user, RoleName role) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("User-Agent", "Phase8-JUnit");
        var session = authSessionService.createSession(user, "tab-" + user.getId(), req);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
