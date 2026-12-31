package com.freshbulk.forecasting.model;

import org.springframework.stereotype.Component;

@Component
public class WeightedMovingAverageModel implements ForecastModel {

    @Override
    public String name() {
        return "WEIGHTED_MOVING_AVERAGE";
    }

    @Override
    public double[] forecast(double[] history, int horizonDays) {
        double[] out = new double[horizonDays];
        if (history == null || history.length == 0) {
            return out;
        }
        int window = Math.min(7, history.length);
        double weightedSum = 0.0;
        double weightTotal = 0.0;
        int start = history.length - window;
        for (int i = 0; i < window; i++) {
            double weight = i + 1.0;
            weightedSum += Math.max(0.0, history[start + i]) * weight;
            weightTotal += weight;
        }
        double value = weightTotal > 0 ? weightedSum / weightTotal : 0.0;
        for (int h = 0; h < horizonDays; h++) {
            out[h] = value;
        }
        return out;
    }
}
