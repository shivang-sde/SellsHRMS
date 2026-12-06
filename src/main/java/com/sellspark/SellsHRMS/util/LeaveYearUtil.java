package com.sellspark.SellsHRMS.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;

/**
 * Single implementation of the organisation leave-year calendar and of the
 * opening-balance proration rule.
 *
 * Leave years are never assumed to be January-December: the start month comes
 * from the organisation policy ({@code leaveYearStartMonth}, then
 * {@code financialYearStartMonth}, then the historical April default) and the
 * label keeps the existing {@code LY<startYear>-<endYear2>} convention.
 */
public final class LeaveYearUtil {

    private static final int DEFAULT_START_MONTH = 4;

    private LeaveYearUtil() {
    }

    public static int startMonth(OrganisationPolicy policy) {
        if (policy == null) {
            return DEFAULT_START_MONTH;
        }
        if (policy.getLeaveYearStartMonth() != null) {
            return policy.getLeaveYearStartMonth();
        }
        return policy.getFinancialYearStartMonth() != null
                ? policy.getFinancialYearStartMonth()
                : DEFAULT_START_MONTH;
    }

    /** Start of the leave year that contains {@code date}. */
    public static LocalDate startForDate(LocalDate date, int startMonth) {
        int startYear = date.getMonthValue() >= startMonth ? date.getYear() : date.getYear() - 1;
        return LocalDate.of(startYear, startMonth, 1);
    }

    /** Start of the leave year named by a {@code LY2026-27} style label. */
    public static LocalDate startForLabel(String leaveYear, int startMonth) {
        int startYear = Integer.parseInt(leaveYear.trim().substring(2, 6));
        return LocalDate.of(startYear, startMonth, 1);
    }

    public static LocalDate end(LocalDate leaveYearStart) {
        return leaveYearStart.plusYears(1).minusDays(1);
    }

    public static String label(LocalDate leaveYearStart) {
        return String.format("LY%d-%02d", leaveYearStart.getYear(), (leaveYearStart.getYear() + 1) % 100);
    }

    /** Label of the leave year immediately before {@code leaveYear}. */
    public static String previousLabel(String leaveYear) {
        LocalDate start = startForLabel(leaveYear, 1);
        return label(start.minusYears(1));
    }

    /** Label of the leave year immediately after {@code leaveYear}. */
    public static String nextLabel(String leaveYear) {
        LocalDate start = startForLabel(leaveYear, 1);
        return label(start.plusYears(1));
    }

    /**
     * Opening entitlement for a full year under the existing policy: the full
     * annual limit when the employee joined before the leave year started, and a
     * month-proportional share when they joined during it.
     */
    public static double proratedAnnualOpening(LocalDate joiningDate, LeaveType type, LocalDate leaveYearStart) {
        if (type == null || type.getAnnualLimit() == null) {
            return 0.0;
        }
        if (joiningDate == null || joiningDate.isBefore(leaveYearStart)) {
            return round2(type.getAnnualLimit().doubleValue());
        }
        long monthsRemaining = ChronoUnit.MONTHS.between(
                YearMonth.from(joiningDate),
                YearMonth.from(leaveYearStart.plusYears(1)));
        monthsRemaining = Math.max(0, Math.min(12, monthsRemaining));
        return round2((type.getAnnualLimit() / 12.0) * monthsRemaining);
    }

    public static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
