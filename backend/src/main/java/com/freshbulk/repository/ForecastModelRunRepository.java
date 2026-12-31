package com.freshbulk.repository;

import com.freshbulk.entity.ForecastModelRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ForecastModelRunRepository extends JpaRepository<ForecastModelRun, Long> {
    Optional<ForecastModelRun> findByRunCode(String runCode);
    List<ForecastModelRun> findTop20ByOrderByStartedAtDesc();
}
