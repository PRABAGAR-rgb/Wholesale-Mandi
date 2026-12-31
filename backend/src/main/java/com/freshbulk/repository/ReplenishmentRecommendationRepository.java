package com.freshbulk.repository;

import com.freshbulk.entity.ReplenishmentRecommendation;
import com.freshbulk.enums.ReplenishmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReplenishmentRecommendationRepository extends JpaRepository<ReplenishmentRecommendation, Long> {
    Optional<ReplenishmentRecommendation> findByRecommendationCode(String recommendationCode);

    @EntityGraph(attributePaths = {"product", "preferredSupplier"})
    List<ReplenishmentRecommendation> findByStatusOrderByUrgencyLevelAscCreatedAtDesc(ReplenishmentStatus status);

    @EntityGraph(attributePaths = {"product", "preferredSupplier"})
    List<ReplenishmentRecommendation> findByProductIdAndStatusIn(Long productId, List<ReplenishmentStatus> statuses);

    @EntityGraph(attributePaths = {"product", "preferredSupplier"})
    List<ReplenishmentRecommendation> findTop100ByOrderByRecommendationDateDescCreatedAtDesc();
}
