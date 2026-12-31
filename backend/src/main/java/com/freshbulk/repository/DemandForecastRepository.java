package com.freshbulk.repository;

import com.freshbulk.entity.DemandForecast;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DemandForecastRepository extends JpaRepository<DemandForecast, Long> {
    Optional<DemandForecast> findByProductIdAndForecastDateAndTargetDateAndModelName(
            Long productId, LocalDate forecastDate, LocalDate targetDate, String modelName);

    @EntityGraph(attributePaths = {"product"})
    List<DemandForecast> findByForecastDateAndHorizonDaysOrderByPredictedQuantityKgDesc(
            LocalDate forecastDate, int horizonDays);

    @EntityGraph(attributePaths = {"product"})
    List<DemandForecast> findByProductIdAndTargetDateBetweenOrderByTargetDateAsc(
            Long productId, LocalDate start, LocalDate end);

    @EntityGraph(attributePaths = {"product"})
    List<DemandForecast> findTop100ByOrderByForecastDateDescTargetDateAsc();
}
