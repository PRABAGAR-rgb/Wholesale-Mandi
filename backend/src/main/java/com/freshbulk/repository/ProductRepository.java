package com.freshbulk.repository;

import com.freshbulk.entity.Product;
import com.freshbulk.enums.ProductStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findBySku(String sku);

    Optional<Product> findBySlug(String slug);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("""
            SELECT p FROM Product p
            WHERE p.slug = :slug
              AND p.productStatus = com.freshbulk.enums.ProductStatus.ACTIVE
              AND p.category.isActive = true
              AND p.supplier.verificationStatus = com.freshbulk.enums.VerificationStatus.APPROVED
            """)
    Optional<Product> findPublicActiveBySlug(@Param("slug") String slug);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("""
            SELECT p FROM Product p
            WHERE p.id = :id
              AND p.productStatus = com.freshbulk.enums.ProductStatus.ACTIVE
              AND p.category.isActive = true
              AND p.supplier.verificationStatus = com.freshbulk.enums.VerificationStatus.APPROVED
            """)
    Optional<Product> findPublicActiveById(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = {"category", "supplier"})
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    List<Product> findByCategoryId(Long categoryId);

    List<Product> findBySupplierId(Long supplierId);

    @EntityGraph(attributePaths = {"category", "supplier"})
    List<Product> findByProductStatus(ProductStatus productStatus);

    List<Product> findByIsFeaturedTrue();

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("""
            SELECT p FROM Product p
            WHERE p.isFeatured = true
              AND p.productStatus = com.freshbulk.enums.ProductStatus.ACTIVE
              AND p.category.isActive = true
              AND p.supplier.verificationStatus = com.freshbulk.enums.VerificationStatus.APPROVED
            ORDER BY p.updatedAt DESC
            """)
    List<Product> findPublicFeatured(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("""
            SELECT p FROM Product p
            WHERE p.category.id = :categoryId
              AND p.id <> :excludeProductId
              AND p.productStatus = com.freshbulk.enums.ProductStatus.ACTIVE
              AND p.category.isActive = true
              AND p.supplier.verificationStatus = com.freshbulk.enums.VerificationStatus.APPROVED
            ORDER BY p.isFeatured DESC, p.name ASC
            """)
    List<Product> findPublicRelated(
            @Param("categoryId") Long categoryId,
            @Param("excludeProductId") Long excludeProductId,
            Pageable pageable
    );

    @Query("""
            SELECT p.category.id, COUNT(p)
            FROM Product p
            WHERE p.productStatus = com.freshbulk.enums.ProductStatus.ACTIVE
              AND p.category.isActive = true
              AND p.supplier.verificationStatus = com.freshbulk.enums.VerificationStatus.APPROVED
            GROUP BY p.category.id
            """)
    List<Object[]> countPublicActiveByCategory();

    Page<Product> findByNameContainingIgnoreCase(String name, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("""
            SELECT p FROM Product p
            WHERE (:categoryId IS NULL OR p.category.id = :categoryId)
              AND (:supplierId IS NULL OR p.supplier.id = :supplierId)
              AND (:status IS NULL OR p.productStatus = :status)
              AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Product> filterProducts(
            @Param("categoryId") Long categoryId,
            @Param("supplierId") Long supplierId,
            @Param("status") ProductStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"category", "supplier", "supplier.user"})
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "supplier", "supplier.user"})
    @Query("""
            SELECT p FROM Product p
            WHERE (:categoryId IS NULL OR p.category.id = :categoryId)
              AND (:supplierId IS NULL OR p.supplier.id = :supplierId)
              AND (:status IS NULL OR p.productStatus = :status)
              AND (:search IS NULL
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Product> filterManagementProducts(
            @Param("categoryId") Long categoryId,
            @Param("supplierId") Long supplierId,
            @Param("status") ProductStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    boolean existsBySlug(String slug);

    boolean existsBySku(String sku);

    long countByCategoryId(Long categoryId);

    long countBySupplierId(Long supplierId);

    long countBySupplierIdAndProductStatus(Long supplierId, ProductStatus status);

    long countByProductStatus(ProductStatus status);

    @Query("SELECT p.category.id, COUNT(p) FROM Product p GROUP BY p.category.id")
    List<Object[]> countAllByCategory();
}
