package com.freshbulk;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit verification of Flyway migration file presence, ordering, table coverage, and safety rules.
 */
class FlywaySqlMigrationsSyntaxTest {

    private static final List<String> MIGRATION_FILES = List.of(
            "db/migration/V1__create_users_and_roles.sql",
            "db/migration/V2__create_business_profiles.sql",
            "db/migration/V3__create_categories_and_products.sql",
            "db/migration/V4__create_inventory_tables.sql",
            "db/migration/V5__create_pricing_tables.sql",
            "db/migration/V6__create_cart_tables.sql",
            "db/migration/V7__create_order_tables.sql",
            "db/migration/V8__create_payment_delivery_invoice_tables.sql",
            "db/migration/V9__create_review_wishlist_notification_tables.sql",
            "db/migration/V10__create_additional_indexes.sql",
            "db/migration/V11__seed_reference_data.sql",
            "db/migration/V12__create_auth_and_security_tables.sql",
            "db/migration/V13__add_auth_lifecycle_columns.sql",
            "db/migration/V14__create_auth_sessions_and_permissions.sql",
            "db/migration/V15__create_email_service_tables.sql",
            "db/migration/V16__phase5_product_and_inventory_architecture.sql",
            "db/migration/V17__phase6_cart_checkout_and_order_management.sql",
            "db/migration/V18__add_email_verified_at_and_repair_records.sql",
            "db/migration/V19__phase7_erp_business_management.sql",
            "db/migration/V20__phase8_payments_gst_invoices_delivery.sql",
            "db/migration/V21__phase9_analytics_forecasting_bi.sql",
            "db/migration/V22__phase10_production_hardening_and_indexes.sql",
            "db/migration/V23__delivery_partner_kyc_and_profile_photos.sql"
    );

    private static final List<String> EXPECTED_TABLES = List.of(
            "users", "roles", "user_roles",
            "customer_profiles", "supplier_profiles", "delivery_partner_profiles", "addresses",
            "categories", "products", "product_images",
            "inventory_batches", "inventory_movements",
            "price_history", "bulk_pricing",
            "carts", "cart_items",
            "orders", "order_items", "order_status_history",
            "payments", "deliveries", "invoices",
            "reviews", "wishlists", "notifications",
            "refresh_tokens", "password_reset_tokens", "email_verification_tokens",
            "security_audit_logs", "auth_rate_limits",
            "auth_sessions", "permissions", "role_permissions",
            "email_outbox", "email_logs", "notification_preferences",
            "product_approvals", "inventory_alerts", "wastage_records",
            "catalog_audit_logs", "sku_sequences",
            "delivery_zones", "delivery_slots", "checkout_quotes",
            "order_fulfillments", "inventory_reservations", "inventory_reservation_items",
            "order_idempotency_keys", "order_number_sequences",
            "erp_number_sequences", "business_settings", "purchase_orders", "purchase_order_items",
            "purchase_order_history", "goods_receipts", "goods_receipt_items",
            "quotation_requests", "quotation_items", "quotation_versions",
            "customer_credit_accounts", "customer_credit_commitments",
            "business_payments", "payment_allocations",
            "customer_ledger_entries", "supplier_ledger_entries",
            "expense_categories", "business_expenses", "inventory_cost_records",
            "customer_returns", "customer_return_items",
            "purchase_returns", "purchase_return_items",
            "erp_audit_logs", "payment_due_reminders",
            "payment_attempts", "payment_webhook_events", "payment_reconciliation_records",
            "refunds", "refund_history",
            "tax_configurations", "product_tax_rates",
            "invoice_items", "invoice_number_sequences", "credit_notes",
            "delivery_assignments", "delivery_status_history", "delivery_location_updates",
            "delivery_otps", "delivery_proofs",
            "cod_collections", "cod_settlements", "cod_settlement_allocations",
            "analytics_daily_sales", "analytics_daily_inventory", "analytics_daily_financials",
            "analytics_customer_metrics", "analytics_supplier_metrics", "analytics_delivery_metrics",
            "forecast_model_runs", "demand_forecasts", "price_forecasts", "forecast_evaluations",
            "replenishment_recommendations", "inventory_risk_records", "customer_segments",
            "supplier_performance_scores", "business_anomalies", "smart_alerts",
            "report_templates", "report_schedules", "report_generation_jobs",
            "report_execution_history", "analytics_job_history",
            "mfa_recovery_codes", "privacy_requests",
            "user_profile_photos", "delivery_partner_kyc", "delivery_partner_documents",
            "document_verification_history", "driving_licence_details",
            "vehicle_insurance_details", "kyc_policy_settings", "kyc_reminder_logs"
    );

    @Test
    void allElevenFlywayMigrationsExistAndContainNoDestructiveStatements() throws IOException {
        StringBuilder combinedDdl = new StringBuilder();

        for (String path : MIGRATION_FILES) {
            ClassPathResource resource = new ClassPathResource(path);
            assertThat(resource.exists()).as("Migration file missing: %s", path).isTrue();
            String sql = resource.getContentAsString(StandardCharsets.UTF_8);
            assertThat(sql).isNotBlank();
            assertThat(sql.toUpperCase()).doesNotContain("DROP DATABASE", "DROP TABLE", "TRUNCATE TABLE");
            combinedDdl.append('\n').append(sql);
        }

        String fullSql = combinedDdl.toString();
        for (String table : EXPECTED_TABLES) {
            assertThat(fullSql)
                    .as("Expected CREATE TABLE %s", table)
                    .containsIgnoringCase("CREATE TABLE " + table + " (");
        }
    }

    @Test
    void referenceSeedMigrationIncludesAllFiveRequiredRolesOnly() throws IOException {
        ClassPathResource v11 = new ClassPathResource("db/migration/V11__seed_reference_data.sql");
        String sql = v11.getContentAsString(StandardCharsets.UTF_8);

        assertThat(sql).contains("'SUPER_ADMIN'", "'ADMIN'", "'CUSTOMER'", "'SUPPLIER'", "'DELIVERY_PARTNER'");
        assertThat(sql).doesNotContainIgnoringCase("INSERT INTO orders");
        assertThat(sql).doesNotContainIgnoringCase("INSERT INTO payments");
    }
}
