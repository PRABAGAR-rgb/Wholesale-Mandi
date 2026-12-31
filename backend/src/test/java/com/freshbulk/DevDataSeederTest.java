package com.freshbulk;

import com.freshbulk.entity.Role;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.repository.BulkPricingRepository;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.PriceHistoryRepository;
import com.freshbulk.repository.ProductImageRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.seed.DevDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies idempotency and safety rules of {@link DevDataSeeder}.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.seed.dev-data=false",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_seed_unit;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class DevDataSeederTest {

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private SupplierProfileRepository supplierProfileRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductImageRepository productImageRepository;
    @Autowired private InventoryBatchRepository inventoryBatchRepository;
    @Autowired private InventoryMovementRepository inventoryMovementRepository;
    @Autowired private BulkPricingRepository bulkPricingRepository;
    @Autowired private PriceHistoryRepository priceHistoryRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PaymentRepository paymentRepository;

    @Test
    void devDataSeederIsIdempotentAndSeedsExpectedCountsWithoutFakeOrders() {
        for (RoleName roleName : RoleName.values()) {
            Role role = new Role();
            role.setName(roleName);
            roleRepository.saveAndFlush(role);
        }

        DevDataSeeder seeder = new DevDataSeeder(
                roleRepository,
                userRepository,
                userRoleRepository,
                supplierProfileRepository,
                categoryRepository,
                productRepository,
                productImageRepository,
                inventoryBatchRepository,
                inventoryMovementRepository,
                bulkPricingRepository,
                priceHistoryRepository
        );

        seeder.run(new DefaultApplicationArguments());
        seeder.run(new DefaultApplicationArguments());

        assertThat(categoryRepository.count()).isEqualTo(6);
        assertThat(supplierProfileRepository.count()).isEqualTo(2);
        assertThat(productRepository.count()).isEqualTo(20);
        assertThat(productImageRepository.count()).isEqualTo(20);
        assertThat(inventoryBatchRepository.count()).isEqualTo(20);
        assertThat(inventoryMovementRepository.count()).isEqualTo(20);
        assertThat(priceHistoryRepository.count()).isEqualTo(20);
        assertThat(bulkPricingRepository.count()).isGreaterThanOrEqualTo(60);

        // Supplier demo accounts must remain disabled (INACTIVE) and non-usable
        for (User u : userRepository.findAll()) {
            assertThat(u.getAccountStatus()).isEqualTo(AccountStatus.INACTIVE);
            assertThat(u.getPasswordHash()).contains("DISABLED.DEMO");
        }

        // Never seed fake orders or payments
        assertThat(orderRepository.count()).isZero();
        assertThat(paymentRepository.count()).isZero();
    }
}
