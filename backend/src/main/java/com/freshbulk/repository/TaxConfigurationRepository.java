package com.freshbulk.repository;

import com.freshbulk.entity.TaxConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TaxConfigurationRepository extends JpaRepository<TaxConfiguration, Long> {
    Optional<TaxConfiguration> findTopByActiveTrueOrderByIdDesc();
}
