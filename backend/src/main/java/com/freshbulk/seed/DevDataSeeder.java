package com.freshbulk.seed;

import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.PriceHistory;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.entity.UserRoleId;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Optional, idempotent development-only demonstration data seeder.
 *
 * <p>Activated only under the {@code dev} profile when {@code app.seed.dev-data=true}.
 * Demonstration supplier accounts are intentionally created with {@link AccountStatus#INACTIVE}
 * and non-usable placeholder password hashes. No fake orders, payments, or revenue are seeded.
 */
@Slf4j
@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed.dev-data", havingValue = "true")
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {

    private static final String NON_USABLE_DEMO_PASSWORD_HASH =
            "$2a$12$DISABLED.DEMO.ACCOUNT.HASH.NOT.USABLE.FOR.LOGIN.0000000";

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final BulkPricingRepository bulkPricingRepository;
    private final PriceHistoryRepository priceHistoryRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("Running idempotent Phase 2 dev demonstration data seeder...");

        Role supplierRole = roleRepository.findByName(RoleName.SUPPLIER)
                .orElseThrow(() -> new IllegalStateException("SUPPLIER role must be seeded by Flyway V11"));

        Map<String, Category> categories = seedCategories();
        SupplierProfile supplierOne = seedDemoSupplier(
                "supplier1.demo@freshbulk.local",
                "Demo Supplier One",
                "+919000000101",
                "GreenField Mandi Agro (Demo)",
                "GreenField Demo Farms",
                supplierRole
        );
        SupplierProfile supplierTwo = seedDemoSupplier(
                "supplier2.demo@freshbulk.local",
                "Demo Supplier Two",
                "+919000000102",
                "HarvestHub Wholesale Produce (Demo)",
                "HarvestHub Demo Collective",
                supplierRole
        );

        seedProducts(categories, supplierOne, supplierTwo);
        log.info("Dev demonstration data seeder finished cleanly.");
    }

    private Map<String, Category> seedCategories() {
        List<CategorySpec> specs = List.of(
                new CategorySpec("fresh-vegetables", "Fresh Vegetables", "Daily staple wholesale vegetables (demo category)", 1),
                new CategorySpec("leafy-vegetables", "Leafy Vegetables", "Fresh greens and herbs packed in bunches/crates (demo category)", 2),
                new CategorySpec("root-vegetables", "Root Vegetables", "Bulk sacks of onions, potatoes, carrots, and roots (demo category)", 3),
                new CategorySpec("exotic-vegetables", "Exotic Vegetables", "Specialty produce for hotels and catering (demo category)", 4),
                new CategorySpec("organic-vegetables", "Organic Vegetables", "Organically grown demonstration lots (demo category)", 5),
                new CategorySpec("seasonal-vegetables", "Seasonal Vegetables", "Peak-harvest regional vegetables (demo category)", 6)
        );

        java.util.Map<String, Category> result = new java.util.HashMap<>();
        for (CategorySpec spec : specs) {
            Category category = categoryRepository.findBySlug(spec.slug()).orElseGet(() -> {
                Category c = new Category();
                c.setName(spec.name());
                c.setSlug(spec.slug());
                c.setDescription(spec.description());
                c.setImageUrl("/assets/categories/" + spec.slug() + ".svg");
                c.setDisplayOrder(spec.order());
                c.setActive(true);
                return categoryRepository.save(c);
            });
            result.put(spec.slug(), category);
        }
        return result;
    }

    private SupplierProfile seedDemoSupplier(
            String email,
            String fullName,
            String phone,
            String supplierName,
            String farmName,
            Role supplierRole
    ) {
        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(fullName);
            u.setEmail(email);
            u.setPhoneNumber(phone);
            u.setPasswordHash(NON_USABLE_DEMO_PASSWORD_HASH);
            u.setAccountStatus(AccountStatus.INACTIVE);
            u.setEmailVerified(false);
            u.setPhoneVerified(false);
            return userRepository.save(u);
        });

        UserRoleId roleId = new UserRoleId(user.getId(), supplierRole.getId());
        if (!userRoleRepository.existsById(roleId)) {
            userRoleRepository.save(new UserRole(user, supplierRole));
        }

        return supplierProfileRepository.findByUserId(user.getId()).orElseGet(() -> {
            SupplierProfile sp = new SupplierProfile();
            sp.setUser(user);
            sp.setSupplierName(supplierName);
            sp.setFarmName(farmName);
            sp.setDescription("Demonstration wholesale supplier profile for Phase 2 development testing.");
            sp.setVerificationStatus(VerificationStatus.APPROVED);
            sp.setRating(new BigDecimal("4.50"));
            return supplierProfileRepository.save(sp);
        });
    }

    private void seedProducts(Map<String, Category> categories, SupplierProfile s1, SupplierProfile s2) {
        List<ProductSpec> specs = List.of(
                new ProductSpec("FB-DEMO-001", "Tomato", "demo-tomato", "fresh-vegetables", s1, ProductUnit.KG, "24.00", "10.000", "5.000", QualityGrade.GRADE_A, "Nashik (Demo)", false, true),
                new ProductSpec("FB-DEMO-002", "Onion", "demo-onion", "root-vegetables", s1, ProductUnit.KG, "32.00", "25.000", "5.000", QualityGrade.GRADE_A, "Lasalgaon (Demo)", false, true),
                new ProductSpec("FB-DEMO-003", "Potato", "demo-potato", "root-vegetables", s1, ProductUnit.KG, "28.00", "25.000", "5.000", QualityGrade.GRADE_A, "Agra (Demo)", false, true),
                new ProductSpec("FB-DEMO-004", "Carrot", "demo-carrot", "root-vegetables", s2, ProductUnit.KG, "40.00", "10.000", "5.000", QualityGrade.GRADE_A, "Ooty (Demo)", false, true),
                new ProductSpec("FB-DEMO-005", "Cabbage", "demo-cabbage", "leafy-vegetables", s1, ProductUnit.KG, "20.00", "10.000", "5.000", QualityGrade.GRADE_A, "Pune (Demo)", false, true),
                new ProductSpec("FB-DEMO-006", "Cauliflower", "demo-cauliflower", "seasonal-vegetables", s2, ProductUnit.KG, "35.00", "10.000", "5.000", QualityGrade.GRADE_A, "Karnal (Demo)", false, true),
                new ProductSpec("FB-DEMO-007", "Green Chilli", "demo-green-chilli", "fresh-vegetables", s1, ProductUnit.KG, "60.00", "5.000", "1.000", QualityGrade.GRADE_A, "Guntur (Demo)", false, true),
                new ProductSpec("FB-DEMO-008", "Brinjal", "demo-brinjal", "fresh-vegetables", s2, ProductUnit.KG, "30.00", "10.000", "5.000", QualityGrade.GRADE_A, "Bengaluru (Demo)", false, true),
                new ProductSpec("FB-DEMO-009", "Beetroot", "demo-beetroot", "root-vegetables", s2, ProductUnit.KG, "38.00", "10.000", "5.000", QualityGrade.GRADE_A, "Belagavi (Demo)", false, false),
                new ProductSpec("FB-DEMO-010", "Beans", "demo-beans", "fresh-vegetables", s1, ProductUnit.KG, "55.00", "5.000", "5.000", QualityGrade.GRADE_A, "Kolar (Demo)", false, false),
                new ProductSpec("FB-DEMO-011", "Capsicum", "demo-capsicum", "exotic-vegetables", s2, ProductUnit.KG, "52.00", "5.000", "5.000", QualityGrade.GRADE_A, "Solan (Demo)", false, false),
                new ProductSpec("FB-DEMO-012", "Cucumber", "demo-cucumber", "fresh-vegetables", s1, ProductUnit.KG, "26.00", "10.000", "5.000", QualityGrade.GRADE_A, "Indore (Demo)", false, false),
                new ProductSpec("FB-DEMO-013", "Drumstick", "demo-drumstick", "seasonal-vegetables", s2, ProductUnit.KG, "65.00", "5.000", "5.000", QualityGrade.GRADE_A, "Madurai (Demo)", false, false),
                new ProductSpec("FB-DEMO-014", "Pumpkin", "demo-pumpkin", "seasonal-vegetables", s1, ProductUnit.KG, "22.00", "15.000", "5.000", QualityGrade.GRADE_B, "Jaipur (Demo)", false, false),
                new ProductSpec("FB-DEMO-015", "Radish", "demo-radish", "root-vegetables", s2, ProductUnit.KG, "24.00", "10.000", "5.000", QualityGrade.GRADE_A, "Sonipat (Demo)", false, false),
                new ProductSpec("FB-DEMO-016", "Spinach", "demo-spinach", "leafy-vegetables", s1, ProductUnit.BUNCH, "18.00", "20.000", "5.000", QualityGrade.GRADE_A, "Local Demo Farm", true, false),
                new ProductSpec("FB-DEMO-017", "Coriander", "demo-coriander", "leafy-vegetables", s2, ProductUnit.BUNCH, "15.00", "25.000", "5.000", QualityGrade.GRADE_A, "Local Demo Farm", true, false),
                new ProductSpec("FB-DEMO-018", "Mint", "demo-mint", "organic-vegetables", s1, ProductUnit.BUNCH, "14.00", "25.000", "5.000", QualityGrade.GRADE_A, "Local Demo Farm", true, false),
                new ProductSpec("FB-DEMO-019", "Ginger", "demo-ginger", "root-vegetables", s2, ProductUnit.KG, "90.00", "5.000", "1.000", QualityGrade.GRADE_A, "Wayanad (Demo)", false, false),
                new ProductSpec("FB-DEMO-020", "Garlic", "demo-garlic", "root-vegetables", s1, ProductUnit.KG, "110.00", "5.000", "1.000", QualityGrade.GRADE_A, "Mandsaur (Demo)", false, false)
        );

        Instant now = Instant.now();
        LocalDate today = LocalDate.now();

        for (ProductSpec spec : specs) {
            Product product = productRepository.findBySku(spec.sku()).orElseGet(() -> {
                Product p = new Product();
                p.setSupplier(spec.supplier());
                p.setCategory(categories.get(spec.categorySlug()));
                p.setName(spec.name());
                p.setSlug(spec.slug());
                p.setSku(spec.sku());
                p.setShortDescription("Sample demonstration wholesale listing for " + spec.name() + " (not live market pricing).");
                p.setDescription("Demonstration wholesale product entry seeded for Phase 2 development validation.");
                p.setBaseUnit(spec.unit());
                p.setBasePrice(new BigDecimal(spec.price()));
                p.setMinimumOrderQuantity(new BigDecimal(spec.moq()));
                p.setQuantityIncrement(new BigDecimal(spec.increment()));
                p.setQualityGrade(spec.grade());
                p.setOriginLocation(spec.origin());
                p.setOrganic(spec.organic());
                p.setFeatured(spec.featured());
                p.setProductStatus(ProductStatus.ACTIVE);
                return productRepository.save(p);
            });

            if (productImageRepository.findByProductIdOrderByDisplayOrderAsc(product.getId()).isEmpty()) {
                ProductImage img = new ProductImage();
                img.setProduct(product);
                img.setImageUrl("/assets/products/" + spec.slug() + ".svg");
                img.setAltText(spec.name() + " wholesale demo image");
                img.setDisplayOrder(1);
                img.setPrimary(true);
                productImageRepository.save(img);
            }

            String batchCode = "BATCH-" + spec.sku() + "-01";
            if (inventoryBatchRepository.findByProductIdAndBatchNumber(product.getId(), batchCode).isEmpty()) {
                InventoryBatch batch = new InventoryBatch();
                batch.setProduct(product);
                batch.setBatchNumber(batchCode);
                batch.setReceivedQuantity(new BigDecimal("500.000"));
                batch.setAvailableQuantity(new BigDecimal("500.000"));
                batch.setReservedQuantity(new BigDecimal("0.000"));
                batch.setDamagedQuantity(new BigDecimal("0.000"));
                batch.setPurchasePrice(product.getBasePrice().multiply(new BigDecimal("0.80")));
                batch.setHarvestDate(today.minusDays(1));
                batch.setReceivedDate(today);
                batch.setExpiryDate(today.plusDays(7));
                batch.setStorageLocation("Cold Bay A (Demo)");
                batch.setBatchStatus(BatchStatus.AVAILABLE);
                InventoryBatch savedBatch = inventoryBatchRepository.save(batch);

                InventoryMovement movement = new InventoryMovement();
                movement.setInventoryBatch(savedBatch);
                movement.setMovementType(InventoryMovementType.STOCK_IN);
                movement.setQuantity(new BigDecimal("500.000"));
                movement.setReferenceType("DEV_SEED");
                movement.setRemarks("Initial Phase 2 demonstration batch stock-in");
                inventoryMovementRepository.save(movement);
            }

            if (bulkPricingRepository.findByProductIdAndIsActiveTrueOrderByMinimumQuantityAsc(product.getId()).isEmpty()) {
                seedBulkPricingTiers(product, now);
            }

            if (priceHistoryRepository.findByProductIdOrderByEffectiveAtDesc(product.getId()).isEmpty()) {
                PriceHistory ph = new PriceHistory();
                ph.setProduct(product);
                ph.setOldPrice(product.getBasePrice().add(new BigDecimal("2.00")));
                ph.setNewPrice(product.getBasePrice());
                ph.setEffectiveAt(now.minus(1, ChronoUnit.DAYS));
                ph.setReason("Phase 2 demonstration initial baseline rate");
                priceHistoryRepository.save(ph);
            }
        }
    }

    private void seedBulkPricingTiers(Product product, Instant effectiveFrom) {
        if ("FB-DEMO-001".equals(product.getSku())) {
            // Exact Tomato demonstration pricing tiers from specification
            saveTier(product, "10.000", "24.999", "30.00", effectiveFrom);
            saveTier(product, "25.000", "49.999", "27.00", effectiveFrom);
            saveTier(product, "50.000", "99.999", "24.00", effectiveFrom);
            saveTier(product, "100.000", null, "20.00", effectiveFrom);
            return;
        }

        BigDecimal base = product.getBasePrice();
        BigDecimal min = product.getMinimumOrderQuantity();
        BigDecimal midMin = min.multiply(new BigDecimal("2.5")).setScale(3, java.math.RoundingMode.HALF_UP);
        BigDecimal highMin = min.multiply(new BigDecimal("5.0")).setScale(3, java.math.RoundingMode.HALF_UP);

        saveTier(product, min.toPlainString(), midMin.subtract(new BigDecimal("0.001")).toPlainString(),
                base.toPlainString(), effectiveFrom);
        saveTier(product, midMin.toPlainString(), highMin.subtract(new BigDecimal("0.001")).toPlainString(),
                base.multiply(new BigDecimal("0.92")).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), effectiveFrom);
        saveTier(product, highMin.toPlainString(), null,
                base.multiply(new BigDecimal("0.85")).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), effectiveFrom);
    }

    private void saveTier(Product product, String minQty, String maxQty, String price, Instant effectiveFrom) {
        BulkPricing tier = new BulkPricing();
        tier.setProduct(product);
        tier.setMinimumQuantity(new BigDecimal(minQty));
        tier.setMaximumQuantity(maxQty != null ? new BigDecimal(maxQty) : null);
        tier.setPricePerUnit(new BigDecimal(price));
        tier.setEffectiveFrom(effectiveFrom);
        tier.setActive(true);
        bulkPricingRepository.save(tier);
    }

    private record CategorySpec(String slug, String name, String description, int order) {}

    private record ProductSpec(
            String sku,
            String name,
            String slug,
            String categorySlug,
            SupplierProfile supplier,
            ProductUnit unit,
            String price,
            String moq,
            String increment,
            QualityGrade grade,
            String origin,
            boolean organic,
            boolean featured
    ) {}
}
