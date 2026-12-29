package com.sellspark.SellsHRMS.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance.BalanceStatus;
import com.sellspark.SellsHRMS.entity.LeaveType.AccrualMethod;

import lombok.Builder;
import lombok.Getter;

/**
 * Pure, deterministic leave-accrual calculation foundation.
 *
 * <p>All date ranges are inclusive, proration uses actual calendar days, and
 * no calculation reads the system clock or persists a balance. The actual
 * posting date and posting schedule are deliberately not part of this phase:
 * they belong to the caller that later records a calculated accrual.</p>
 *
 * <p>Annual entitlement proration applies to {@link AccrualMethod#ANNUAL} and
 * {@link AccrualMethod#PRO_RATA}. Monthly earnings apply only to
 * {@link AccrualMethod#MONTHLY}. {@link AccrualMethod#NONE} never receives an
 * automatic entitlement or monthly accrual.</p>
 *
 * <p>A calculation covers one period only; callers must supply disjoint
 * accrual periods so no eligible day is counted twice.</p>
 */
public final class LeaveAccrualCalculator {

    public static final int CALCULATION_SCALE = 2;
    public static final int DISPLAY_SCALE = 1;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(CALCULATION_SCALE, ROUNDING_MODE);
    private static final BigDecimal DISPLAY_ZERO = BigDecimal.ZERO.setScale(DISPLAY_SCALE, ROUNDING_MODE);

    private LeaveAccrualCalculator() {
    }

    @Getter
    @Builder
    public static final class AccrualInput {
        private final LocalDate joiningDate;
        private final LocalDate accrualPeriodStart;
        private final LocalDate accrualPeriodEnd;
        private final LocalDate leaveYearStart;
        private final LocalDate leaveYearEnd;
        private final AccrualMethod accrualMethod;
        private final BigDecimal annualEntitlement;
        private final BigDecimal monthlyAccrualRate;
        private final boolean eligible;
        private final BalanceStatus balanceStatus;
        /** Optional explicit amount already accrued in this leave year; null is treated as zero. */
        private final BigDecimal alreadyAccruedInLeaveYear;
    }

    public record AnnualEntitlementResult(BigDecimal amount, long eligibleDays, long totalDays) {
    }

    public record MonthlyAccrualResult(BigDecimal grossAmount, BigDecimal amount, long eligibleDays,
            long totalDays) {
    }

    /**
     * Prorates the annual entitlement over the leave year using actual calendar
     * days on or after the joining date. Monthly and NONE types return zero.
     */
    public static AnnualEntitlementResult calculateAnnualEntitlement(AccrualInput input) {
        requireInput(input);
        requireDate(input.getJoiningDate(), "joiningDate");
        requireDateRange(input.getLeaveYearStart(), input.getLeaveYearEnd(), "leaveYear");
        BigDecimal annualCap = requireAmount(input.getAnnualEntitlement(), "annualEntitlement");

        LocalDate leaveYearStart = input.getLeaveYearStart();
        LocalDate leaveYearEnd = input.getLeaveYearEnd();
        long totalDays = inclusiveDays(leaveYearStart, leaveYearEnd);

        AccrualMethod method = input.getAccrualMethod();
        boolean annualMethod = method == AccrualMethod.ANNUAL || method == AccrualMethod.PRO_RATA;
        if (!input.isEligible() || input.getBalanceStatus() != BalanceStatus.ACTIVE || !annualMethod) {
            return new AnnualEntitlementResult(ZERO, 0, totalDays);
        }

        long eligibleDays = eligibleDays(leaveYearStart, leaveYearEnd, leaveYearStart, leaveYearEnd,
                input.getJoiningDate());
        if (eligibleDays == 0 || annualCap.signum() == 0) {
            return new AnnualEntitlementResult(ZERO, eligibleDays, totalDays);
        }

        BigDecimal amount = annualCap.multiply(BigDecimal.valueOf(eligibleDays))
                .divide(BigDecimal.valueOf(totalDays), CALCULATION_SCALE, ROUNDING_MODE);
        if (amount.compareTo(annualCap) > 0) {
            amount = annualCap;
        }
        return new AnnualEntitlementResult(normalize(amount), eligibleDays, totalDays);
    }

