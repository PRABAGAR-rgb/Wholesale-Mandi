package com.freshbulk.specification;

import com.freshbulk.dto.product.ProductFilterParams;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.VerificationStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Dynamic JPA Criteria specifications for filtering publicly visible wholesale vegetables.
 */
public final class ProductSpecification {

    private ProductSpecification() {
    }

    public static Specification<Product> publicCatalogue(
            ProductFilterParams filters,
            Collection<Long> resolvedCategoryIds
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            Join<Product, Category> categoryJoin = root.join("category", JoinType.INNER);
            Join<Product, SupplierProfile> supplierJoin = root.join("supplier", JoinType.INNER);

            predicates.add(cb.equal(root.get("productStatus"), ProductStatus.ACTIVE));
            predicates.add(cb.isTrue(categoryJoin.get("isActive")));
            predicates.add(cb.equal(supplierJoin.get("verificationStatus"), VerificationStatus.APPROVED));

            if (resolvedCategoryIds != null && !resolvedCategoryIds.isEmpty()) {
                predicates.add(categoryJoin.get("id").in(resolvedCategoryIds));
            } else if (filters != null && StringUtils.hasText(filters.getCategorySlug())) {
                predicates.add(cb.equal(
                        cb.lower(categoryJoin.get("slug")),
                        filters.getCategorySlug().trim().toLowerCase(Locale.ROOT)
                ));
            }

            if (filters != null) {
                if (StringUtils.hasText(filters.getQuery())) {
                    String pattern = "%" + filters.getQuery().trim().toLowerCase(Locale.ROOT) + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("name")), pattern),
                            cb.like(cb.lower(root.get("sku")), pattern),
                            cb.like(cb.lower(categoryJoin.get("name")), pattern),
                            cb.like(cb.lower(cb.coalesce(root.get("shortDescription"), "")), pattern),
                            cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern)
                    ));
                }

                if (filters.getMinPrice() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("basePrice"), filters.getMinPrice()));
                }

                if (filters.getMaxPrice() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("basePrice"), filters.getMaxPrice()));
                }

                if (filters.getQualityGrade() != null) {
                    predicates.add(cb.equal(root.get("qualityGrade"), filters.getQualityGrade()));
                }

                if (Boolean.TRUE.equals(filters.getOrganicOnly())) {
                    predicates.add(cb.isTrue(root.get("isOrganic")));
                }

                if (filters.getSupplierId() != null) {
                    predicates.add(cb.equal(supplierJoin.get("id"), filters.getSupplierId()));
                }

                if (filters.getUnit() != null) {
                    predicates.add(cb.equal(root.get("baseUnit"), filters.getUnit()));
                }

                if (filters.getMaxMinOrderQuantity() != null) {
                    predicates.add(cb.lessThanOrEqualTo(
                            root.get("minimumOrderQuantity"),
                            filters.getMaxMinOrderQuantity()
                    ));
                }

                if (Boolean.TRUE.equals(filters.getFeaturedOnly())) {
                    predicates.add(cb.isTrue(root.get("isFeatured")));
                }

                if (Boolean.TRUE.equals(filters.getAvailableOnly())) {
                    Subquery<BigDecimal> stockSubquery = query.subquery(BigDecimal.class);
                    Root<InventoryBatch> batchRoot = stockSubquery.from(InventoryBatch.class);
                    stockSubquery.select(cb.sum(cb.diff(
                            batchRoot.get("availableQuantity"),
                            batchRoot.get("reservedQuantity")
                    )));
                    stockSubquery.where(
                            cb.equal(batchRoot.get("product"), root),
                            cb.equal(batchRoot.get("batchStatus"), BatchStatus.AVAILABLE),
                            cb.or(
                                    cb.isNull(batchRoot.get("expiryDate")),
                                    cb.greaterThanOrEqualTo(batchRoot.get("expiryDate"), LocalDate.now(ZoneOffset.UTC))
                            )
                    );
                    predicates.add(cb.greaterThan(cb.coalesce(stockSubquery, BigDecimal.ZERO), BigDecimal.ZERO));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
