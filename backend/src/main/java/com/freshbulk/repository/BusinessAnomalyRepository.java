package com.freshbulk.repository;

import com.freshbulk.entity.BusinessAnomaly;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessAnomalyRepository extends JpaRepository<BusinessAnomaly, Long> {
    Optional<BusinessAnomaly> findByAnomalyCode(String anomalyCode);
    List<BusinessAnomaly> findTop100ByOrderByDetectedAtDesc();
}
