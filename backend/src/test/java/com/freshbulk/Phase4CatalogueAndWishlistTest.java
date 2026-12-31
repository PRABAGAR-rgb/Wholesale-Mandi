package com.freshbulk;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.PriceHistory;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AuthSessionRepository;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SecurityAuditLogRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.repository.WishlistRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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
        "spring.datasource.url=jdbc:h2:mem:freshbulk_phase4_catalogue;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.jwt.secret=TestOnlyPhase4FreshBulkJwtSecretKeyAtLeast32BytesLong!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api",
        "app.jwt.access-expiration-seconds=900",
        "app.jwt.refresh-expiration-seconds=604800"
})
class Phase4CatalogueAndWishlistTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private SecurityAuditLogRepository securityAuditLogRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductImageRepository productImageRepository;
    @Autowired private InventoryBatchRepository inventoryBatchRepository;
    @Autowired private BulkPricingRepository bulkPricingRepository;
    @Autowired private PriceHistoryRepository priceHistoryRepository;
    @Autowired private WishlistRepository wishlistRepository;

    private Category rootCategory;
    private Category inactiveCategory;
    private Product tomato;
    private Product onion;
    private Product organicSpinach;
    private Product draftSecretProduct;
    private Product pendingSupplierProduct;
    private User customerUser;
    private User otherCustomerUser;
    private User supplierUser;
    private String customerToken;
    private String otherCustomerToken;
    private String supplierToken;

    @BeforeEach
    void setUp() {
        wishlistRepository.deleteAll();
        priceHistoryRepository.deleteAll();
        bulkPricingRepository.deleteAll();
        inventoryBatchRepository.deleteAll();
        productImageRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        supplierProfileRepository.deleteAll();
        userRoleRepository.deleteAll();
        securityAuditLogRepository.deleteAll();
        authSessionRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();

        Role customerRole = createRole(RoleName.CUSTOMER, "Wholesale Customer");
        Role supplierRole = createRole(RoleName.SUPPLIER, "Wholesale Supplier");

        customerUser = createUser("Buyer One", "buyer1@freshbulk.test", "+919800000001", customerRole);
        otherCustomerUser = createUser("Buyer Two", "buyer2@freshbulk.test", "+919800000002", customerRole);
        supplierUser = createUser("Approved Supplier", "approved.supplier@freshbulk.test", "+919800000003", supplierRole);
        User pendingSupUser = createUser("Pending Supplier", "pending.supplier@freshbulk.test", "+919800000004", supplierRole);

        SupplierProfile approvedSupplier = new SupplierProfile();
        approvedSupplier.setUser(supplierUser);
        approvedSupplier.setSupplierName("Green Valley Wholesale");
        approvedSupplier.setFarmName("Nashik Agro Farm");
        approvedSupplier.setGstNumber("27AABCG1234F1Z5");
        approvedSupplier.setVerificationStatus(VerificationStatus.APPROVED);
        approvedSupplier = supplierProfileRepository.save(approvedSupplier);

        SupplierProfile pendingSupplier = new SupplierProfile();
        pendingSupplier.setUser(pendingSupUser);
        pendingSupplier.setSupplierName("Hidden Pending Farm");
        pendingSupplier.setVerificationStatus(VerificationStatus.PENDING);
        pendingSupplier = supplierProfileRepository.save(pendingSupplier);

        rootCategory = createCategory("Root Vegetables", "root-vegetables", 1, true);
        Category leafyCategory = createCategory("Leafy Vegetables", "leafy-vegetables", 2, true);
        inactiveCategory = createCategory("Hidden Category", "hidden-category", 3, false);

        tomato = createProduct(
                approvedSupplier, rootCategory, "Fresh Red Tomato", "fresh-red-tomato", "FB-TOM-01",
                ProductUnit.KG, "30.00", "10.000", "5.000", QualityGrade.GRADE_A, false, true, ProductStatus.ACTIVE
        );
        onion = createProduct(
                approvedSupplier, rootCategory, "Red Nasik Onion", "red-nasik-onion", "FB-ONI-02",
                ProductUnit.BAG, "850.00", "2.000", "1.000", QualityGrade.GRADE_A, false, false, ProductStatus.ACTIVE
        );
        organicSpinach = createProduct(
                approvedSupplier, leafyCategory, "Organic Palak Spinach", "organic-palak-spinach", "FB-SPN-03",
                ProductUnit.BUNCH, "18.00", "20.000", "5.000", QualityGrade.GRADE_B, true, true, ProductStatus.ACTIVE
        );
        draftSecretProduct = createProduct(
                approvedSupplier, rootCategory, "Draft Secret Veg", "draft-secret-veg", "FB-DRF-04",
                ProductUnit.KG, "50.00", "10.000", "1.000", QualityGrade.GRADE_A, false, false, ProductStatus.DRAFT
        );
        pendingSupplierProduct = createProduct(
                pendingSupplier, rootCategory, "Unapproved Supplier Potato", "unapproved-potato", "FB-UNP-05",
                ProductUnit.KG, "25.00", "10.000", "5.000", QualityGrade.GRADE_A, false, true, ProductStatus.ACTIVE
        );
        createProduct(
                approvedSupplier, inactiveCategory, "Inactive Category Carrot", "inactive-cat-carrot", "FB-INA-06",
                ProductUnit.KG, "40.00", "10.000", "5.000", QualityGrade.GRADE_A, false, false, ProductStatus.ACTIVE
        );

        createImage(tomato, "/assets/products/demo-tomato.svg", "Fresh tomato", 0, true);
        createImage(onion, "/assets/products/demo-onion.svg", "Nasik onion", 0, true);

        // Tomato: 120 kg valid sellable stock (150 avail - 30 reserved) + 50 kg expired batch ignored
        createBatch(tomato, "TOM-B1", "150.000", "30.000", LocalDate.now().plusDays(5));
        createBatch(tomato, "TOM-EXP", "50.000", "0.000", LocalDate.now().minusDays(2));
        // Onion: 0 stock
        createBatch(onion, "ONI-B1", "10.000", "10.000", LocalDate.now().plusDays(10));

        // Active tiers for tomato + expired tier
        createBulkTier(tomato, "25.000", "49.999", "27.00", Instant.now().minus(1, ChronoUnit.DAYS), null, true);
        createBulkTier(tomato, "50.000", null, "24.00", Instant.now().minus(1, ChronoUnit.DAYS), null, true);
        createBulkTier(tomato, "10.000", "24.999", "19.00", Instant.now().minus(10, ChronoUnit.DAYS), Instant.now().minus(2, ChronoUnit.DAYS), true);

        // Price history for tomato
        createPriceHistory(tomato, "26.00", "30.00", Instant.now().minus(3, ChronoUnit.DAYS), "Seasonal mandi supply tightening");

        customerToken = issueTestToken(customerUser, Set.of(RoleName.CUSTOMER));
        otherCustomerToken = issueTestToken(otherCustomerUser, Set.of(RoleName.CUSTOMER));
        supplierToken = issueTestToken(supplierUser, Set.of(RoleName.SUPPLIER));
    }

    private String issueTestToken(User user, Set<RoleName> roles) {
        var created = authSessionService.createSession(user, null, null);
        return jwtService.generateAccessToken(user.getId(), created.session().getSessionIdentifier(), roles);
    }

    @Test
    void categoriesAndProductsExposeOnlyPublicActiveCatalogueWithoutSupplierPii() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[*].slug", hasItem("root-vegetables")))
                .andExpect(jsonPath("$.data[*].slug", hasItem("leafy-vegetables")))
                .andExpect(jsonPath("$.data[*].slug", not(hasItem("hidden-category"))));

        mockMvc.perform(get("/api/v1/categories/hidden-category"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].slug", hasItem("fresh-red-tomato")))
                .andExpect(jsonPath("$.data.content[*].slug", not(hasItem("draft-secret-veg"))))
                .andExpect(jsonPath("$.data.content[*].slug", not(hasItem("unapproved-potato"))))
                .andExpect(jsonPath("$.data.content[*].slug", not(hasItem("inactive-cat-carrot"))))
                .andExpect(jsonPath("$.data.content[0].gstNumber").doesNotExist());
    }

    @Test
    void productFilteringSortingDetailsRelatedAndSearchSuggestionsWork() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("category", "root-vegetables")
                        .param("availableOnly", "true")
                        .param("sort", "price,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].slug").value("fresh-red-tomato"))
                .andExpect(jsonPath("$.data.content[0].availableStock").value(120.0));

        // Invalid sort expression must be rejected
        mockMvc.perform(get("/api/v1/products").param("sort", "basePrice;DROP TABLE products"))
                .andExpect(status().isBadRequest());

        // Product details returns only active bulk tiers & public info
        mockMvc.perform(get("/api/v1/products/fresh-red-tomato"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Fresh Red Tomato"))
                .andExpect(jsonPath("$.data.availableStock").value(120.0))
                .andExpect(jsonPath("$.data.bulkPricingTiers", hasSize(2)))
                .andExpect(jsonPath("$.data.bulkPricingTiers[0].pricePerUnit").value(27.0));

        // Hidden draft or unapproved products return 404 by slug
        mockMvc.perform(get("/api/v1/products/draft-secret-veg"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/unapproved-potato"))
                .andExpect(status().isNotFound());

        // Related products returns red-nasik-onion (same category, excluding tomato)
        mockMvc.perform(get("/api/v1/products/fresh-red-tomato/related"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].slug", hasItem("red-nasik-onion")))
                .andExpect(jsonPath("$.data[*].slug", not(hasItem("fresh-red-tomato"))));

        // Search suggestions
        mockMvc.perform(get("/api/v1/search/suggestions").param("q", "palak"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.products[0].slug").value("organic-palak-spinach"));
    }

    @Test
    void marketPricesAndPriceHistoryReturnCatalogueRatesWithoutFabricatedRows() throws Exception {
        mockMvc.perform(get("/api/v1/prices/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[?(@.slug=='fresh-red-tomato')].trend", hasItem("UP")))
                .andExpect(jsonPath("$.data[?(@.slug=='fresh-red-tomato')].demonstrationData", hasItem(true)));

        mockMvc.perform(get("/api/v1/products/fresh-red-tomato/price-history").param("days", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].newPrice").value(30.0));

        mockMvc.perform(get("/api/v1/products/organic-palak-spinach/price-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void wishlistEnforcesCustomerRbacOwnershipAndDuplicatePrevention() throws Exception {
        // Unauthenticated denied
        mockMvc.perform(get("/api/v1/wishlist"))
                .andExpect(status().isUnauthorized());

        // Supplier denied
        mockMvc.perform(get("/api/v1/wishlist")
                        .header("Authorization", "Bearer " + supplierToken))
                .andExpect(status().isForbidden());

        // Customer adds tomato
        String body = objectMapper.writeValueAsString(Map.of("productId", tomato.getId()));
        mockMvc.perform(post("/api/v1/wishlist/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("fresh-red-tomato"));

        // Duplicate wishlist addition returns 409 Conflict
        mockMvc.perform(post("/api/v1/wishlist/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        // Count check
        mockMvc.perform(get("/api/v1/wishlist/count")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        // Another customer cannot remove buyer1's wishlist item
        mockMvc.perform(delete("/api/v1/wishlist/items/" + tomato.getId())
                        .header("Authorization", "Bearer " + otherCustomerToken))
                .andExpect(status().isNotFound());

        // Customer removes own wishlist item
        mockMvc.perform(delete("/api/v1/wishlist/items/" + tomato.getId())
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        MvcResult emptyCheck = mockMvc.perform(get("/api/v1/wishlist/count")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode countNode = objectMapper.readTree(emptyCheck.getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(countNode.at("/data/count").asLong()).isZero();
    }

    private Role createRole(RoleName name, String description) {
        Role role = new Role();
        role.setName(name);
        role.setDescription(description);
        return roleRepository.save(role);
    }

    private User createUser(String fullName, String email, String phone, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhoneNumber(phone);
        user.setPasswordHash(passwordEncoder.encode("StrongTestPassphrase#2026"));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        user = userRepository.save(user);

        UserRole userRole = new UserRole(user, role);
        userRoleRepository.save(userRole);
        return user;
    }

    private Category createCategory(String name, String slug, int order, boolean active) {
        Category cat = new Category();
        cat.setName(name);
        cat.setSlug(slug);
        cat.setDescription(name + " description");
        cat.setImageUrl("/assets/categories/" + slug + ".svg");
        cat.setDisplayOrder(order);
        cat.setActive(active);
        return categoryRepository.save(cat);
    }

    private Product createProduct(
            SupplierProfile supplier,
            Category category,
            String name,
            String slug,
            String sku,
            ProductUnit unit,
            String price,
            String minQty,
            String incQty,
            QualityGrade grade,
            boolean organic,
            boolean featured,
            ProductStatus status
    ) {
        Product product = new Product();
        product.setSupplier(supplier);
        product.setCategory(category);
        product.setName(name);
        product.setSlug(slug);
        product.setSku(sku);
        product.setShortDescription(name + " short description");
        product.setDescription(name + " detailed wholesale description");
        product.setBaseUnit(unit);
        product.setBasePrice(new BigDecimal(price));
        product.setMinimumOrderQuantity(new BigDecimal(minQty));
        product.setQuantityIncrement(new BigDecimal(incQty));
        product.setQualityGrade(grade);
        product.setOriginLocation("Nashik, Maharashtra");
        product.setOrganic(organic);
        product.setFeatured(featured);
        product.setProductStatus(status);
        return productRepository.save(product);
    }

    private void createImage(Product product, String url, String alt, int order, boolean primary) {
        ProductImage img = new ProductImage();
        img.setProduct(product);
        img.setImageUrl(url);
        img.setAltText(alt);
        img.setDisplayOrder(order);
        img.setPrimary(primary);
        productImageRepository.save(img);
    }

    private void createBatch(Product product, String batchNo, String available, String reserved, LocalDate expiry) {
        InventoryBatch batch = new InventoryBatch();
        batch.setProduct(product);
        batch.setBatchNumber(batchNo);
        batch.setReceivedQuantity(new BigDecimal(available));
        batch.setAvailableQuantity(new BigDecimal(available));
        batch.setReservedQuantity(new BigDecimal(reserved));
        batch.setDamagedQuantity(BigDecimal.ZERO);
        batch.setPurchasePrice(product.getBasePrice().multiply(new BigDecimal("0.80")));
        batch.setReceivedDate(LocalDate.now().minusDays(1));
        batch.setExpiryDate(expiry);
        batch.setBatchStatus(BatchStatus.AVAILABLE);
        inventoryBatchRepository.save(batch);
    }

    private void createBulkTier(
            Product product,
            String minQty,
            String maxQty,
            String price,
            Instant effectiveFrom,
            Instant effectiveUntil,
            boolean active
    ) {
        BulkPricing tier = new BulkPricing();
        tier.setProduct(product);
        tier.setMinimumQuantity(new BigDecimal(minQty));
        tier.setMaximumQuantity(maxQty != null ? new BigDecimal(maxQty) : null);
        tier.setPricePerUnit(new BigDecimal(price));
        tier.setEffectiveFrom(effectiveFrom);
        tier.setEffectiveUntil(effectiveUntil);
        tier.setActive(active);
        bulkPricingRepository.save(tier);
    }

    private void createPriceHistory(Product product, String oldPrice, String newPrice, Instant effectiveAt, String reason) {
        PriceHistory ph = new PriceHistory();
        ph.setProduct(product);
        ph.setOldPrice(new BigDecimal(oldPrice));
        ph.setNewPrice(new BigDecimal(newPrice));
        ph.setEffectiveAt(effectiveAt);
        ph.setReason(reason);
        priceHistoryRepository.save(ph);
    }
}
