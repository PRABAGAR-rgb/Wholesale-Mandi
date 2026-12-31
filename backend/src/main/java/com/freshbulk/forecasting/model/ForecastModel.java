package com.freshbulk.forecasting.model;

/**
 * Contract for deterministic, auditable Java time-series forecasting models.
 */
public interface ForecastModel {

    String name();

    /**
     * Produces h future step predictions given chronologically ordered historical daily series.
     * Index 0 is oldest; index n-1 is most recent completed day.
     */
    double[] forecast(double[] history, int horizonDays);
}
