package com.sellspark.SellsHRMS.util.payroll;

import java.math.RoundingMode;

/**
 * Central rounding policy for payroll monetary calculations.
 *
 * All rounding decisions flow through this class rather than being
 * scattered as hardcoded {@link RoundingMode} values throughout the codebase.
 */
public final class PayrollRoundingPolicy {

    private PayrollRoundingPolicy() {
        // Utility class
    }

    /**
     * Default rounding mode for monetary amounts.
     * Candidate: HALF_UP (subject to statutory verification).
     */
    public static final RoundingMode MONETARY_ROUNDING_MODE = RoundingMode.HALF_UP;

    /**
     * Scale for final monetary amounts.
     */
    public static final int MONETARY_SCALE = 2;

    /**
     * Scale for intermediate calculations (higher precision).
     */
    public static final int INTERMEDIATE_SCALE = 10;

    /**
     * Rounding mode for intermediate calculations.
     */
    public static final RoundingMode INTERMEDIATE_ROUNDING_MODE = RoundingMode.HALF_UP;

    /**
     * Rounding mode for division operations.
     */
    public static final RoundingMode DIVISION_ROUNDING_MODE = RoundingMode.HALF_UP;

    /**
     * Scale for division results (intermediate).
     */
    public static final int DIVISION_SCALE = 10;

    /**
     * Tolerance for reconciliation checks (in currency units).
     */
    public static final double RECONCILIATION_TOLERANCE = 0.01;
}