package com.freshbulk.analytics.service;

import com.freshbulk.entity.Product;
import com.freshbulk.enums.ProductUnit;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Normalizes wholesale vegetable quantities into kilograms (KG) using product conversion factors
 * and unit factors so volumes can be accurately aggregated across crates, bags, quintals, and boxes.
 */
public final class UnitNormalizationUtil {

    private UnitNormalizationUtil() {
    }

    public static BigDecimal toKilograms(BigDecimal quantity, ProductUnit unit, Product product) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE;
        if (unit == ProductUnit.GRAM) {
            factor = new BigDecimal("0.001");
        } else if (unit == ProductUnit.TONNE) {
            factor = new BigDecimal("1000.000");
        } else if (unit != null && unit != ProductUnit.KG && product != null
                && product.getUnitConversionFactor() != null
                && product.getUnitConversionFactor().compareTo(BigDecimal.ZERO) > 0) {
            factor = product.getUnitConversionFactor();
        }
        return quantity.multiply(factor).setScale(3, RoundingMode.HALF_UP);
    }

    public static BigDecimal safeDividePct(BigDecimal numerator, BigDecimal denominator) {
        if (numerator == null || denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return numerator.multiply(BigDecimal.valueOf(100))
                .divide(denominator, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal safeDivide(BigDecimal numerator, BigDecimal denominator, int scale) {
        if (numerator == null || denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        }
        return numerator.divide(denominator, scale, RoundingMode.HALF_UP);
    }
}
