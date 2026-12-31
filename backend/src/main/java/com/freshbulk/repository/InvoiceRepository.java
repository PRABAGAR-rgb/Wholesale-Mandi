package com.freshbulk.repository;

import com.freshbulk.entity.Invoice;
import com.freshbulk.enums.DocumentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @EntityGraph(attributePaths = {"order", "customer"})
    Optional<Invoice> findById(Long id);

    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    @EntityGraph(attributePaths = {"order", "customer"})
    Optional<Invoice> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = {"order"})
    Page<Invoice> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "customer"})
    @Query("""
            SELECT i FROM Invoice i
            WHERE (:customerId IS NULL OR i.customer.id = :customerId)
              AND (:docType IS NULL OR i.documentType = :docType)
              AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
              AND (:fromDate IS NULL OR i.invoiceDate >= :fromDate)
              AND (:toDate IS NULL OR i.invoiceDate <= :toDate)
              AND (:search IS NULL OR LOWER(i.invoiceNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(i.order.orderNumber) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY i.createdAt DESC
            """)
    Page<Invoice> searchInvoices(
            @Param("customerId") Long customerId,
            @Param("docType") DocumentType docType,
            @Param("paymentStatus") String paymentStatus,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("search") String search,
            Pageable pageable
    );
}
