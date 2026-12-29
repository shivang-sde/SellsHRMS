package com.sellspark.SellsHRMS.util.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PayrollMoneyTest {

    @Test
    void addition_0_1_plus_0_2() {
        BigDecimal result = PayrollMoney.add(
                PayrollMoney.fromDouble(0.10),
                PayrollMoney.fromDouble(0.20));
        assertEquals(0, new BigDecimal("0.30").compareTo(PayrollMoney.round(result)));
    }

    @Test
    void addition_1000_10_plus_2000_20() {
        BigDecimal result = PayrollMoney.add(
                PayrollMoney.fromDouble(1000.10),
                PayrollMoney.fromDouble(2000.20));
        assertEquals(0, new BigDecimal("3000.30").compareTo(PayrollMoney.round(result)));
    }

    @Test
    void multiplication_salary_and_percentage() {
        BigDecimal salary = PayrollMoney.fromDouble(50000.0);
        BigDecimal percent = PayrollMoney.fromDouble(40.0);
        BigDecimal result = PayrollMoney.multiply(salary,
                PayrollMoney.divide(percent, new BigDecimal("100"), PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.INTERMEDIATE_ROUNDING_MODE));
        assertEquals(0, new BigDecimal("20000.00").compareTo(PayrollMoney.round(result)));
    }

    @Test
    void division_repeating_decimal() {
        BigDecimal result = PayrollMoney.divide(
                new BigDecimal("100"), new BigDecimal("3"),
                PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.INTERMEDIATE_ROUNDING_MODE);
        assertTrue(result.compareTo(BigDecimal.ZERO) > 0);
        assertEquals(2, PayrollMoney.round(result).scale());
    }

    @Test
    void very_small_monetary_value() {
        BigDecimal result = PayrollMoney.round(PayrollMoney.fromDouble(0.001));
        assertEquals(0, BigDecimal.ZERO.compareTo(result));
    }

    @Test
    void large_salary_amount() {
        BigDecimal salary = PayrollMoney.fromDouble(9999999.99);
        BigDecimal result = PayrollMoney.round(salary);
        assertEquals(0, new BigDecimal("9999999.99").compareTo(result));
    }

    @Test
    void zero_values() {
        BigDecimal result = PayrollMoney.add(BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(0, BigDecimal.ZERO.compareTo(result));
    }

    @Test
    void negative_adjustment() {
        BigDecimal result = PayrollMoney.subtract(
                PayrollMoney.fromDouble(1000.0),
                PayrollMoney.fromDouble(1500.0));
        assertEquals(0, new BigDecimal("-500.00").compareTo(PayrollMoney.round(result)));
    }

    @Test
    void half_up_rounding() {
        // 2.345 -> 2.35 (HALF_UP)
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.345"));
        assertEquals(0, new BigDecimal("2.35").compareTo(result));
    }

    @Test
    void value_immediately_below_rounding_boundary() {
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.344"));
        assertEquals(0, new BigDecimal("2.34").compareTo(result));
    }

    @Test
    void value_immediately_above_rounding_boundary() {
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.346"));
        assertEquals(0, new BigDecimal("2.35").compareTo(result));
    }

    @Test
    void null_safe_handling() {
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.fromDouble((Double) null)));
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.add(null, null)));
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.subtract(null, null)));
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.multiply(null, null)));
    }

    @Test
    void to_double_conversion() {
        Double result = PayrollMoney.toDouble(new BigDecimal("1234.56"));
        assertEquals(1234.56, result, 0.001);
    }

    @Test
    void comparison_methods() {
        assertTrue(PayrollMoney.greaterThan(new BigDecimal("10"), new BigDecimal("5")));
        assertTrue(PayrollMoney.lessThanOrEqual(new BigDecimal("5"), new BigDecimal("10")));
        assertTrue(PayrollMoney.equals(new BigDecimal("10.00"), new BigDecimal("10.0")));
        assertTrue(PayrollMoney.isPositive(new BigDecimal("0.01")));
    }

    @Test
    void max_and_min() {
        assertEquals(0, new BigDecimal("10").compareTo(PayrollMoney.max(new BigDecimal("5"), new BigDecimal("10"))));
        assertEquals(0, new BigDecimal("5").compareTo(PayrollMoney.min(new BigDecimal("5"), new BigDecimal("10"))));
    }

    @Test
    void from_string() {
        BigDecimal result = PayrollMoney.fromString("1234.56");
        assertEquals(0, new BigDecimal("1234.56").compareTo(result));
    }

    @Test
    void from_string_null_blank() {
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.fromString(null)));
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.fromString("")));
        assertEquals(0, BigDecimal.ZERO.compareTo(PayrollMoney.fromString("  ")));
    }

    @Test
    void no_new_bigdecimal_double_constructor() {
        // Verify we never use new BigDecimal(double)
        // This is a compile-time check; here we verify valueOf is used
        BigDecimal fromValueOf = BigDecimal.valueOf(0.1);
        BigDecimal fromPayrollMoney = PayrollMoney.fromDouble(0.1);
        assertEquals(0, fromValueOf.compareTo(fromPayrollMoney));
    }
}