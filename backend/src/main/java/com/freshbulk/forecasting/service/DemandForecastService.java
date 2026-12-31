package com.freshbulk.forecasting.service;

import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.*;
import com.freshbulk.enums.ForecastDataQuality;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.forecasting.dto.ForecastDtos;
import com.freshbulk.forecasting.model.ForecastModel;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DemandForecastService {

    private static final String INSUFFICIENT_MSG = "Insufficient historical data for a reliable forecast.";

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InventoryBatchRepository batchRepository;
    private final DemandForecastRepository forecastRepository;
    private final ForecastModelRunRepository runRepository;
    private final ForecastEvaluationService evaluationService;
    private final List<ForecastModel> models;
    private final AnalyticsProperties analyticsProperties;
    private final BusinessSettingsService settingsService;

    @Transactional
    public ForecastDtos.DemandForecastBoardDto generateDemandForecasts(int horizonDays, Long triggeredBy) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        int horizon = Math.min(Math.max(1, horizonDays), analyticsProperties.getForecastMaxHorizonDays());
        int lookbackDays = 60;
        LocalDate historyStart = today.minusDays(lookbackDays);

        ForecastModelRun run = runRepository.save(ForecastModelRun.builder()
                .runCode("DFR-" + today + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .forecastDomain("DEMAND")
                .horizonDays(horizon)
                .modelsEvaluated(models.size())
                .status("RUNNING")
                .triggeredBy(triggeredBy)
                .startedAt(Instant.now())
                .build());

        Instant fromTs = historyStart.atStartOfDay(zone).toInstant();
        Instant toTs = today.atStartOfDay(zone).toInstant();
        Map<Long, Map<LocalDate, Double>> productDailyKg = new HashMap<>();

        for (Order o : orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs)) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) continue;
            LocalDate orderDate = o.getPlacedAt().atZone(zone).toLocalDate();
            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                if (item.getProduct() == null) continue;
                double kg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), item.getProduct()).doubleValue();
                productDailyKg.computeIfAbsent(item.getProduct().getId(), k -> new HashMap<>())
                        .merge(orderDate, kg, Double::sum);
            }
        }

        List<Product> products = productRepository.findByProductStatus(ProductStatus.ACTIVE);
        int insufficientCount = 0;
        List<ForecastDtos.DemandForecastItemDto> items = new ArrayList<>();
        int minHistDays = analyticsProperties.getForecastMinHistoryDays();

        for (Product p : products) {
            Map<LocalDate, Double> dailyMap = productDailyKg.getOrDefault(p.getId(), Collections.emptyMap());
            int nonZeroDays = dailyMap.size();

            if (nonZeroDays < minHistDays) {
                insufficientCount++;
                LocalDate targetDate = today.plusDays(horizon);
                DemandForecast df = upsertDemandForecast(p, today, targetDate, horizon, "INSUFFICIENT_HISTORY");
                df.setRun(run);
                df.setPredictedQuantityKg(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
                df.setLowerBoundQtyKg(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
                df.setUpperBoundQtyKg(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
                df.setHistoricalDaysUsed(nonZeroDays);
                df.setStockoutDaysAdjusted(0);
                df.setDataQuality(ForecastDataQuality.INSUFFICIENT_DATA);
                df.setConfidenceScore(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                df.setStatusMessage(INSUFFICIENT_MSG);
                forecastRepository.save(df);
                items.add(toDto(df));
                continue;
            }

            List<LocalDate> dates = new ArrayList<>();
            LocalDate firstObserved = dailyMap.keySet().stream().min(LocalDate::compareTo).orElse(historyStart);
            LocalDate cursor = firstObserved;
            while (cursor.isBefore(today)) {
                dates.add(cursor);
                cursor = cursor.plusDays(1);
            }

            double[] rawSeries = new double[dates.size()];
            double meanNonZero = dailyMap.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            BigDecimal currentSellable = batchRepository.calculateSellableStock(p.getId(), today);
            int stockoutAdjusted = 0;

            for (int i = 0; i < dates.size(); i++) {
                double qty = dailyMap.getOrDefault(dates.get(i), 0.0);
                if (qty == 0.0 && currentSellable != null && currentSellable.compareTo(BigDecimal.ZERO) == 0 && i >= dates.size() - 3) {
                    rawSeries[i] = meanNonZero * 0.75;
                    stockoutAdjusted++;
                } else {
                    rawSeries[i] = qty;
                }
            }

            var best = evaluationService.evaluateAndSelectBest(p, rawSeries, run, today, "DEMAND");
            ForecastModel chosenModel = models.stream()
                    .filter(m -> m.name().equals(best.modelName()))
                    .findFirst()
                    .orElse(models.get(0));

            double[] preds = chosenModel.forecast(rawSeries, horizon);
            double rmseMargin = Math.max(best.rmse(), meanNonZero * 0.15);
            BigDecimal confidence = BigDecimal.valueOf(Math.max(35.0, Math.min(95.0, 100.0 - best.wapePct())))
                    .setScale(2, RoundingMode.HALF_UP);
            ForecastDataQuality dq = dates.size() >= 14 ? ForecastDataQuality.SUFFICIENT_DATA : ForecastDataQuality.LOW_HISTORY_WARNING;

            for (int h = 0; h < horizon; h++) {
                LocalDate target = today.plusDays(h + 1);
                double predVal = Math.max(0.0, preds[h]);
                double lowVal = Math.max(0.0, predVal - 1.28 * rmseMargin);
                double highVal = predVal + 1.28 * rmseMargin;

                DemandForecast df = upsertDemandForecast(p, today, target, horizon, chosenModel.name());
                df.setRun(run);
                df.setPredictedQuantityKg(BigDecimal.valueOf(predVal).setScale(3, RoundingMode.HALF_UP));
                df.setLowerBoundQtyKg(BigDecimal.valueOf(lowVal).setScale(3, RoundingMode.HALF_UP));
                df.setUpperBoundQtyKg(BigDecimal.valueOf(highVal).setScale(3, RoundingMode.HALF_UP));
                df.setHistoricalDaysUsed(dates.size());
                df.setStockoutDaysAdjusted(stockoutAdjusted);
                df.setDataQuality(dq);
                df.setConfidenceScore(confidence);
                df.setStatusMessage(dq == ForecastDataQuality.LOW_HISTORY_WARNING
                        ? "Generated with limited historical observations (< 14 days)." : "Forecast calibrated via rolling-origin backtest.");
                forecastRepository.save(df);
                if (h == 0) {
                    items.add(toDto(df));
                }
            }
        }

        run.setProductsProcessed(products.size());
        run.setInsufficientDataCount(insufficientCount);
        run.setStatus("COMPLETED");
        run.setCompletedAt(Instant.now());
        run.setNotes("Processed " + products.size() + " active products; " + insufficientCount + " marked INSUFFICIENT_DATA.");
        run = runRepository.save(run);

        return ForecastDtos.DemandForecastBoardDto.builder()
                .forecastDate(today)
                .horizonDays(horizon)
                .latestRun(toRunDto(run))
                .forecasts(items)
                .build();
    }

    @Transactional(readOnly = true)
    public ForecastDtos.DemandForecastBoardDto getLatestDemandForecasts(Integer horizonDays) {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        int horizon = horizonDays != null ? horizonDays : analyticsProperties.getForecastDefaultHorizonDays();
        List<DemandForecast> rows = forecastRepository.findByForecastDateAndHorizonDaysOrderByPredictedQuantityKgDesc(today, horizon);
        if (rows.isEmpty()) {
            rows = forecastRepository.findTop100ByOrderByForecastDateDescTargetDateAsc();
        }
        ForecastModelRun latestRun = runRepository.findTop20ByOrderByStartedAtDesc().stream()
                .filter(r -> "DEMAND".equals(r.getForecastDomain()))
                .findFirst().orElse(null);

        return ForecastDtos.DemandForecastBoardDto.builder()
                .forecastDate(today)
                .horizonDays(horizon)
                .latestRun(latestRun != null ? toRunDto(latestRun) : null)
                .forecasts(rows.stream().map(this::toDto).toList())
                .build();
    }

    private DemandForecast upsertDemandForecast(Product p, LocalDate fDate, LocalDate tDate, int horizon, String modelName) {
        return forecastRepository.findByProductIdAndForecastDateAndTargetDateAndModelName(p.getId(), fDate, tDate, modelName)
                .orElseGet(() -> DemandForecast.builder()
                        .product(p)
                        .forecastDate(fDate)
                        .targetDate(tDate)
                        .horizonDays(horizon)
                        .modelName(modelName)
                        .build());
    }

    private ForecastDtos.DemandForecastItemDto toDto(DemandForecast df) {
        return ForecastDtos.DemandForecastItemDto.builder()
                .productId(df.getProduct().getId())
                .productName(df.getProduct().getName())
                .sku(df.getProduct().getSku())
                .forecastDate(df.getForecastDate())
                .targetDate(df.getTargetDate())
                .horizonDays(df.getHorizonDays())
                .modelName(df.getModelName())
                .predictedQuantityKg(df.getPredictedQuantityKg())
                .lowerBoundQtyKg(df.getLowerBoundQtyKg())
                .upperBoundQtyKg(df.getUpperBoundQtyKg())
                .historicalDaysUsed(df.getHistoricalDaysUsed())
                .stockoutDaysAdjusted(df.getStockoutDaysAdjusted())
                .dataQuality(df.getDataQuality().name())
                .confidenceScore(df.getConfidenceScore())
                .actualQuantityKg(df.getActualQuantityKg())
                .statusMessage(df.getStatusMessage())
                .build();
    }

    private ForecastDtos.ForecastRunSummaryDto toRunDto(ForecastModelRun r) {
        return ForecastDtos.ForecastRunSummaryDto.builder()
                .runCode(r.getRunCode())
                .forecastDomain(r.getForecastDomain())
                .horizonDays(r.getHorizonDays())
                .productsProcessed(r.getProductsProcessed())
                .insufficientDataCount(r.getInsufficientDataCount())
                .status(r.getStatus())
                .startedAt(r.getStartedAt())
                .completedAt(r.getCompletedAt())
                .notes(r.getNotes())
                .build();
    }
}
