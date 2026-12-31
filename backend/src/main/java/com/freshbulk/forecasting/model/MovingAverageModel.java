package com.freshbulk.forecasting.model;

import org.springframework.stereotype.Component;

@Component
public class MovingAverageModel implements ForecastModel {

    @Override
    public String name() {
        return "MOVING_AVERAGE_7D";
    }

    @Override
    public double[] forecast(double[] history, int horizonDays) {
        double[] out = new double[horizonDays];
        if (history == null || history.length == 0) {
            return out;
        }
        int window = Math.min(7, history.length);
        double sum = 0.0;
        for (int i = history.length - window; i < history.length; i++) {
            sum += Math.max(0.0, history[i]);
        }
        double avg = sum / window;
        for (int h = 0; h < horizonDays; h++) {
            out[h] = avg;
        }
        return out;
    }
}
