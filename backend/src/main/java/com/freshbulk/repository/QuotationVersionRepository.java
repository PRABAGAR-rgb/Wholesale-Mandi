package com.freshbulk.repository;

import com.freshbulk.entity.QuotationVersion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuotationVersionRepository extends JpaRepository<QuotationVersion, Long> {

    @EntityGraph(attributePaths = {"createdBy"})
    List<QuotationVersion> findByQuotationIdOrderByVersionNumberDesc(Long quotationId);
}
