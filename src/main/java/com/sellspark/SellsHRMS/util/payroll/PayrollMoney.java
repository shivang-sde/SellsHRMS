package com.sellspark.SellsHRMS.util.payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Central monetary utility for payroll calculations.
 *
 * All monetary values within migrated payroll calculation paths are
 * represented as {@link BigDecimal}. Legacy {@code Double} values are
 * converted at clearly defined boundaries using {@link #fromDouble(Double)}.
 */
public final class PayrollMoney {

    public static final int MONETARY_SCALE = 2;
    public static final RoundingMode DEFAULT_ROUNDING = RoundingMode.HALF_UP;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(MONETARY_SCALE, DEFAULT_ROUNDING);

    private PayrollMoney() {
        // Utility class
    }

    /**
     * Convert a legacy Double monetary value to BigDecimal safely.
     * Uses {@link BigDecimal#valueOf(double)} to avoid the pitfalls of
     * {@code new BigDecimal(double)}.
     */
    public static BigDecimal fromDouble(Double value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(value);
    }

    /**
     * Convert a legacy double monetary value to BigDecimal safely.
     */
    public static BigDecimal fromDouble(double value) {
        return BigDecimal.valueOf(value);
    }

    /**
     * Convert a String monetary value to BigDecimal.
     * Returns zero for null or blank input.
     */
    public static BigDecimal fromString(String value) {
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value.trim());
    }

    /**
     * Convert a BigDecimal monetary value back to a legacy Double.
     * Used only at persistence/API boundaries.
     */
    public static Double toDouble(BigDecimal value) {
        if (value == null) {
            return 0.0;
        }
        return value.doubleValue();
    }

    /**
     * Add two monetary values.
     */
    public static BigDecimal add(BigDecimal a, BigDecimal b) {
        return (a == null ? BigDecimal.ZERO : a)
                .add(b == null ? BigDecimal.ZERO : b);
    }

    /**
     * Subtract b from a.
     */
    public static BigDecimal subtract(BigDecimal a, BigDecimal b) {
        return (a == null ? BigDecimal.ZERO : a)
                .subtract(b == null ? BigDecimal.ZERO : b);
    }

    /**
     * Multiply two monetary values preserving precision.
     */
    public static BigDecimal multiply(BigDecimal a, BigDecimal b) {
        return (a == null ? BigDecimal.ZERO : a)
                .multiply(b == null ? BigDecimal.ZERO : b);
    }

    /**
     * Divide a by b with explicit scale and rounding.
     * Returns zero if b is zero.
     */
    public static BigDecimal divide(BigDecimal a, BigDecimal b, int scale, RoundingMode roundingMode) {
        if (b == null || b.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return (a == null ? BigDecimal.ZERO : a)
                .divide(b, scale, roundingMode);
    }

    /**
     * Round a value to monetary scale (2 decimal places) using the default rounding mode.
     */
    public static BigDecimal round(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(MONETARY_SCALE, DEFAULT_ROUNDING);
        }
        return value.setScale(MONETARY_SCALE, DEFAULT_ROUNDING);
    }

    /**
     * Round a value to the specified scale using the specified rounding mode.
     */
    public static BigDecimal round(BigDecimal value, int scale, RoundingMode roundingMode) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(scale, roundingMode);
        }
        return value.setScale(scale, roundingMode);
    }

    /**
     * Compare two monetary values for equality using compareTo (not equals).
     */
    public static boolean equals(BigDecimal a, BigDecimal b) {
        if (a == null) a = BigDecimal.ZERO;
        if (b == null) b = BigDecimal.ZERO;
        return a.compareTo(b) == 0;
    }

    /**
     * Check if a is greater than b.
     */
    public static boolean greaterThan(BigDecimal a, BigDecimal b) {
        if (a == null) a = BigDecimal.ZERO;
        if (b == null) b = BigDecimal.ZERO;
        return a.compareTo(b) > 0;
    }

    /**
     * Check if a is less than or equal to b.
     */
    public static boolean lessThanOrEqual(BigDecimal a, BigDecimal b) {
        if (a == null) a = BigDecimal.ZERO;
        if (b == null) b = BigDecimal.ZERO;
        return a.compareTo(b) <= 0;
    }

    /**
     * Check if a is greater than zero.
     */
    public static boolean isPositive(BigDecimal value) {
        if (value == null) return false;
        return value.compareTo(BigDecimal.ZERO) > 0;
    }

    /**
     * Return the maximum of two values.
     */
    public static BigDecimal max(BigDecimal a, BigDecimal b) {
        if (a == null) a = BigDecimal.ZERO;
        if (b == null) b = BigDecimal.ZERO;
        return a.compareTo(b) >= 0 ? a : b;
    }

    /**
     * Return the minimum of two values.
     */
    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        if (a == null) a = BigDecimal.ZERO;
        if (b == null) b = BigDecimal.ZERO;
        return a.compareTo(b) <= 0 ? a : b;
    }
}