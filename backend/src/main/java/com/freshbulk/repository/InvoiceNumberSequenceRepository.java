package com.freshbulk.repository;

import com.freshbulk.entity.InvoiceNumberSequence;
import com.freshbulk.entity.InvoiceNumberSequenceId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InvoiceNumberSequenceRepository extends JpaRepository<InvoiceNumberSequence, InvoiceNumberSequenceId> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM InvoiceNumberSequence s WHERE s.documentType = :docType AND s.financialYear = :fy")
    Optional<InvoiceNumberSequence> findForUpdate(@Param("docType") String docType, @Param("fy") String fy);
}
