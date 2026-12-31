package com.freshbulk.forecasting.service;

import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.*;
import com.freshbulk.enums.ForecastDataQuality;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.forecasting.dto.ForecastDtos;
import com.freshbulk.forecasting.model.ExponentialSmoothingModel;
import com.freshbulk.forecasting.model.TrendRegressionModel;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.math3.stat.descriptive.moment.StandardDeviation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Projects advisory purchase and selling price trends and volatility without ever modifying live customer prices.
 */
@Service
@RequiredArgsConstructor
public class PriceForecastService {

    private final ProductRepository productRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final PriceForecastRepository priceForecastRepository;
    private final ForecastModelRunRepository runRepository;
    private final ExponentialSmoothingModel exponentialSmoothingModel;
    private final TrendRegressionModel trendRegressionModel;
    private final AnalyticsProperties analyticsProperties;
    private final BusinessSettingsService settingsService;

    @Transactional
    public ForecastDtos.PriceForecastBoardDto generatePriceForecasts(int horizonDays, Long triggeredBy) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        int horizon = Math.min(Math.max(1, horizonDays), analyticsProperties.getForecastMaxHorizonDays());

        ForecastModelRun run = runRepository.save(ForecastModelRun.builder()
                .runCode("PFR-" + today + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .forecastDomain("PRICE")
                .horizonDays(horizon)
                .modelsEvaluated(2)
                .status("RUNNING")
                .triggeredBy(triggeredBy)
                .startedAt(Instant.now())
                .build());

        List<Product> products = productRepository.findByProductStatus(ProductStatus.ACTIVE);
        List<ForecastDtos.PriceForecastItemDto> result = new ArrayList<>();
        int insufficientCount = 0;
        StandardDeviation stdDev = new StandardDeviation();

        for (Product p : products) {
            List<PriceHistory> history = priceHistoryRepository.findByProductIdAndEffectiveAtGreaterThanEqualOrderByEffectiveAtAsc(
                    p.getId(), today.minusDays(90).atStartOfDay(zone).toInstant());

            BigDecimal currentSell = p.getBasePrice() != null ? p.getBasePrice() : BigDecimal.ZERO;
            BigDecimal currentCost = currentSell.multiply(new BigDecimal("0.82")).setScale(2, RoundingMode.HALF_UP);
            LocalDate targetDate = today.plusDays(horizon);

            if (history.size() < 3) {
                insufficientCount++;
                PriceForecast pf = upsertPriceForecast(p, today, targetDate, horizon, "INSUFFICIENT_HISTORY");
                pf.setRun(run);
                pf.setCurrentSellingPrice(currentSell);
                pf.setPredictedSellingPrice(currentSell);
                pf.setCurrentPurchaseCost(currentCost);
                pf.setPredictedPurchaseCost(currentCost);
                pf.setVolatilityPct(BigDecimal.ZERO);
                pf.setExpectedMarginPct(computeMarginPct(currentSell, currentCost));
                pf.setTrendDirection("STABLE");
                pf.setDataQuality(ForecastDataQuality.INSUFFICIENT_DATA);
                pf.setStatusMessage("Insufficient historical price points for reliable volatility projection.");
                priceForecastRepository.save(pf);
                result.add(toDto(pf));
                continue;
            }

            double[] prices = history.stream().mapToDouble(h -> h.getNewPrice().doubleValue()).toArray();
            double[] regPred = trendRegressionModel.forecast(prices, horizon);
            double[] esPred = exponentialSmoothingModel.forecast(prices, horizon);
            double predictedPrice = Math.max(1.0, (regPred[horizon - 1] + esPred[horizon - 1]) / 2.0);
            double meanPrice = Arrays.stream(prices).average().orElse(currentSell.doubleValue());
            double volPct = meanPrice > 0 ? (stdDev.evaluate(prices) / meanPrice) * 100.0 : 0.0;

            BigDecimal predSell = BigDecimal.valueOf(predictedPrice).setScale(2, RoundingMode.HALF_UP);
            BigDecimal predCost = predSell.multiply(new BigDecimal("0.82")).setScale(2, RoundingMode.HALF_UP);
            double changeRatio = currentSell.doubleValue() > 0 ? (predictedPrice - currentSell.doubleValue()) / currentSell.doubleValue() : 0.0;
            String direction = changeRatio > 0.03 ? "RISING" : (changeRatio < -0.03 ? "FALLING" : "STABLE");

            PriceForecast pf = upsertPriceForecast(p, today, targetDate, horizon, "TREND_ES_ENSEMBLE");
            pf.setRun(run);
            pf.setCurrentSellingPrice(currentSell);
            pf.setPredictedSellingPrice(predSell);
            pf.setCurrentPurchaseCost(currentCost);
            pf.setPredictedPurchaseCost(predCost);
            pf.setVolatilityPct(BigDecimal.valueOf(volPct).setScale(2, RoundingMode.HALF_UP));
            pf.setExpectedMarginPct(computeMarginPct(predSell, predCost));
            pf.setTrendDirection(direction);
            pf.setDataQuality(history.size() >= 7 ? ForecastDataQuality.SUFFICIENT_DATA : ForecastDataQuality.LOW_HISTORY_WARNING);
            pf.setStatusMessage("Advisory margin & mandi volatility trend (never auto-updates catalog selling price).");
            priceForecastRepository.save(pf);
            result.add(toDto(pf));
        }

        run.setProductsProcessed(products.size());
        run.setInsufficientDataCount(insufficientCount);
        run.setStatus("COMPLETED");
        run.setCompletedAt(Instant.now());
        runRepository.save(run);

        return ForecastDtos.PriceForecastBoardDto.builder()
                .forecastDate(today)
                .horizonDays(horizon)
                .forecasts(result)
                .build();
    }

