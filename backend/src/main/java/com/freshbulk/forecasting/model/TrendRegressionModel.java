package com.freshbulk.forecasting.model;

import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.stereotype.Component;

@Component
public class TrendRegressionModel implements ForecastModel {

    @Override
    public String name() {
        return "TREND_OLS_REGRESSION";
    }

    @Override
    public double[] forecast(double[] history, int horizonDays) {
        double[] out = new double[horizonDays];
        if (history == null || history.length == 0) {
            return out;
        }
        if (history.length < 3) {
            double last = Math.max(0.0, history[history.length - 1]);
            for (int h = 0; h < horizonDays; h++) {
                out[h] = last;
            }
            return out;
        }
        SimpleRegression regression = new SimpleRegression();
        for (int i = 0; i < history.length; i++) {
            regression.addData(i, Math.max(0.0, history[i]));
        }
        for (int h = 0; h < horizonDays; h++) {
            double pred = regression.predict(history.length + h);
            if (Double.isNaN(pred) || Double.isInfinite(pred)) {
                pred = history[history.length - 1];
            }
            out[h] = Math.max(0.0, pred);
        }
        return out;
    }
}
