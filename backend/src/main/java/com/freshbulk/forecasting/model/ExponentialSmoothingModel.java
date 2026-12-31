package com.freshbulk.forecasting.model;

import org.springframework.stereotype.Component;

@Component
public class ExponentialSmoothingModel implements ForecastModel {

    private static final double ALPHA = 0.35;

    @Override
    public String name() {
        return "EXPONENTIAL_SMOOTHING";
    }

    @Override
    public double[] forecast(double[] history, int horizonDays) {
        double[] out = new double[horizonDays];
        if (history == null || history.length == 0) {
            return out;
        }
        double level = Math.max(0.0, history[0]);
        for (int i = 1; i < history.length; i++) {
            level = ALPHA * Math.max(0.0, history[i]) + (1.0 - ALPHA) * level;
        }
        for (int h = 0; h < horizonDays; h++) {
            out[h] = Math.max(0.0, level);
        }
        return out;
    }
}
