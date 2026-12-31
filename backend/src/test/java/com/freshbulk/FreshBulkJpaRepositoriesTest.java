package com.freshbulk;

import com.freshbulk.entity.Address;
import com.freshbulk.entity.BulkPricing;
import com.freshbulk.entity.Cart;
import com.freshbulk.entity.CartItem;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Invoice;
import com.freshbulk.entity.Notification;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.PriceHistory;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.entity.Review;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.entity.Wishlist;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AddressType;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CartStatus;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import com.freshbulk.enums.ReviewStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CartItemRepository;
import com.freshbulk.repository.CartRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DeliveryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.InvoiceRepository;
import com.freshbulk.repository.NotificationRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.ReviewRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.repository.WishlistRepository;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JPA entity mapping, Bean Validation, constraint, optimistic locking, and Spring Data repository
 * query tests using an isolated in-memory H2 MySQL-mode database.
 * Note: Actual MySQL 8 Flyway DDL execution is validated separately in FreshBulkMySqlMigrationIT.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_unit;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class FreshBulkJpaRepositoriesTest {

    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductImageRepository productImageRepository;
    @Autowired private InventoryBatchRepository inventoryBatchRepository;
    @Autowired private InventoryMovementRepository inventoryMovementRepository;
    @Autowired private PriceHistoryRepository priceHistoryRepository;
    @Autowired private BulkPricingRepository bulkPricingRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private DeliveryRepository deliveryRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private ReviewRepository reviewRepository;
    @Autowired private WishlistRepository wishlistRepository;
    @Autowired private NotificationRepository notificationRepository;

    @Test
    void userAndRoleRepositoriesEnforceUniqueEmailNormalizationAndCompositeUserRoles() {
        User user = createUser("  Buyer.One@FreshBulk.Local  ", "+919876543210");
        assertThat(user.getEmail()).isEqualTo("buyer.one@freshbulk.local");
        assertThat(userRepository.existsByEmail("buyer.one@freshbulk.local")).isTrue();
        assertThat(userRepository.findByAccountStatus(AccountStatus.ACTIVE)).hasSize(1);

        Role customerRole = createRole(RoleName.CUSTOMER);
        userRoleRepository.saveAndFlush(new UserRole(user, customerRole));
        assertThat(userRoleRepository.existsByUserIdAndRoleName(user.getId(), RoleName.CUSTOMER)).isTrue();

        User duplicateEmail = new User();
        duplicateEmail.setFullName("Duplicate User");
        duplicateEmail.setEmail("buyer.one@freshbulk.local");
        duplicateEmail.setPhoneNumber("+919876543211");
        duplicateEmail.setPasswordHash("hashed");
        duplicateEmail.setAccountStatus(AccountStatus.PENDING);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicateEmail))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void productValidationPrecisionFilteringAndUniqueSkuWork() {
        User supplierUser = createUser("supplier@freshbulk.local", "+919876500001");
        SupplierProfile supplier = createSupplier(supplierUser, "Nashik Agro");
        Category parent = createCategory("Fresh Produce", "fresh-produce", null);
        Category child = createCategory("Fresh Vegetables", "fresh-vegetables", parent);

        Product tomato = createProduct(supplier, child, "Tomato", "tomato", "SKU-TOM-01",
                new BigDecimal("24.50"), new BigDecimal("10.000"));

        assertThat(tomato.getBasePrice()).isEqualByComparingTo("24.50");
        assertThat(tomato.getMinimumOrderQuantity()).isEqualByComparingTo("10.000");
        assertThat(categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc()).hasSize(2);

        Page<Product> filtered = productRepository.filterProducts(
                child.getId(), supplier.getId(), ProductStatus.ACTIVE, "tom", PageRequest.of(0, 10));
        assertThat(filtered.getTotalElements()).isEqualTo(1);
        assertThat(productRepository.findBySku("SKU-TOM-01")).isPresent();

        Product invalidQty = new Product();
        invalidQty.setSupplier(supplier);
        invalidQty.setCategory(child);
        invalidQty.setName("Invalid Onion");
        invalidQty.setSlug("invalid-onion");
        invalidQty.setSku("SKU-INV-01");
        invalidQty.setBaseUnit(ProductUnit.KG);
        invalidQty.setBasePrice(new BigDecimal("-5.00"));
        invalidQty.setMinimumOrderQuantity(BigDecimal.ZERO);
        invalidQty.setQuantityIncrement(BigDecimal.ONE);
        invalidQty.setQualityGrade(QualityGrade.GRADE_A);

        assertThatThrownBy(() -> productRepository.saveAndFlush(invalidQty))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void inventoryFefoOrderingSellableStockAndOptimisticLockingWork() {
        User supplierUser = createUser("inv-sup@freshbulk.local", "+919876500002");
        SupplierProfile supplier = createSupplier(supplierUser, "Mandi Farms");
        Category category = createCategory("Root Vegetables", "root-veg", null);
        Product onion = createProduct(supplier, category, "Onion", "onion", "SKU-ONI-01",
                new BigDecimal("32.00"), new BigDecimal("25.000"));

        LocalDate today = LocalDate.now();
        InventoryBatch expiringLater = createBatch(onion, "B-LATER", "100.000", "10.000", today.plusDays(10));
        InventoryBatch expiringSoon = createBatch(onion, "B-SOON", "80.000", "20.000", today.plusDays(2));
        createBatch(onion, "B-EXPIRED", "50.000", "0.000", today.minusDays(1));

        List<InventoryBatch> fefo = inventoryBatchRepository.findEligibleFefoBatches(onion.getId(), today);
        assertThat(fefo).extracting(InventoryBatch::getBatchNumber)
                .containsExactly("B-SOON", "B-LATER");

        BigDecimal sellable = inventoryBatchRepository.calculateSellableStock(onion.getId(), today);
        // (80 - 20) + (100 - 10) = 150.000 (expired batch excluded)
        assertThat(sellable).isEqualByComparingTo("150.000");

        assertThat(inventoryBatchRepository.findNearingExpiryBatches(today, today.plusDays(3)))
                .extracting(InventoryBatch::getBatchNumber).containsExactly("B-SOON");
        assertThat(inventoryBatchRepository.findExpiredBatches(today))
                .extracting(InventoryBatch::getBatchNumber).containsExactly("B-EXPIRED");

        // Optimistic locking conflict verification on stale detached batch
        Long batchId = expiringSoon.getId();
        entityManager.clear();

        InventoryBatch tx1 = inventoryBatchRepository.findById(batchId).orElseThrow();
        InventoryBatch tx2 = inventoryBatchRepository.findById(batchId).orElseThrow();
        entityManager.detach(tx2);

        tx1.setReservedQuantity(new BigDecimal("30.000"));
        inventoryBatchRepository.saveAndFlush(tx1);

        tx2.setReservedQuantity(new BigDecimal("40.000"));
        assertThatThrownBy(() -> inventoryBatchRepository.saveAndFlush(tx2))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void bulkPricingTiersAndFullEndToEndOrderLifecycleEntitiesPersist() {
        User customerUser = createUser("hotel@freshbulk.local", "+919876500003");
        User supplierUser = createUser("farmer@freshbulk.local", "+919876500004");
        User driverUser = createUser("driver@freshbulk.local", "+919876500005");

        CustomerProfile cp = new CustomerProfile();
        cp.setUser(customerUser);
        cp.setBusinessName("Grand Leaf Hotel");
        cp.setBusinessType(BusinessType.HOTEL);
        cp.setContactPerson("Arun");
        cp.setBusinessPhone("+919876500003");
        customerProfileRepository.saveAndFlush(cp);

        SupplierProfile sp = createSupplier(supplierUser, "Valley Produce");
        DeliveryPartnerProfile dpp = new DeliveryPartnerProfile();
        dpp.setUser(driverUser);
        dpp.setVehicleType("Mini Truck");
        dpp.setVehicleNumber("KA01AB1234");
        dpp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        dpp.setVerificationStatus(VerificationStatus.APPROVED);
        deliveryPartnerProfileRepository.saveAndFlush(dpp);

        Address addr = new Address();
        addr.setUser(customerUser);
        addr.setAddressType(AddressType.BUSINESS);
        addr.setRecipientName("Grand Leaf Receiving");
        addr.setPhoneNumber("+919876500003");
        addr.setAddressLine1("Plot 12, Market Yard");
        addr.setCity("Bengaluru");
        addr.setState("Karnataka");
        addr.setPostalCode("560001");
        addr.setDefault(true);
        addressRepository.saveAndFlush(addr);

        Category cat = createCategory("Fresh Staples", "fresh-staples", null);
        Product tomato = createProduct(sp, cat, "Tomato", "tomato-bulk", "SKU-TOM-BULK",
                new BigDecimal("30.00"), new BigDecimal("10.000"));

        ProductImage image = new ProductImage();
        image.setProduct(tomato);
        image.setImageUrl("/assets/products/tomato.svg");
        image.setPrimary(true);
        productImageRepository.saveAndFlush(image);

        PriceHistory ph = new PriceHistory();
        ph.setProduct(tomato);
        ph.setOldPrice(new BigDecimal("32.00"));
        ph.setNewPrice(new BigDecimal("30.00"));
        ph.setEffectiveAt(Instant.now());
        ph.setChangedBy(supplierUser);
        priceHistoryRepository.saveAndFlush(ph);

        Instant now = Instant.now();
        saveBulkTier(tomato, "10.000", "24.999", "30.00", now.minus(1, ChronoUnit.DAYS));
        saveBulkTier(tomato, "25.000", "49.999", "27.00", now.minus(1, ChronoUnit.DAYS));
        saveBulkTier(tomato, "50.000", "99.999", "24.00", now.minus(1, ChronoUnit.DAYS));
        saveBulkTier(tomato, "100.000", null, "20.00", now.minus(1, ChronoUnit.DAYS));

        List<BulkPricing> tiersFor60Kg = bulkPricingRepository.findApplicableTiers(
                tomato.getId(), new BigDecimal("60.000"), now);
        assertThat(tiersFor60Kg).hasSize(1);
        assertThat(tiersFor60Kg.get(0).getPricePerUnit()).isEqualByComparingTo("24.00");

        List<BulkPricing> tiersFor150Kg = bulkPricingRepository.findApplicableTiers(
                tomato.getId(), new BigDecimal("150.000"), now);
        assertThat(tiersFor150Kg.get(0).getPricePerUnit()).isEqualByComparingTo("20.00");

        Cart cart = new Cart();
        cart.setUser(customerUser);
        cart.setCartStatus(CartStatus.ACTIVE);
        cartRepository.saveAndFlush(cart);

        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setProduct(tomato);
        cartItem.setQuantity(new BigDecimal("60.000"));
        cartItem.setUnit(ProductUnit.KG);
        cartItem.setEstimatedUnitPrice(new BigDecimal("24.00"));
        cartItemRepository.saveAndFlush(cartItem);

        Order order = new Order();
        order.setOrderNumber("FB-2026-000001");
        order.setCustomer(customerUser);
        order.setOrderStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setSubtotal(new BigDecimal("1440.00"));
        order.setTotalAmount(new BigDecimal("1440.00"));
        order.setDeliveryAddressSnapshot("Plot 12, Market Yard, Bengaluru");
        order.setBillingAddressSnapshot("Plot 12, Market Yard, Bengaluru");
        order.setPlacedAt(now);
        orderRepository.saveAndFlush(order);

        OrderItem orderItem = new OrderItem();
        orderItem.setOrder(order);
        orderItem.setProduct(tomato);
        orderItem.setSupplier(sp);
        orderItem.setProductNameSnapshot("Tomato");
        orderItem.setSkuSnapshot("SKU-TOM-BULK");
        orderItem.setQuantity(new BigDecimal("60.000"));
        orderItem.setUnit(ProductUnit.KG);
        orderItem.setUnitPrice(new BigDecimal("24.00"));
        orderItem.setTotalPrice(new BigDecimal("1440.00"));
        orderItemRepository.saveAndFlush(orderItem);

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(OrderStatus.PENDING);
        history.setNewStatus(OrderStatus.CONFIRMED);
        history.setChangedBy(supplierUser);
        orderStatusHistoryRepository.saveAndFlush(history);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setTransactionReference("TXN-DEMO-001");
        payment.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        payment.setPaymentStatus(PaymentStatus.PAID);
        payment.setAmount(new BigDecimal("1440.00"));
        payment.setPaidAt(now);
        paymentRepository.saveAndFlush(payment);

        Delivery delivery = new Delivery();
        delivery.setOrder(order);
        delivery.setDeliveryPartner(dpp);
        delivery.setTrackingNumber("TRK-FB-0001");
        delivery.setDeliveryStatus(DeliveryStatus.ASSIGNED);
        deliveryRepository.saveAndFlush(delivery);

        Invoice invoice = new Invoice();
        invoice.setOrder(order);
        invoice.setInvoiceNumber("INV-2026-000001");
        invoice.setInvoiceDate(LocalDate.now());
        invoice.setSubtotal(new BigDecimal("1440.00"));
        invoice.setTotalAmount(new BigDecimal("1440.00"));
        invoice.setBillingDetailsSnapshot("Grand Leaf Hotel");
        invoiceRepository.saveAndFlush(invoice);

        Review review = new Review();
        review.setUser(customerUser);
        review.setProduct(tomato);
        review.setOrderItem(orderItem);
        review.setRating(5);
        review.setComment("Fresh crates delivered on time.");
        review.setReviewStatus(ReviewStatus.PUBLISHED);
        reviewRepository.saveAndFlush(review);

        Wishlist wishlist = new Wishlist();
        wishlist.setUser(customerUser);
        wishlist.setProduct(tomato);
        wishlistRepository.saveAndFlush(wishlist);

        Notification notification = new Notification();
        notification.setUser(customerUser);
        notification.setTitle("Order Confirmed");
        notification.setMessage("Order FB-2026-000001 has been confirmed.");
        notification.setNotificationType(NotificationType.ORDER_UPDATE);
        notificationRepository.saveAndFlush(notification);

        InventoryBatch batch = createBatch(tomato, "B-ORDER-01", "200.000", "60.000", LocalDate.now().plusDays(5));
        InventoryMovement movement = new InventoryMovement();
        movement.setInventoryBatch(batch);
        movement.setMovementType(InventoryMovementType.RESERVED);
        movement.setQuantity(new BigDecimal("60.000"));
        movement.setReferenceType("ORDER");
        movement.setReferenceId(order.getId());
        movement.setPerformedBy(customerUser);
        inventoryMovementRepository.saveAndFlush(movement);

        assertThat(orderRepository.findByOrderNumber("FB-2026-000001")).isPresent();
        assertThat(paymentRepository.findByTransactionReference("TXN-DEMO-001")).isPresent();
        assertThat(deliveryRepository.findByTrackingNumber("TRK-FB-0001")).isPresent();
        assertThat(invoiceRepository.findByInvoiceNumber("INV-2026-000001")).isPresent();
        assertThat(reviewRepository.existsByOrderItemId(orderItem.getId())).isTrue();
        assertThat(wishlistRepository.existsByUserIdAndProductId(customerUser.getId(), tomato.getId())).isTrue();
        assertThat(notificationRepository.countByUserIdAndIsReadFalse(customerUser.getId())).isEqualTo(1L);
        assertThat(inventoryMovementRepository.findByInventoryBatchIdOrderByCreatedAtDesc(batch.getId())).hasSize(1);
    }

    private User createUser(String email, String phone) {
        User u = new User();
        u.setFullName("Test User");
        u.setEmail(email);
        u.setPhoneNumber(phone);
        u.setPasswordHash("hashed-password");
        u.setAccountStatus(AccountStatus.ACTIVE);
        return userRepository.saveAndFlush(u);
    }

    private Role createRole(RoleName name) {
        Role r = new Role();
        r.setName(name);
        r.setDescription(name.name());
        return roleRepository.saveAndFlush(r);
    }

    private SupplierProfile createSupplier(User user, String name) {
        SupplierProfile sp = new SupplierProfile();
        sp.setUser(user);
        sp.setSupplierName(name);
        sp.setVerificationStatus(VerificationStatus.APPROVED);
        return supplierProfileRepository.saveAndFlush(sp);
    }

    private Category createCategory(String name, String slug, Category parent) {
        Category c = new Category();
        c.setName(name);
        c.setSlug(slug);
        c.setParent(parent);
        c.setActive(true);
        return categoryRepository.saveAndFlush(c);
    }

    private Product createProduct(
            SupplierProfile supplier,
            Category category,
            String name,
            String slug,
            String sku,
            BigDecimal price,
            BigDecimal moq
    ) {
        Product p = new Product();
        p.setSupplier(supplier);
        p.setCategory(category);
        p.setName(name);
        p.setSlug(slug);
        p.setSku(sku);
        p.setBaseUnit(ProductUnit.KG);
        p.setBasePrice(price);
        p.setMinimumOrderQuantity(moq);
        p.setQuantityIncrement(new BigDecimal("5.000"));
        p.setQualityGrade(QualityGrade.GRADE_A);
        p.setFeatured(true);
        p.setProductStatus(ProductStatus.ACTIVE);
        return productRepository.saveAndFlush(p);
    }

    private InventoryBatch createBatch(
            Product product,
            String batchNumber,
            String available,
            String reserved,
            LocalDate expiryDate
    ) {
        InventoryBatch b = new InventoryBatch();
        b.setProduct(product);
        b.setBatchNumber(batchNumber);
        b.setReceivedQuantity(new BigDecimal(available));
        b.setAvailableQuantity(new BigDecimal(available));
        b.setReservedQuantity(new BigDecimal(reserved));
        b.setPurchasePrice(new BigDecimal("20.00"));
        b.setReceivedDate(LocalDate.now());
        b.setExpiryDate(expiryDate);
        b.setBatchStatus(BatchStatus.AVAILABLE);
        return inventoryBatchRepository.saveAndFlush(b);
    }

    private void saveBulkTier(Product product, String min, String max, String price, Instant from) {
        BulkPricing bp = new BulkPricing();
        bp.setProduct(product);
        bp.setMinimumQuantity(new BigDecimal(min));
        bp.setMaximumQuantity(max != null ? new BigDecimal(max) : null);
        bp.setPricePerUnit(new BigDecimal(price));
        bp.setEffectiveFrom(from);
        bp.setActive(true);
        bulkPricingRepository.saveAndFlush(bp);
    }
}
