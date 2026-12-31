package com.freshbulk.repository;

import com.freshbulk.entity.SkuSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SkuSequenceRepository extends JpaRepository<SkuSequence, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SkuSequence s WHERE s.skuPrefix = :prefix")
    Optional<SkuSequence> findByPrefixForUpdate(@Param("prefix") String prefix);
}
