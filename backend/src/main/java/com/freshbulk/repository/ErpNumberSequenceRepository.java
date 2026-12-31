package com.freshbulk.repository;

import com.freshbulk.entity.ErpNumberSequence;
import com.freshbulk.entity.ErpNumberSequenceId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface ErpNumberSequenceRepository extends JpaRepository<ErpNumberSequence, ErpNumberSequenceId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ErpNumberSequence s WHERE s.id.seqPrefix = :prefix AND s.id.sequenceDate = :date")
    Optional<ErpNumberSequence> findForUpdate(@Param("prefix") String prefix, @Param("date") LocalDate date);
}
