package com.freshbulk;

import com.freshbulk.entity.Address;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliverySlot;
import com.freshbulk.entity.DeliveryZone;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryReservation;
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
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.ReservationStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CartItemRepository;
import com.freshbulk.repository.CartRepository;
import com.freshbulk.repository.CatalogAuditLogRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.CheckoutQuoteRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliverySlotRepository;
import com.freshbulk.repository.DeliveryZoneRepository;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.InventoryReservationItemRepository;
import com.freshbulk.repository.InventoryReservationRepository;
import com.freshbulk.repository.NotificationRepository;
import com.freshbulk.repository.OrderFulfillmentRepository;
import com.freshbulk.repository.OrderIdempotencyKeyRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderNumberSequenceRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.repository.WishlistRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import com.freshbulk.service.ReservationExpiryScheduler;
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
import java.time.LocalTime;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase6;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "app.jwt.secret=TestOnlyPhase6FreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class Phase6CartCheckoutOrderTest {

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
    @Autowired private ReservationExpiryScheduler reservationExpiryScheduler;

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
    @Autowired private DeliveryZoneRepository zoneRepository;
    @Autowired private DeliverySlotRepository slotRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private WishlistRepository wishlistRepository;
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
    @Autowired private CatalogAuditLogRepository auditLogRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SecurityAuditLogRepository securityAuditLogRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private com.freshbulk.repository.InventoryCostRecordRepository inventoryCostRecordRepository;
    @Autowired private com.freshbulk.repository.CustomerLedgerEntryRepository customerLedgerEntryRepository;
    @Autowired private com.freshbulk.repository.CustomerCreditCommitmentRepository creditCommitmentRepository;

    private User adminUser;
    private User customerUser;
    private User secondCustomerUser;
    private User supplierUserA;
    private User supplierUserB;
    private SupplierProfile supplierA;
    private SupplierProfile supplierB;
    private Product tomatoProduct;
    private Product herbProduct;
    private InventoryBatch tomatoBatch;
    private InventoryBatch herbBatch;
    private Address customerChennaiAddress;
    private Address customerUnserviceableAddress;
    private DeliveryZone chennaiZone;
    private DeliverySlot morningSlot;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        emailLogRepository.deleteAll();
        emailOutboxRepository.deleteAll();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        securityAuditLogRepository.deleteAll();
        statusHistoryRepository.deleteAll();
        paymentRepository.deleteAll();
        inventoryCostRecordRepository.deleteAll();
        customerLedgerEntryRepository.deleteAll();
        creditCommitmentRepository.deleteAll();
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
        wishlistRepository.deleteAll();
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

        adminUser = createUser("Admin User", "admin6@freshbulk.test", "+919000000010", RoleName.ADMIN);
        customerUser = createCustomer("Buyer One", "buyer1@freshbulk.test", "+919000000011", "Kovai Supermart");
        secondCustomerUser = createCustomer("Buyer Two", "buyer2@freshbulk.test", "+919000000012", "Madras Hotel");

        supplierUserA = createUser("Farmer A", "supplierA@freshbulk.test", "+919000000013", RoleName.SUPPLIER);
        supplierA = new SupplierProfile();
        supplierA.setUser(supplierUserA);
        supplierA.setSupplierName("Cauvery Greens Agro");
        supplierA.setFarmName("Thanjavur Belt");
        supplierA.setVerificationStatus(VerificationStatus.APPROVED);
        supplierA = supplierProfileRepository.save(supplierA);

        supplierUserB = createUser("Farmer B", "supplierB@freshbulk.test", "+919000000014", RoleName.SUPPLIER);
        supplierB = new SupplierProfile();
        supplierB.setUser(supplierUserB);
        supplierB.setSupplierName("Nilgiri Fresh Herbs");
        supplierB.setFarmName("Ooty Highlands");
        supplierB.setVerificationStatus(VerificationStatus.APPROVED);
        supplierB = supplierProfileRepository.save(supplierB);

        Category vegCat = new Category();
        vegCat.setName("Fresh Vegetables");
        vegCat.setSlug("fresh-vegetables");
        vegCat.setActive(true);
        vegCat = categoryRepository.save(vegCat);

        tomatoProduct = createActiveProduct(supplierA, vegCat, "Nattu Tomato", "nattu-tomato-6", "AWM-TOM-6001",
                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("10.000"), new BigDecimal("5.000"));
        BulkPricing tier50 = new BulkPricing();
        tier50.setProduct(tomatoProduct);
        tier50.setMinimumQuantity(new BigDecimal("50.000"));
        tier50.setPricePerUnit(new BigDecimal("24.00"));
        tier50.setEffectiveFrom(Instant.now().minus(1, ChronoUnit.DAYS));
        tier50.setActive(true);
        bulkPricingRepository.save(tier50);

        tomatoBatch = createBatch(tomatoProduct, "BATCH-TOM-601", new BigDecimal("120.000"));

        herbProduct = createActiveProduct(supplierB, vegCat, "Packed Coriander Box", "packed-coriander-box-6", "AWM-COR-6002",
                new BigDecimal("100.00"), new BigDecimal("5.00"), new BigDecimal("5.000"), new BigDecimal("5.000"));
        herbBatch = createBatch(herbProduct, "BATCH-COR-602", new BigDecimal("60.000"));

        customerChennaiAddress = createAddress(customerUser, "600092", "Chennai", "Tamil Nadu");
        customerUnserviceableAddress = createAddress(customerUser, "700001", "Kolkata", "West Bengal");

        chennaiZone = new DeliveryZone();
        chennaiZone.setZoneName("Chennai Koyambedu Metro");
        chennaiZone.setZoneCode("CHN-METRO");
        chennaiZone.setCity("Chennai");
        chennaiZone.setState("Tamil Nadu");
        chennaiZone.setServiceablePincodes("600092,600001");
        chennaiZone.setBaseDeliveryCharge(new BigDecimal("150.00"));
        chennaiZone.setFreeDeliveryThreshold(new BigDecimal("2000.00"));
        chennaiZone.setMinimumOrderAmount(new BigDecimal("300.00"));
        chennaiZone.setEstimatedDeliveryHours(12);
        chennaiZone.setSameDaySupported(true);
        chennaiZone.setCutoffHourIst(23);
        chennaiZone.setActive(true);
        chennaiZone = zoneRepository.save(chennaiZone);

        morningSlot = new DeliverySlot();
        morningSlot.setSlotCode("MORNING_EARLY");
        morningSlot.setLabel("Early Mandi Dispatch (05:00 - 09:00)");
        morningSlot.setStartTime(LocalTime.of(5, 0));
        morningSlot.setEndTime(LocalTime.of(9, 0));
        morningSlot.setMaxOrdersPerDay(20);
        morningSlot.setDisplayOrder(1);
        morningSlot.setActive(true);
        morningSlot = slotRepository.save(morningSlot);
    }

    @Test
    void supportsPersistentCartValidationWishlistSyncAndDynamicBulkPricing() throws Exception {
        String buyerToken = issueAccessToken(customerUser, RoleName.CUSTOMER);

        // Below MOQ should be rejected
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", tomatoProduct.getId(),
                                "quantity", 5,
                                "sellingUnit", "KG"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("minimum order quantity")));

        // Wrong increment step should be rejected
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", tomatoProduct.getId(),
                                "quantity", 13,
                                "sellingUnit", "KG"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("increments of")));

        // Add 50 kg -> triggers 24.00/kg bulk pricing tier (subtotal 1200, discount 300)
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", tomatoProduct.getId(),
                                "quantity", 50,
                                "sellingUnit", "KG"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wholesaleSubtotal").value(1200.00))
                .andExpect(jsonPath("$.data.totalDiscount").value(300.00))
                .andExpect(jsonPath("$.data.items[0].applicableUnitPrice").value(24.00));

        // Move to wishlist then move back to cart
        mockMvc.perform(post("/api/v1/cart/items/{productId}/move-to-wishlist", tomatoProduct.getId())
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(0));

        mockMvc.perform(post("/api/v1/cart/from-wishlist/{productId}", tomatoProduct.getId())
                        .header("Authorization", "Bearer " + buyerToken)
                        .param("quantity", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(1))
                .andExpect(jsonPath("$.data.wholesaleSubtotal").value(1200.00));

        // Remove item & confirm cart cleared
        mockMvc.perform(delete("/api/v1/cart")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(0));
    }

    @Test
    void enforcesServiceabilityIdempotentCodOrderPlacementAndUniqueOrderNumbers() throws Exception {
        String buyerToken = issueAccessToken(customerUser, RoleName.CUSTOMER);

        // Unserviceable PIN check returns serviceable=false
        mockMvc.perform(get("/api/v1/delivery-zones/serviceability")
                        .param("postalCode", "700001")
                        .param("subtotal", "1200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.serviceable").value(false));

        // Serviceable Chennai PIN check calculates Rs 150 delivery fee under Rs 2000 threshold
        mockMvc.perform(get("/api/v1/delivery-zones/serviceability")
                        .param("postalCode", "600092")
                        .param("subtotal", "1200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.serviceable").value(true))
                .andExpect(jsonPath("$.data.calculatedDeliveryCharge").value(150.00));

        // Add 50 kg tomato (Rs 1200) -> below Rs 2000 threshold so delivery charge = 150 -> total = 1350
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", tomatoProduct.getId(),
                                "quantity", 50
                        ))))
                .andExpect(status().isOk());

        // Unsupported payment method blocked cleanly
        mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", customerChennaiAddress.getId(),
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "UPI"
                        ))))
                .andExpect(status().isBadRequest());

        // Generate authoritative server quote
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        MvcResult quoteResult = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", customerChennaiAddress.getId(),
                                "deliveryMethod", "SCHEDULED",
                                "paymentMethod", "CASH_ON_DELIVERY",
                                "scheduledDeliveryDate", tomorrow.toString(),
                                "deliverySlotId", morningSlot.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleToPlaceOrder").value(true))
                .andExpect(jsonPath("$.data.totalAmount").value(1350.00))
                .andReturn();

        String quoteToken = objectMapper.readTree(quoteResult.getResponse().getContentAsString())
                .path("data").path("quoteToken").asText();

        String idempotencyKey = "idem-phase6-unique-1";
        Map<String, Object> orderPayload = Map.of(
                "quoteToken", quoteToken,
                "idempotencyKey", idempotencyKey,
                "addressId", customerChennaiAddress.getId(),
                "deliveryMethod", "SCHEDULED",
                "paymentMethod", "CASH_ON_DELIVERY",
                "scheduledDeliveryDate", tomorrow.toString(),
                "deliverySlotId", morningSlot.getId()
        );

        MvcResult firstOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orderStatus").value("PLACED"))
                .andExpect(jsonPath("$.data.totalAmount").value(1350.00))
                .andReturn();

        String orderNumber = objectMapper.readTree(firstOrder.getResponse().getContentAsString())
                .path("data").path("orderNumber").asText();
        assertThat(orderNumber).startsWith("AWM-");

        // Idempotent replay with identical key + payload returns exact same order without double reserving
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orderNumber").value(orderNumber));

        assertThat(orderRepository.count()).isEqualTo(1L);
        InventoryBatch afterReserve = batchRepository.findById(tomatoBatch.getId()).orElseThrow();
        assertThat(afterReserve.getReservedQuantity()).isEqualByComparingTo("50.000");
        assertThat(afterReserve.getAvailableQuantity()).isEqualByComparingTo("120.000");
        assertThat(greenMail.waitForIncomingEmail(5000, 2)).isTrue();
    }

    @Test
    void preventsConcurrentOversellingWithPessimisticBatchLocks() throws Exception {
        // Tomato batch has 120 kg; both buyers request 80 kg simultaneously -> only 1 can succeed!
        String token1 = issueAccessToken(customerUser, RoleName.CUSTOMER);
        String token2 = issueAccessToken(secondCustomerUser, RoleName.CUSTOMER);
        Address addr2 = createAddress(secondCustomerUser, "600001", "Chennai", "Tamil Nadu");

        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", tomatoProduct.getId(), "quantity", 80))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + token2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", tomatoProduct.getId(), "quantity", 80))))
                .andExpect(status().isOk());

        String qt1 = extractQuoteToken(token1, customerChennaiAddress.getId());
        String qt2 = extractQuoteToken(token2, addr2.getId());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> c1 = () -> mockMvc.perform(post("/api/v1/orders")
                            .header("Authorization", "Bearer " + token1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "quoteToken", qt1,
                                    "idempotencyKey", "concurrent-1",
                                    "addressId", customerChennaiAddress.getId(),
                                    "deliveryMethod", "STANDARD",
                                    "paymentMethod", "CASH_ON_DELIVERY"
                            ))))
                    .andReturn().getResponse().getStatus();

            Callable<Integer> c2 = () -> mockMvc.perform(post("/api/v1/orders")
                            .header("Authorization", "Bearer " + token2)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "quoteToken", qt2,
                                    "idempotencyKey", "concurrent-2",
                                    "addressId", addr2.getId(),
                                    "deliveryMethod", "STANDARD",
                                    "paymentMethod", "CASH_ON_DELIVERY"
                            ))))
                    .andReturn().getResponse().getStatus();

            List<Future<Integer>> results = pool.invokeAll(List.of(c1, c2));
            List<Integer> statuses = List.of(results.get(0).get(), results.get(1).get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 400);

            InventoryBatch finalBatch = batchRepository.findById(tomatoBatch.getId()).orElseThrow();
            assertThat(finalBatch.getReservedQuantity()).isEqualByComparingTo("80.000");
            assertThat(finalBatch.getAvailableQuantity().subtract(finalBatch.getReservedQuantity()))
                    .isEqualByComparingTo("40.000");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void managesMultiSupplierFulfillmentDispatchStockOutOnceCancellationReleaseAndReorder() throws Exception {
        String buyerToken = issueAccessToken(customerUser, RoleName.CUSTOMER);
        String supplierAToken = issueAccessToken(supplierUserA, RoleName.SUPPLIER);
        String supplierBToken = issueAccessToken(supplierUserB, RoleName.SUPPLIER);
        String adminToken = issueAccessToken(adminUser, RoleName.ADMIN);

        // Order 1: Multi-supplier (50 kg tomato from Supplier A + 10 box herb with 5% tax from Supplier B)
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", tomatoProduct.getId(), "quantity", 50))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", herbProduct.getId(), "quantity", 10))))
                .andExpect(status().isOk());

        // Self-pickup -> Rs 0 delivery charge, subtotal = 1200 + 1000 = 2200, tax = 50 (5% of 1000) -> 2250
        MvcResult quoteRes = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deliveryMethod", "SELF_PICKUP",
                                "paymentMethod", "CASH_ON_DELIVERY"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmount").value(2250.00))
                .andReturn();
        String qt = objectMapper.readTree(quoteRes.getResponse().getContentAsString()).path("data").path("quoteToken").asText();

        MvcResult orderRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quoteToken", qt,
                                "idempotencyKey", "multi-supplier-1",
                                "deliveryMethod", "SELF_PICKUP",
                                "paymentMethod", "CASH_ON_DELIVERY"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode orderNode = objectMapper.readTree(orderRes.getResponse().getContentAsString()).path("data");
        long orderId = orderNode.path("id").asLong();
        String orderNumber = orderNode.path("orderNumber").asText();
        assertThat(orderNode.path("fulfillments").size()).isEqualTo(2);

        long fulfillmentAId = -1L;
        long fulfillmentBId = -1L;
        for (JsonNode f : orderNode.path("fulfillments")) {
            if (f.path("supplierId").asLong() == supplierA.getId()) fulfillmentAId = f.path("id").asLong();
            if (f.path("supplierId").asLong() == supplierB.getId()) fulfillmentBId = f.path("id").asLong();
        }
        assertThat(fulfillmentAId).isPositive();
        assertThat(fulfillmentBId).isPositive();

        // Supplier B cannot view Supplier A's fulfillment
        mockMvc.perform(get("/api/v1/supplier/orders/{id}", fulfillmentAId)
                        .header("Authorization", "Bearer " + supplierBToken))
                .andExpect(status().isNotFound());

        // Supplier A confirms & dispatches its fulfillment -> physical tomato stock drops 120 -> 70 ONCE
        mockMvc.perform(patch("/api/v1/supplier/orders/{id}/status", fulfillmentAId)
                        .header("Authorization", "Bearer " + supplierAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/supplier/orders/{id}/status", fulfillmentAId)
                        .header("Authorization", "Bearer " + supplierAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"DISPATCHED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fulfillmentStatus").value("DISPATCHED"));

        InventoryBatch tomAfterDispatch = batchRepository.findById(tomatoBatch.getId()).orElseThrow();
        assertThat(tomAfterDispatch.getAvailableQuantity()).isEqualByComparingTo("70.000");
        assertThat(tomAfterDispatch.getReservedQuantity()).isEqualByComparingTo("0.000");
        assertThat(movementRepository.findAll().stream()
                .filter(m -> m.getProduct().getId().equals(tomatoProduct.getId())
                        && m.getMovementType() == InventoryMovementType.STOCK_OUT)
                .count()).isEqualTo(1L);

        // Supplier B dispatches its fulfillment -> parent order becomes DISPATCHED
        mockMvc.perform(patch("/api/v1/supplier/orders/{id}/status", fulfillmentBId)
                        .header("Authorization", "Bearer " + supplierBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/supplier/orders/{id}/status", fulfillmentBId)
                        .header("Authorization", "Bearer " + supplierBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"DISPATCHED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/orders/{orderNumber}", orderNumber)
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("DISPATCHED"));

        // Customer cannot cancel after dispatch
        mockMvc.perform(post("/api/v1/orders/{orderNumber}/cancel", orderNumber)
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"CUSTOMER_CHANGED_MIND\"}"))
                .andExpect(status().isBadRequest());

        // Admin marks DELIVERED & COD COLLECTED, plus views report + CSV export
        mockMvc.perform(patch("/api/v1/admin/orders/{id}/status", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"DELIVERED\",\"remarks\":\"Handed over at mandi yard\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("DELIVERED"));

        mockMvc.perform(patch("/api/v1/admin/orders/{id}/payment-status", orderId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"COLLECTED\",\"remarks\":\"Cash settled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("COLLECTED"));

        // Order 2: Placed & cancelled before dispatch -> releases reserved stock completely
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", tomatoProduct.getId(), "quantity", 20))))
                .andExpect(status().isOk());
        String qt2 = extractQuoteToken(buyerToken, customerChennaiAddress.getId());
        MvcResult order2Res = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quoteToken", qt2,
                                "idempotencyKey", "cancel-flow-2",
                                "addressId", customerChennaiAddress.getId(),
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "CASH_ON_DELIVERY"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String order2Number = objectMapper.readTree(order2Res.getResponse().getContentAsString()).path("data").path("orderNumber").asText();

        assertThat(batchRepository.findById(tomatoBatch.getId()).orElseThrow().getReservedQuantity())
                .isEqualByComparingTo("20.000");

        mockMvc.perform(post("/api/v1/orders/{orderNumber}/cancel", order2Number)
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"ORDERED_WRONG_QUANTITY\",\"remarks\":\"Need 30kg later\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("CANCELLED"));

        InventoryBatch tomAfterCancel = batchRepository.findById(tomatoBatch.getId()).orElseThrow();
        assertThat(tomAfterCancel.getReservedQuantity()).isEqualByComparingTo("0.000");
        assertThat(tomAfterCancel.getAvailableQuantity()).isEqualByComparingTo("70.000");

        // Reorder adds available items back into cart
        mockMvc.perform(post("/api/v1/orders/{orderNumber}/reorder", order2Number)
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.addedCount").value(1));

        // Admin report & CSV
        mockMvc.perform(get("/api/v1/admin/order-reports")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveredOrders").value(1))
                .andExpect(jsonPath("$.data.cancelledOrders").value(1))
                .andExpect(jsonPath("$.data.codCollectedAmount").value(2250.00));

        mockMvc.perform(get("/api/v1/admin/order-reports/export")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("OrderNumber,PlacedAtUtc")))
                .andExpect(content().string(containsString(orderNumber)));
    }

    @Test
    void expiresUnconfirmedPlacedReservationsAndReleasesStockViaScheduler() throws Exception {
        String buyerToken = issueAccessToken(customerUser, RoleName.CUSTOMER);
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", tomatoProduct.getId(), "quantity", 25))))
                .andExpect(status().isOk());

        String qt = extractQuoteToken(buyerToken, customerChennaiAddress.getId());
        MvcResult orderRes = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quoteToken", qt,
                                "idempotencyKey", "expiry-test-1",
                                "addressId", customerChennaiAddress.getId(),
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "CASH_ON_DELIVERY"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        InventoryReservation reservation = reservationRepository.findByOrderId(orderId).orElseThrow();
        reservation.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        reservationRepository.save(reservation);

        reservationExpiryScheduler.releaseExpiredOrderReservations();

        Order expiredOrder = orderRepository.findById(orderId).orElseThrow();
        assertThat(expiredOrder.getOrderStatus().name()).isEqualTo("EXPIRED");
        assertThat(reservationRepository.findByOrderId(orderId).orElseThrow().getReservationStatus())
                .isEqualTo(ReservationStatus.EXPIRED);
        assertThat(batchRepository.findById(tomatoBatch.getId()).orElseThrow().getReservedQuantity())
                .isEqualByComparingTo("0.000");
    }

    private String extractQuoteToken(String token, Long addressId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", addressId,
                                "deliveryMethod", "STANDARD",
                                "paymentMethod", "CASH_ON_DELIVERY"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("quoteToken").asText();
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
        u.setPasswordHash(passwordEncoder.encode("StrongPass@123"));
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setEmailVerified(true);
        u = userRepository.save(u);

        Role role = roleRepository.findByName(roleName).orElseThrow();
        UserRole ur = new UserRole(u, role);
        userRoleRepository.save(ur);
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

    private Product createActiveProduct(
            SupplierProfile supplier,
            Category category,
            String name,
            String slug,
            String sku,
            BigDecimal basePrice,
            BigDecimal taxRate,
            BigDecimal moq,
            BigDecimal increment
    ) {
        Product p = new Product();
        p.setSupplier(supplier);
        p.setCategory(category);
        p.setName(name);
        p.setSlug(slug);
        p.setSku(sku);
        p.setBaseUnit(ProductUnit.KG);
        p.setInventoryUnit(ProductUnit.KG);
        p.setUnitConversionFactor(new BigDecimal("1.000"));
        p.setBasePrice(basePrice);
        p.setTaxRate(taxRate);
        p.setMinimumOrderQuantity(moq);
        p.setQuantityIncrement(increment);
        p.setQualityGrade(QualityGrade.GRADE_A);
        p.setProductStatus(ProductStatus.ACTIVE);
        return productRepository.save(p);
    }

    private InventoryBatch createBatch(Product product, String batchNumber, BigDecimal qty) {
        InventoryBatch b = new InventoryBatch();
        b.setProduct(product);
        b.setSupplier(product.getSupplier());
        b.setBatchNumber(batchNumber);
        b.setReceivedQuantity(qty);
        b.setAvailableQuantity(qty);
        b.setReservedQuantity(BigDecimal.ZERO.setScale(3));
        b.setPurchasePrice(new BigDecimal("15.00"));
        b.setReceivedDate(LocalDate.now());
        b.setExpiryDate(LocalDate.now().plusDays(10));
        b.setBatchStatus(BatchStatus.AVAILABLE);
        return batchRepository.save(b);
    }

    private Address createAddress(User user, String pin, String city, String state) {
        Address a = new Address();
        a.setUser(user);
        a.setAddressType(AddressType.BUSINESS);
        a.setRecipientName(user.getFullName());
        a.setPhoneNumber(user.getPhoneNumber());
        a.setAddressLine1("Plot 42 Wholesale Yard");
        a.setCity(city);
        a.setState(state);
        a.setPostalCode(pin);
        a.setCountry("India");
        a.setDefault(true);
        return addressRepository.save(a);
    }

    private String issueAccessToken(User user, RoleName role) {
        MockHttpServletRequest mockReq = new MockHttpServletRequest();
        mockReq.setRemoteAddr("127.0.0.1");
        var session = authSessionService.createSession(user, "tab-" + user.getId(), mockReq);
        return jwtService.generateAccessToken(user.getId(), session.session().getSessionIdentifier(), Set.of(role));
    }
}
