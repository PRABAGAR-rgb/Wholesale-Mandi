package com.freshbulk.repository;

import com.freshbulk.entity.CreditNote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CreditNoteRepository extends JpaRepository<CreditNote, Long> {
    @EntityGraph(attributePaths = {"invoice", "order", "customer"})
    Page<CreditNote> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"invoice", "order"})
    List<CreditNote> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
