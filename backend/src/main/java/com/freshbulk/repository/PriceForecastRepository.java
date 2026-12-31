package com.freshbulk.repository;

import com.freshbulk.entity.PriceForecast;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PriceForecastRepository extends JpaRepository<PriceForecast, Long> {
    Optional<PriceForecast> findByProductIdAndForecastDateAndTargetDateAndModelName(
            Long productId, LocalDate forecastDate, LocalDate targetDate, String modelName);

    @EntityGraph(attributePaths = {"product"})
    List<PriceForecast> findByForecastDateAndHorizonDaysOrderByVolatilityPctDesc(
            LocalDate forecastDate, int horizonDays);

    @EntityGraph(attributePaths = {"product"})
    List<PriceForecast> findByProductIdOrderByTargetDateAsc(Long productId);

    @EntityGraph(attributePaths = {"product"})
    List<PriceForecast> findTop100ByOrderByForecastDateDescTargetDateAsc();
}
