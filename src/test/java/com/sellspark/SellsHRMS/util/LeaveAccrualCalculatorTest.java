package com.sellspark.SellsHRMS.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance.BalanceStatus;
import com.sellspark.SellsHRMS.entity.LeaveType.AccrualMethod;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator.AccrualInput;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator.AnnualEntitlementResult;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator.MonthlyAccrualResult;

class LeaveAccrualCalculatorTest {

    private static final LocalDate LEAVE_YEAR_START = LocalDate.of(2026, 1, 1);
    private static final LocalDate LEAVE_YEAR_END = LocalDate.of(2026, 12, 31);

    @Test
    void annualProrationUsesInclusiveActualCalendarDays() {
        AnnualEntitlementResult firstDay = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .build());
        assertAmount("12.00", firstDay.amount());
        assertEquals(365, firstDay.eligibleDays());
        assertEquals(365, firstDay.totalDays());

        AnnualEntitlementResult lastDay = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_END)
                .build());
        assertAmount("0.03", lastDay.amount());
        assertEquals(1, lastDay.eligibleDays());

        // 24 Dec join: 8 inclusive eligible days out of 365, not the old whole-month fraction.
        AnnualEntitlementResult decemberJoiner = annual(baseInput()
                .accrualMethod(AccrualMethod.PRO_RATA)
                .annualEntitlement(new BigDecimal("5"))
                .joiningDate(LocalDate.of(2026, 12, 24))
                .build());
        assertAmount("0.11", decemberJoiner.amount());
        assertEquals(8, decemberJoiner.eligibleDays());
        assertEquals(365, decemberJoiner.totalDays());

        AnnualEntitlementResult decemberFirst = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LocalDate.of(2026, 12, 1))
                .build());
        assertAmount("1.02", decemberFirst.amount());
        assertEquals(31, decemberFirst.eligibleDays());

        AnnualEntitlementResult beforeYear = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LocalDate.of(2025, 12, 24))
                .build());
        assertAmount("12.00", beforeYear.amount());
        assertEquals(365, beforeYear.eligibleDays());

        AnnualEntitlementResult afterYear = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LocalDate.of(2027, 1, 1))
                .build());
        assertAmount("0.00", afterYear.amount());
        assertEquals(0, afterYear.eligibleDays());
    }

    @Test
    void leapYearAnnualProrationUsesAll366Days() {
        AnnualEntitlementResult result = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .leaveYearStart(LocalDate.of(2028, 1, 1))
                .leaveYearEnd(LocalDate.of(2028, 12, 31))
                .joiningDate(LocalDate.of(2028, 7, 1))
                .build());

        assertAmount("6.03", result.amount()); // 12 * 184 / 366, rounded HALF_UP
        assertEquals(184, result.eligibleDays());
        assertEquals(366, result.totalDays());
    }

    @Test
    void monthlyJoiningFirstMiddleAndLastDayIsProratedInclusively() {
        MonthlyAccrualResult firstDay = monthly(baseInput()
                .joiningDate(LocalDate.of(2026, 1, 1))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertAmount("3.00", firstDay.amount());
        assertEquals(31, firstDay.eligibleDays());
        assertEquals(31, firstDay.totalDays());

        MonthlyAccrualResult middleDay = monthly(baseInput()
                .joiningDate(LocalDate.of(2026, 1, 16))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertAmount("1.55", middleDay.amount()); // 3 * 16 / 31
        assertEquals(16, middleDay.eligibleDays());

        MonthlyAccrualResult lastDay = monthly(baseInput()
                .joiningDate(LocalDate.of(2026, 1, 31))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertAmount("0.10", lastDay.amount()); // 3 * 1 / 31
        assertEquals(1, lastDay.eligibleDays());
    }

    @Test
    void monthlyJoinBeforeOrAfterPeriodHandlesEligibilityBounds() {
        MonthlyAccrualResult beforePeriod = monthly(baseInput()
                .joiningDate(LocalDate.of(2025, 12, 1))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertAmount("3.00", beforePeriod.amount());
        assertEquals(31, beforePeriod.eligibleDays());

        MonthlyAccrualResult afterPeriod = monthly(baseInput()
                .joiningDate(LocalDate.of(2026, 2, 1))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertAmount("0.00", afterPeriod.amount());
        assertEquals(0, afterPeriod.eligibleDays());

        MonthlyAccrualResult onPeriodEnd = monthly(baseInput()
                .joiningDate(LocalDate.of(2026, 1, 31))
                .accrualPeriodStart(LocalDate.of(2026, 1, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 31))
                .monthlyAccrualRate(new BigDecimal("3"))
                .build());
        assertEquals(1, onPeriodEnd.eligibleDays());
        assertAmount("0.10", onPeriodEnd.amount());
    }

    @Test
    void leapAndNonLeapFebruaryUseActualMonthLengths() {
        MonthlyAccrualResult leapFebruary = monthly(baseInput()
                .leaveYearStart(LocalDate.of(2028, 1, 1))
                .leaveYearEnd(LocalDate.of(2028, 12, 31))
                .accrualPeriodStart(LocalDate.of(2028, 2, 1))
                .accrualPeriodEnd(LocalDate.of(2028, 2, 29))
                .joiningDate(LocalDate.of(2028, 2, 15))
                .annualEntitlement(new BigDecimal("35"))
                .monthlyAccrualRate(new BigDecimal("2.90"))
                .build());
        assertEquals(15, leapFebruary.eligibleDays());
        assertEquals(29, leapFebruary.totalDays());
        assertAmount("1.50", leapFebruary.amount());

        MonthlyAccrualResult nonLeapFebruary = monthly(baseInput()
                .leaveYearStart(LocalDate.of(2026, 1, 1))
                .leaveYearEnd(LocalDate.of(2026, 12, 31))
                .accrualPeriodStart(LocalDate.of(2026, 2, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 2, 28))
                .joiningDate(LocalDate.of(2026, 2, 15))
                .annualEntitlement(new BigDecimal("35"))
                .monthlyAccrualRate(new BigDecimal("2.90"))
                .build());
        assertEquals(14, nonLeapFebruary.eligibleDays());
        assertEquals(28, nonLeapFebruary.totalDays());
        assertAmount("1.45", nonLeapFebruary.amount());
    }

    @Test
    void periodCrossingLeaveYearBoundaryCountsOnlyDaysInsideLeaveYear() {
        MonthlyAccrualResult crossing = monthly(baseInput()
                .accrualPeriodStart(LocalDate.of(2025, 12, 15))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 14))
                .joiningDate(LocalDate.of(2020, 1, 1))
                .annualEntitlement(new BigDecimal("12"))
                .monthlyAccrualRate(new BigDecimal("1.00"))
                .build());
        assertEquals(14, crossing.eligibleDays());
        assertEquals(31, crossing.totalDays());
        assertAmount("0.45", crossing.amount()); // 1 * 14 / 31

        MonthlyAccrualResult joinedInsideCrossingPeriod = monthly(baseInput()
                .accrualPeriodStart(LocalDate.of(2025, 12, 15))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 14))
                .joiningDate(LocalDate.of(2026, 1, 10))
                .annualEntitlement(new BigDecimal("12"))
                .monthlyAccrualRate(new BigDecimal("1.00"))
                .build());
        assertEquals(5, joinedInsideCrossingPeriod.eligibleDays());
        assertAmount("0.16", joinedInsideCrossingPeriod.amount()); // 1 * 5 / 31

        MonthlyAccrualResult beforeLeaveYear = monthly(baseInput()
                .accrualPeriodStart(LocalDate.of(2025, 12, 1))
                .accrualPeriodEnd(LocalDate.of(2025, 12, 31))
                .joiningDate(LocalDate.of(2025, 1, 1))
                .build());
        assertEquals(0, beforeLeaveYear.eligibleDays());
        assertAmount("0.00", beforeLeaveYear.amount());

        MonthlyAccrualResult afterLeaveYear = monthly(baseInput()
                .accrualPeriodStart(LocalDate.of(2027, 1, 1))
                .accrualPeriodEnd(LocalDate.of(2027, 1, 31))
                .joiningDate(LocalDate.of(2025, 1, 1))
                .build());
        assertEquals(0, afterLeaveYear.eligibleDays());
        assertAmount("0.00", afterLeaveYear.amount());
    }

    @Test
    void accrualMethodsRemainSeparatedAndNoneIsNeverProrated() {
        AccrualInput monthlyInput = baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .build();
        AnnualEntitlementResult monthlyAnnual = annual(monthlyInput);
        assertAmount("0.00", monthlyAnnual.amount());
        assertEquals(0, monthlyAnnual.eligibleDays());
        assertAmount("2.00", monthly(monthlyInput).amount());

        AccrualInput annualInput = baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .build();
        assertAmount("12.00", annual(annualInput).amount());
        MonthlyAccrualResult annualMonthly = monthly(annualInput);
        assertAmount("0.00", annualMonthly.amount());
        assertEquals(0, annualMonthly.eligibleDays());

        AccrualInput proRataInput = baseInput()
                .accrualMethod(AccrualMethod.PRO_RATA)
                .joiningDate(LocalDate.of(2026, 7, 1))
                .build();
        assertAmount("6.05", annual(proRataInput).amount());
        assertAmount("0.00", monthly(proRataInput).amount());

        AccrualInput noneInput = baseInput()
                .accrualMethod(AccrualMethod.NONE)
                .annualEntitlement(new BigDecimal("5"))
                .monthlyAccrualRate(new BigDecimal("2"))
                .joiningDate(LocalDate.of(2026, 12, 24))
                .build();
        AnnualEntitlementResult noneAnnual = annual(noneInput);
        MonthlyAccrualResult noneMonthly = monthly(noneInput);
        assertAmount("0.00", noneAnnual.amount());
        assertEquals(0, noneAnnual.eligibleDays());
        assertAmount("0.00", noneMonthly.amount());
        assertEquals(0, noneMonthly.eligibleDays());
    }

    @Test
    void ineligibleEmployeeOrInactiveBalanceStatusGetsZero() {
        AccrualInput annualInput = baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .eligible(false)
                .build();
        assertAmount("0.00", annual(annualInput).amount());

        AccrualInput lockedInput = baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .balanceStatus(BalanceStatus.LOCKED)
                .build();
        assertAmount("0.00", annual(lockedInput).amount());

        AccrualInput archivedMonthly = baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .balanceStatus(BalanceStatus.ARCHIVED)
                .build();
        MonthlyAccrualResult archivedResult = monthly(archivedMonthly);
        assertAmount("0.00", archivedResult.amount());
        assertEquals(0, archivedResult.eligibleDays());

        AccrualInput ineligibleMonthly = baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .eligible(false)
                .build();
        assertAmount("0.00", monthly(ineligibleMonthly).amount());
    }

    @Test
    void monthlyAccrualRespectsTheRemainingAnnualEntitlementCap() {
        MonthlyAccrualResult belowCap = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .alreadyAccruedInLeaveYear(new BigDecimal("11.50"))
                .build());
        assertAmount("2.00", belowCap.grossAmount());
        assertAmount("0.50", belowCap.amount());

        MonthlyAccrualResult atCap = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .alreadyAccruedInLeaveYear(new BigDecimal("12"))
                .build());
        assertAmount("2.00", atCap.grossAmount());
        assertAmount("0.00", atCap.amount());

        MonthlyAccrualResult overCap = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .alreadyAccruedInLeaveYear(new BigDecimal("20"))
                .build());
        assertAmount("2.00", overCap.grossAmount());
        assertAmount("0.00", overCap.amount());

        MonthlyAccrualResult singlePeriodCap = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(new BigDecimal("1"))
                .alreadyAccruedInLeaveYear(BigDecimal.ZERO)
                .build());
        assertAmount("2.00", singlePeriodCap.grossAmount());
        assertAmount("1.00", singlePeriodCap.amount());

        AnnualEntitlementResult annualCap = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .build());
        assertAmount("12.00", annualCap.amount());
    }

    @Test
    void roundingUsesHalfUpAtTwoDecimalCalculationScale() {
        MonthlyAccrualResult exactHalf = monthly(baseInput()
                .accrualPeriodStart(LocalDate.of(2026, 1, 24))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 31))
                .joiningDate(LocalDate.of(2026, 1, 31))
                .annualEntitlement(new BigDecimal("100"))
                .monthlyAccrualRate(new BigDecimal("17.00"))
                .build());
        assertEquals(1, exactHalf.eligibleDays());
        assertEquals(8, exactHalf.totalDays());
        assertAmount("2.13", exactHalf.grossAmount());
        assertAmount("2.13", exactHalf.amount());
    }

    @Test
    void zeroInvalidAndMissingInputsAreHandledExplicitly() {
        AnnualEntitlementResult zeroAnnual = annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(BigDecimal.ZERO)
                .build());
        assertAmount("0.00", zeroAnnual.amount());

        MonthlyAccrualResult zeroEntitlement = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(BigDecimal.ZERO)
                .build());
        assertAmount("0.00", zeroEntitlement.grossAmount());
        assertAmount("0.00", zeroEntitlement.amount());

        MonthlyAccrualResult zeroRate = monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .monthlyAccrualRate(BigDecimal.ZERO)
                .build());
        assertAmount("0.00", zeroRate.amount());

        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(null)
                .build()));
        assertThrows(IllegalArgumentException.class, () -> monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(null)
                .build()));
        assertThrows(IllegalArgumentException.class, () -> monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .monthlyAccrualRate(null)
                .build()));
        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .annualEntitlement(new BigDecimal("-1"))
                .build()));
        assertThrows(IllegalArgumentException.class, () -> monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .monthlyAccrualRate(new BigDecimal("-0.01"))
                .build()));
        assertThrows(IllegalArgumentException.class, () -> monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .alreadyAccruedInLeaveYear(new BigDecimal("-0.01"))
                .build()));

        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .leaveYearStart(LEAVE_YEAR_END.plusDays(1))
                .build()));
        assertThrows(IllegalArgumentException.class, () -> monthly(baseInput()
                .joiningDate(LEAVE_YEAR_START)
                .accrualPeriodStart(LocalDate.of(2026, 2, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 31))
                .build()));
        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(null)
                .build()));
        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(null)
                .joiningDate(LEAVE_YEAR_START)
                .build()));
        assertThrows(IllegalArgumentException.class, () -> annual(baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LEAVE_YEAR_START)
                .balanceStatus(null)
                .build()));
        assertThrows(IllegalArgumentException.class,
                () -> LeaveAccrualCalculator.calculateAnnualEntitlement(null));
    }

    @Test
    void repeatedCalculationsAreDeterministicAndOrderIndependent() {
        AccrualInput january = baseInput()
                .joiningDate(LocalDate.of(2026, 1, 15))
                .monthlyAccrualRate(new BigDecimal("3.00"))
                .build();
        AccrualInput february = baseInput()
                .accrualPeriodStart(LocalDate.of(2026, 2, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 2, 28))
                .joiningDate(LocalDate.of(2026, 1, 15))
                .monthlyAccrualRate(new BigDecimal("3.00"))
                .build();
        AccrualInput annualInput = baseInput()
                .accrualMethod(AccrualMethod.ANNUAL)
                .joiningDate(LocalDate.of(2026, 7, 1))
                .build();

        MonthlyAccrualResult januaryFirst = monthly(january);
        MonthlyAccrualResult februaryFirst = monthly(february);
        AnnualEntitlementResult annualFirst = annual(annualInput);

        MonthlyAccrualResult februarySecond = monthly(february);
        MonthlyAccrualResult januarySecond = monthly(january);
        MonthlyAccrualResult januaryThird = monthly(january);
        AnnualEntitlementResult annualSecond = annual(annualInput);

        assertEquals(januaryFirst, januarySecond);
        assertEquals(januaryFirst, januaryThird);
        assertEquals(februaryFirst, februarySecond);
        assertEquals(annualFirst, annualSecond);
    }

    @Test
    void adjacentNonOverlappingPeriodsCountEachEligibleDayOnce() {
        AccrualInput january = baseInput()
                .accrualPeriodStart(LocalDate.of(2026, 1, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 31))
                .joiningDate(LocalDate.of(2026, 1, 16))
                .monthlyAccrualRate(new BigDecimal("1.00"))
                .build();
        AccrualInput february = baseInput()
                .accrualPeriodStart(LocalDate.of(2026, 2, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 2, 28))
                .joiningDate(LocalDate.of(2026, 1, 16))
                .monthlyAccrualRate(new BigDecimal("1.00"))
                .build();
        AccrualInput march = baseInput()
                .accrualPeriodStart(LocalDate.of(2026, 3, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 3, 31))
                .joiningDate(LocalDate.of(2026, 1, 16))
                .monthlyAccrualRate(new BigDecimal("1.00"))
                .build();

        MonthlyAccrualResult januaryResult = monthly(january);
        MonthlyAccrualResult februaryResult = monthly(february);
        MonthlyAccrualResult marchResult = monthly(march);

        assertEquals(16, januaryResult.eligibleDays());
        assertEquals(28, februaryResult.eligibleDays());
        assertEquals(31, marchResult.eligibleDays());
        long inclusiveUnionDays = java.time.temporal.ChronoUnit.DAYS.between(
                LocalDate.of(2026, 1, 16), LocalDate.of(2026, 3, 31)) + 1;
        assertEquals(inclusiveUnionDays,
                januaryResult.eligibleDays() + februaryResult.eligibleDays() + marchResult.eligibleDays());
    }

    @Test
    void displayFormattingIsOneDecimalAndNeverFeedsBackIntoCalculation() {
        AnnualEntitlementResult internal = annual(baseInput()
                .accrualMethod(AccrualMethod.PRO_RATA)
                .annualEntitlement(new BigDecimal("5"))
                .joiningDate(LocalDate.of(2026, 12, 24))
                .build());
        assertAmount("0.11", internal.amount());
        assertEquals("0.1", LeaveAccrualCalculator.formatForDisplay(internal.amount()));
        assertAmount("0.11", internal.amount());

        assertEquals("0.4", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("0.42")));
        assertEquals("1.3", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("1.25")));
        assertEquals("1.5", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("1.50")));
        assertEquals("12.0", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("12.00")));
        assertEquals("1.0", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("1.04")));
        assertEquals("2.3", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("2.25")));
        assertEquals("2.2", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("2.24")));
        assertEquals("0.0", LeaveAccrualCalculator.formatForDisplay(new BigDecimal("-0.04")));
        assertEquals("0.0", LeaveAccrualCalculator.formatForDisplay(null));
    }

    private AccrualInput.AccrualInputBuilder baseInput() {
        return AccrualInput.builder()
                .joiningDate(LEAVE_YEAR_START)
                .accrualPeriodStart(LocalDate.of(2026, 1, 1))
                .accrualPeriodEnd(LocalDate.of(2026, 1, 31))
                .leaveYearStart(LEAVE_YEAR_START)
                .leaveYearEnd(LEAVE_YEAR_END)
                .accrualMethod(AccrualMethod.MONTHLY)
                .annualEntitlement(new BigDecimal("12"))
                .monthlyAccrualRate(new BigDecimal("2"))
                .eligible(true)
                .balanceStatus(BalanceStatus.ACTIVE)
                .alreadyAccruedInLeaveYear(BigDecimal.ZERO);
    }

    private AnnualEntitlementResult annual(AccrualInput input) {
        return LeaveAccrualCalculator.calculateAnnualEntitlement(input);
    }

    private MonthlyAccrualResult monthly(AccrualInput input) {
        return LeaveAccrualCalculator.calculateMonthlyAccrual(input);
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(new BigDecimal(expected), actual);
    }
}
