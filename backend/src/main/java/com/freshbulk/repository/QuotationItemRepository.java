package com.freshbulk.repository;

import com.freshbulk.entity.QuotationItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuotationItemRepository extends JpaRepository<QuotationItem, Long> {

    @EntityGraph(attributePaths = {"product", "product.supplier"})
    List<QuotationItem> findByQuotationIdOrderByIdAsc(Long quotationId);
}