    /**
     * Calculates monthly accrual earned in one explicit accrual period. Only
     * MONTHLY types accrue; the amount is prorated by eligible calendar days in
     * the period and capped by the remaining annual entitlement.
     */
    public static MonthlyAccrualResult calculateMonthlyAccrual(AccrualInput input) {
        requireInput(input);
        requireDate(input.getJoiningDate(), "joiningDate");
        requireDateRange(input.getLeaveYearStart(), input.getLeaveYearEnd(), "leaveYear");
        requireDateRange(input.getAccrualPeriodStart(), input.getAccrualPeriodEnd(), "accrualPeriod");
        BigDecimal annualCap = requireAmount(input.getAnnualEntitlement(), "annualEntitlement");
        BigDecimal alreadyAccrued = optionalAmount(input.getAlreadyAccruedInLeaveYear(),
                "alreadyAccruedInLeaveYear");

        BigDecimal rate = ZERO;
        if (input.getAccrualMethod() == AccrualMethod.MONTHLY) {
            rate = requireAmount(input.getMonthlyAccrualRate(), "monthlyAccrualRate");
        } else if (input.getMonthlyAccrualRate() != null) {
            rate = requireAmount(input.getMonthlyAccrualRate(), "monthlyAccrualRate");
        }

        long totalDays = inclusiveDays(input.getAccrualPeriodStart(), input.getAccrualPeriodEnd());
        if (!input.isEligible() || input.getBalanceStatus() != BalanceStatus.ACTIVE
                || input.getAccrualMethod() != AccrualMethod.MONTHLY) {
            return new MonthlyAccrualResult(ZERO, ZERO, 0, totalDays);
        }

        long eligibleDays = eligibleDays(input.getAccrualPeriodStart(), input.getAccrualPeriodEnd(),
                input.getLeaveYearStart(), input.getLeaveYearEnd(), input.getJoiningDate());
        if (eligibleDays == 0 || rate.signum() == 0 || annualCap.signum() == 0) {
            return new MonthlyAccrualResult(ZERO, ZERO, eligibleDays, totalDays);
        }

        BigDecimal gross = rate.multiply(BigDecimal.valueOf(eligibleDays))
                .divide(BigDecimal.valueOf(totalDays), CALCULATION_SCALE, ROUNDING_MODE);
        gross = normalize(gross);
        if (gross.signum() == 0) {
            return new MonthlyAccrualResult(ZERO, ZERO, eligibleDays, totalDays);
        }

        BigDecimal remainingAnnual = annualCap.subtract(alreadyAccrued);
        if (remainingAnnual.signum() <= 0) {
            return new MonthlyAccrualResult(gross, ZERO, eligibleDays, totalDays);
        }
        BigDecimal amount = normalize(gross.min(remainingAnnual));
        return new MonthlyAccrualResult(gross, amount, eligibleDays, totalDays);
    }

    /**
     * Formats a calculated amount for the separate one-decimal display layer.
     * Never feed this value back into a calculation or a balance update.
     */
    public static String formatForDisplay(BigDecimal value) {
        if (value == null || value.signum() == 0) {
            return DISPLAY_ZERO.toPlainString();
        }
        BigDecimal display = value.setScale(DISPLAY_SCALE, ROUNDING_MODE);
        if (display.signum() == 0) {
            return DISPLAY_ZERO.toPlainString();
        }
        return display.toPlainString();
    }

    private static void requireInput(AccrualInput input) {
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        if (input.getAccrualMethod() == null) {
            throw new IllegalArgumentException("accrualMethod is required");
        }
        if (input.getBalanceStatus() == null) {
            throw new IllegalArgumentException("balanceStatus is required");
        }
    }

    private static void requireDate(LocalDate date, String name) {
        if (date == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }

    private static void requireDateRange(LocalDate start, LocalDate end, String name) {
        requireDate(start, name + "Start");
        requireDate(end, name + "End");
        if (start.isAfter(end)) {
            throw new IllegalArgumentException(name + "Start must not be after " + name + "End");
        }
    }

    private static BigDecimal requireAmount(BigDecimal value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
        return normalize(value);
    }

    private static BigDecimal optionalAmount(BigDecimal value, String name) {
        if (value == null) {
            return ZERO;
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
        return normalize(value);
    }

    private static BigDecimal normalize(BigDecimal value) {
        if (value.signum() == 0) {
            return ZERO;
        }
        return value.setScale(CALCULATION_SCALE, ROUNDING_MODE);
    }

    private static long eligibleDays(LocalDate rangeStart, LocalDate rangeEnd,
            LocalDate leaveYearStart, LocalDate leaveYearEnd, LocalDate joiningDate) {
        LocalDate start = rangeStart.isBefore(leaveYearStart) ? leaveYearStart : rangeStart;
        if (start.isBefore(joiningDate)) {
            start = joiningDate;
        }
        LocalDate end = rangeEnd.isBefore(leaveYearEnd) ? rangeEnd : leaveYearEnd;
        if (start.isAfter(end)) {
            return 0;
        }
        return inclusiveDays(start, end);
    }

    private static long inclusiveDays(LocalDate start, LocalDate end) {
        return ChronoUnit.DAYS.between(start, end) + 1;
    }
}
