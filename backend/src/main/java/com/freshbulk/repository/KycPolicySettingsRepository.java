package com.freshbulk.repository;

import com.freshbulk.entity.KycPolicySettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KycPolicySettingsRepository extends JpaRepository<KycPolicySettings, Long> {
    Optional<KycPolicySettings> findTopByOrderByIdAsc();
}
