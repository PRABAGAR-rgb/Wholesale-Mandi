package com.freshbulk;

import com.freshbulk.enums.RoleName;
import com.freshbulk.repository.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full MySQL 8 integration test verifying Flyway V1-V11 migrations, Hibernate schema validation,
 * and live database health against the dedicated {@code freshbulk_test_db} database.
 *
 * <p>Requires {@code TEST_DB_USERNAME} and {@code TEST_DB_PASSWORD} pointing to {@code freshbulk_test_db}
 * (never {@code freshbulk_db}). Automatically skipped when Docker/test MySQL credentials are absent.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "TEST_DB_PASSWORD", matches = ".+")
class FreshBulkMySqlMigrationIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void flywayMigratesAll25TablesAndHealthEndpointReportsConnected() {
        List<String> tables = jdbcTemplate.queryForList("SHOW TABLES", String.class);
        assertThat(tables).contains(
                "users", "roles", "user_roles",
                "customer_profiles", "supplier_profiles", "delivery_partner_profiles", "addresses",
                "categories", "products", "product_images",
                "inventory_batches", "inventory_movements",
                "price_history", "bulk_pricing",
                "carts", "cart_items",
                "orders", "order_items", "order_status_history",
                "payments", "deliveries", "invoices",
                "reviews", "wishlists", "notifications",
                "flyway_schema_history"
        );

        assertThat(roleRepository.findByName(RoleName.SUPER_ADMIN)).isPresent();
        assertThat(roleRepository.findByName(RoleName.CUSTOMER)).isPresent();

        ResponseEntity<String> response = restTemplate.getForEntity("/api/v1/health", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"database\":\"CONNECTED\"");
    }
}
