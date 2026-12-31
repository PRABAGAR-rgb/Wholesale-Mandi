package com.freshbulk.repository;

import com.freshbulk.entity.ForecastEvaluation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ForecastEvaluationRepository extends JpaRepository<ForecastEvaluation, Long> {
    @EntityGraph(attributePaths = {"product"})
    List<ForecastEvaluation> findByForecastDomainOrderByEvaluationDateDescWapePctAsc(String forecastDomain);

    @EntityGraph(attributePaths = {"product"})
    List<ForecastEvaluation> findTop100ByOrderByEvaluationDateDescWapePctAsc();
}
