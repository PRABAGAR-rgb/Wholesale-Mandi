package com.freshbulk.forecasting.model;

import org.springframework.stereotype.Component;

@Component
public class SeasonalNaiveModel implements ForecastModel {

    private static final int SEASON_LENGTH = 7;

    @Override
    public String name() {
        return "SEASONAL_NAIVE_7D";
    }

    @Override
    public double[] forecast(double[] history, int horizonDays) {
        double[] out = new double[horizonDays];
        if (history == null || history.length == 0) {
            return out;
        }
        for (int h = 0; h < horizonDays; h++) {
            int offset = history.length >= SEASON_LENGTH
                    ? history.length - SEASON_LENGTH + (h % SEASON_LENGTH)
                    : history.length - 1;
            out[h] = Math.max(0.0, history[offset]);
        }
        return out;
    }
}
