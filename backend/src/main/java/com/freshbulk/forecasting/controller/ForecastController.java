package com.freshbulk.forecasting.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.forecasting.dto.ForecastDtos;
import com.freshbulk.forecasting.service.DemandForecastService;
import com.freshbulk.forecasting.service.ForecastEvaluationService;
import com.freshbulk.forecasting.service.PriceForecastService;
import com.freshbulk.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/forecasts")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
@RequiredArgsConstructor
public class ForecastController {

    private final DemandForecastService demandForecastService;
    private final PriceForecastService priceForecastService;
    private final ForecastEvaluationService evaluationService;

    @GetMapping("/demand")
    @PreAuthorize("hasAuthority('PERM_VIEW_FORECASTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ForecastDtos.DemandForecastBoardDto>> getDemandForecasts(
            @RequestParam(required = false) Integer horizonDays
    ) {
        return ResponseEntity.ok(ApiResponse.ok(demandForecastService.getLatestDemandForecasts(horizonDays)));
    }

    @PostMapping("/demand/generate")
    @PreAuthorize("hasAuthority('PERM_GENERATE_FORECASTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ForecastDtos.DemandForecastBoardDto>> generateDemandForecasts(
            @RequestParam(defaultValue = "7") int horizonDays
    ) {
        Long actorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Demand forecast run completed",
                demandForecastService.generateDemandForecasts(horizonDays, actorId)));
    }

    @GetMapping("/prices")
    @PreAuthorize("hasAuthority('PERM_VIEW_FORECASTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ForecastDtos.PriceForecastBoardDto>> getPriceForecasts(
            @RequestParam(required = false) Integer horizonDays
    ) {
        return ResponseEntity.ok(ApiResponse.ok(priceForecastService.getLatestPriceForecasts(horizonDays)));
    }

    @PostMapping("/prices/generate")
    @PreAuthorize("hasAuthority('PERM_GENERATE_FORECASTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ForecastDtos.PriceForecastBoardDto>> generatePriceForecasts(
            @RequestParam(defaultValue = "7") int horizonDays
    ) {
        Long actorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Price forecast run completed",
                priceForecastService.generatePriceForecasts(horizonDays, actorId)));
    }

    @GetMapping("/accuracy")
    @PreAuthorize("hasAuthority('PERM_VIEW_FORECASTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ForecastDtos.ForecastAccuracyItemDto>>> getAccuracyMetrics() {
        return ResponseEntity.ok(ApiResponse.ok(evaluationService.getRecentEvaluationsDto()));
    }
}