    @Transactional(readOnly = true)
    public ForecastDtos.PriceForecastBoardDto getLatestPriceForecasts(Integer horizonDays) {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        int horizon = horizonDays != null ? horizonDays : analyticsProperties.getForecastDefaultHorizonDays();
        List<PriceForecast> rows = priceForecastRepository.findByForecastDateAndHorizonDaysOrderByVolatilityPctDesc(today, horizon);
        if (rows.isEmpty()) {
            rows = priceForecastRepository.findTop100ByOrderByForecastDateDescTargetDateAsc();
        }
        return ForecastDtos.PriceForecastBoardDto.builder()
                .forecastDate(today)
                .horizonDays(horizon)
                .forecasts(rows.stream().map(this::toDto).toList())
                .build();
    }

    private BigDecimal computeMarginPct(BigDecimal sell, BigDecimal cost) {
        if (sell == null || sell.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return sell.subtract(cost).multiply(BigDecimal.valueOf(100)).divide(sell, 2, RoundingMode.HALF_UP);
    }

    private PriceForecast upsertPriceForecast(Product p, LocalDate fDate, LocalDate tDate, int horizon, String modelName) {
        return priceForecastRepository.findByProductIdAndForecastDateAndTargetDateAndModelName(p.getId(), fDate, tDate, modelName)
                .orElseGet(() -> PriceForecast.builder()
                        .product(p)
                        .forecastDate(fDate)
                        .targetDate(tDate)
                        .horizonDays(horizon)
                        .modelName(modelName)
                        .build());
    }

    private ForecastDtos.PriceForecastItemDto toDto(PriceForecast pf) {
        return ForecastDtos.PriceForecastItemDto.builder()
                .productId(pf.getProduct().getId())
                .productName(pf.getProduct().getName())
                .sku(pf.getProduct().getSku())
                .forecastDate(pf.getForecastDate())
                .targetDate(pf.getTargetDate())
                .horizonDays(pf.getHorizonDays())
                .modelName(pf.getModelName())
                .currentSellingPrice(pf.getCurrentSellingPrice())
                .predictedSellingPrice(pf.getPredictedSellingPrice())
                .currentPurchaseCost(pf.getCurrentPurchaseCost())
                .predictedPurchaseCost(pf.getPredictedPurchaseCost())
                .volatilityPct(pf.getVolatilityPct())
                .expectedMarginPct(pf.getExpectedMarginPct())
                .trendDirection(pf.getTrendDirection())
                .dataQuality(pf.getDataQuality().name())
                .statusMessage(pf.getStatusMessage())
                .build();
    }
}
