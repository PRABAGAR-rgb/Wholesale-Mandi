package com.freshbulk.forecasting.service;

import com.freshbulk.entity.ForecastEvaluation;
import com.freshbulk.entity.ForecastModelRun;
import com.freshbulk.entity.Product;
import com.freshbulk.forecasting.dto.ForecastDtos;
import com.freshbulk.forecasting.model.ForecastModel;
import com.freshbulk.repository.ForecastEvaluationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Evaluates forecasting models chronologically using rolling-origin cross-validation (no future leakage).
 * Computes MAE, RMSE, WAPE, and forecast bias vs a naive previous-day baseline.
 */
@Service
@RequiredArgsConstructor
public class ForecastEvaluationService {

    private final List<ForecastModel> models;
    private final ForecastEvaluationRepository evaluationRepository;

    public record ModelScore(String modelName, double mae, double rmse, double wapePct, double bias, double baselineMae, int samples) {}

    @Transactional
    public ModelScore evaluateAndSelectBest(
            Product product,
            double[] series,
            ForecastModelRun run,
            LocalDate evaluationDate,
            String domain
    ) {
        if (series == null || series.length < 10) {
            return new ModelScore("MOVING_AVERAGE_7D", 0, 0, 0, 0, 0, 0);
        }

        int splitStart = Math.max(7, (int) (series.length * 0.6));
        Map<String, List<Double>> absErrs = new LinkedHashMap<>();
        Map<String, List<Double>> sqErrs = new LinkedHashMap<>();
        Map<String, List<Double>> signedErrs = new LinkedHashMap<>();
        List<Double> actuals = new ArrayList<>();
        List<Double> naiveAbsErrs = new ArrayList<>();

        for (ForecastModel m : models) {
            absErrs.put(m.name(), new ArrayList<>());
            sqErrs.put(m.name(), new ArrayList<>());
            signedErrs.put(m.name(), new ArrayList<>());
        }

        for (int t = splitStart; t < series.length; t++) {
            double[] prefix = Arrays.copyOfRange(series, 0, t);
            double actual = Math.max(0.0, series[t]);
            actuals.add(actual);
            double naivePred = Math.max(0.0, prefix[prefix.length - 1]);
            naiveAbsErrs.add(Math.abs(actual - naivePred));

            for (ForecastModel m : models) {
                double pred = m.forecast(prefix, 1)[0];
                double err = pred - actual;
                absErrs.get(m.name()).add(Math.abs(err));
                sqErrs.get(m.name()).add(err * err);
                signedErrs.get(m.name()).add(err);
            }
        }

        double baselineMae = naiveAbsErrs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double actualSum = actuals.stream().mapToDouble(Double::doubleValue).sum();
        int sampleCount = actuals.size();

        List<ModelScore> scores = new ArrayList<>();
        for (ForecastModel m : models) {
            List<Double> aes = absErrs.get(m.name());
            List<Double> ses = sqErrs.get(m.name());
            List<Double> errs = signedErrs.get(m.name());

            double sumAe = aes.stream().mapToDouble(Double::doubleValue).sum();
            double mae = sampleCount > 0 ? sumAe / sampleCount : 0.0;
            double rmse = sampleCount > 0 ? Math.sqrt(ses.stream().mapToDouble(Double::doubleValue).sum() / sampleCount) : 0.0;
            double wape = actualSum > 0.001 ? (sumAe / actualSum) * 100.0 : 0.0;
            double bias = sampleCount > 0 ? errs.stream().mapToDouble(Double::doubleValue).sum() / sampleCount : 0.0;
            scores.add(new ModelScore(m.name(), mae, rmse, wape, bias, baselineMae, sampleCount));
        }

        ModelScore best = scores.stream()
                .min(Comparator.comparingDouble(ModelScore::mae).thenComparingDouble(ModelScore::rmse))
                .orElse(scores.get(0));

        for (ModelScore s : scores) {
            evaluationRepository.save(ForecastEvaluation.builder()
                    .run(run)
                    .product(product)
                    .evaluationDate(evaluationDate)
                    .forecastDomain(domain)
                    .modelName(s.modelName())
                    .sampleCount(s.samples())
                    .maeValue(BigDecimal.valueOf(s.mae()).setScale(4, RoundingMode.HALF_UP))
                    .rmseValue(BigDecimal.valueOf(s.rmse()).setScale(4, RoundingMode.HALF_UP))
                    .wapePct(BigDecimal.valueOf(s.wapePct()).setScale(2, RoundingMode.HALF_UP))
                    .biasValue(BigDecimal.valueOf(s.bias()).setScale(4, RoundingMode.HALF_UP))
                    .baselineMae(BigDecimal.valueOf(s.baselineMae()).setScale(4, RoundingMode.HALF_UP))
                    .beatsBaseline(s.mae() <= s.baselineMae() + 1e-6)
                    .bestModel(s.modelName().equals(best.modelName()))
                    .notes("Rolling-origin chronological backtest (" + s.samples() + " steps)")
                    .build());
        }
        return best;
    }

    @Transactional(readOnly = true)
    public List<ForecastDtos.ForecastAccuracyItemDto> getRecentEvaluationsDto() {
        return evaluationRepository.findTop100ByOrderByEvaluationDateDescWapePctAsc().stream()
                .map(e -> ForecastDtos.ForecastAccuracyItemDto.builder()
                        .productId(e.getProduct() != null ? e.getProduct().getId() : null)
                        .productName(e.getProduct() != null ? e.getProduct().getName() : "Global")
                        .evaluationDate(e.getEvaluationDate())
                        .forecastDomain(e.getForecastDomain())
                        .modelName(e.getModelName())
                        .sampleCount(e.getSampleCount())
                        .maeValue(e.getMaeValue())
                        .rmseValue(e.getRmseValue())
                        .wapePct(e.getWapePct())
                        .biasValue(e.getBiasValue())
                        .baselineMae(e.getBaselineMae())
                        .beatsBaseline(e.isBeatsBaseline())
                        .bestModel(e.isBestModel())
                        .notes(e.getNotes())
                        .build())
                .toList();
    }
}
