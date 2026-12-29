package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.payroll.SalarySlipComponentDTO;
import com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent.ComponentType;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent.CalculationType;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.payroll.EmployeeSalaryAssignmentRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalarySlipRepository;
import com.sellspark.SellsHRMS.service.payroll.StatutoryComputationEngineService;
import com.sellspark.SellsHRMS.service.payroll.TaxComputationEngineService;
import com.sellspark.SellsHRMS.util.payroll.PayrollMoney;
import com.sellspark.SellsHRMS.util.payroll.PayrollRoundingPolicy;

@ExtendWith(MockitoExtension.class)
class PayrollCalculationServiceImplTest {

    @Mock private OrganisationRepository organisationRepository;
    @Mock private EmployeeSalaryAssignmentRepository assignmentRepository;
    @Mock private SalarySlipRepository slipRepository;
    @Mock private StatutoryComputationEngineService statutoryEngine;
    @Mock private TaxComputationEngineService taxEngine;
    @Mock private AttendanceSummaryRepository attendanceSummaryRepository;

    private PayrollCalculationServiceImpl service() {
        return new PayrollCalculationServiceImpl(
                organisationRepository, assignmentRepository, slipRepository,
                statutoryEngine, taxEngine, attendanceSummaryRepository);
    }

    @Test
    void calculateTotals_withEarningsAndDeductions() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO earning = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(50000.0)
                .build();
        SalarySlipComponentDTO deduction = SalarySlipComponentDTO.builder()
                .componentType("DEDUCTION")
                .amount(10000.0)
                .build();
        dto.setComponents(List.of(earning, deduction));

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(50000.0, result.getGrossPay(), 0.01);
        assertEquals(10000.0, result.getTotalDeductions(), 0.01);
        assertEquals(40000.0, result.getNetPay(), 0.01);
    }

    @Test
    void calculateTotals_withMultipleEarnings() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO earning1 = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(30000.0)
                .build();
        SalarySlipComponentDTO earning2 = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(20000.0)
                .build();
        dto.setComponents(List.of(earning1, earning2));

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(50000.0, result.getGrossPay(), 0.01);
        assertEquals(0.0, result.getTotalDeductions(), 0.01);
        assertEquals(50000.0, result.getNetPay(), 0.01);
    }

    @Test
    void calculateTotals_withMultipleDeductions() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO deduction1 = SalarySlipComponentDTO.builder()
                .componentType("DEDUCTION")
                .amount(5000.0)
                .build();
        SalarySlipComponentDTO deduction2 = SalarySlipComponentDTO.builder()
                .componentType("DEDUCTION")
                .amount(3000.0)
                .build();
        dto.setComponents(List.of(deduction1, deduction2));

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(0.0, result.getGrossPay(), 0.01);
        assertEquals(8000.0, result.getTotalDeductions(), 0.01);
        assertEquals(-8000.0, result.getNetPay(), 0.01);
    }

    @Test
    void calculateTotals_withoutComponents() {
        SalarySlipDTO dto = new SalarySlipDTO();
        dto.setComponents(java.util.Collections.emptyList());

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(0.0, result.getGrossPay(), 0.01);
        assertEquals(0.0, result.getTotalDeductions(), 0.01);
        assertEquals(0.0, result.getNetPay(), 0.01);
    }

    @Test
    void fromDouble_nullSafe() {
        BigDecimal result = PayrollMoney.fromDouble((Double) null);
        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void fromDouble_doubleValue() {
        BigDecimal result = PayrollMoney.fromDouble(2500.50);
        assertEquals(0, new BigDecimal("2500.50").compareTo(result));
    }

    @Test
    void toDouble_roundTrip() {
        BigDecimal original = new BigDecimal("1234.56");
        Double converted = PayrollMoney.toDouble(original);
        assertEquals(1234.56, converted, 0.001);
    }

    @Test
    void round_halfUp() {
        // 2.345 -> 2.35 (HALF_UP)
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.345"));
        assertEquals(new BigDecimal("2.35"), result);
    }

    @Test
    void round_valueBelowBoundary() {
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.344"));
        assertEquals(new BigDecimal("2.34"), result);
    }

    @Test
    void round_valueAboveBoundary() {
        BigDecimal result = PayrollMoney.round(new BigDecimal("2.346"));
        assertEquals(new BigDecimal("2.35"), result);
    }

    @Test
    void equals_method_uses_compareTo() {
        assertTrue(PayrollMoney.equals(new BigDecimal("10.00"), new BigDecimal("10.0")));
        assertTrue(PayrollMoney.equals(new BigDecimal("0"), new BigDecimal("0.00")));
    }

    @Test
    void isPositive_checks() {
        assertTrue(PayrollMoney.isPositive(new BigDecimal("0.01")));
        assertFalse(PayrollMoney.isPositive(BigDecimal.ZERO));
        assertFalse(PayrollMoney.isPositive(new BigDecimal("-0.01")));
    }

    @Test
    void max_min_methods() {
        assertEquals(0, new BigDecimal("10").compareTo(PayrollMoney.max(new BigDecimal("5"), new BigDecimal("10"))));
        assertEquals(0, new BigDecimal("5").compareTo(PayrollMoney.min(new BigDecimal("5"), new BigDecimal("10"))));
    }

    @Test
    void fromString_blank_safe() {
        assertEquals(BigDecimal.ZERO, PayrollMoney.fromString(null));
        assertEquals(BigDecimal.ZERO, PayrollMoney.fromString(""));
        assertEquals(BigDecimal.ZERO, PayrollMoney.fromString("  "));
    }

    @Test
    void fromString_valid() {
        BigDecimal result = PayrollMoney.fromString("9999.99");
        assertEquals(new BigDecimal("9999.99"), result);
    }

    @Test
    void add_subtract_multiply_divide() {
        BigDecimal sum = PayrollMoney.add(PayrollMoney.fromDouble(100.0), PayrollMoney.fromDouble(200.0));
        assertEquals(new BigDecimal("300.00"), PayrollMoney.round(sum));

        BigDecimal diff = PayrollMoney.subtract(PayrollMoney.fromDouble(500.0), PayrollMoney.fromDouble(200.0));
        assertEquals(new BigDecimal("300.00"), PayrollMoney.round(diff));

        BigDecimal prod = PayrollMoney.multiply(PayrollMoney.fromDouble(5.0), PayrollMoney.fromDouble(20.0));
        assertEquals(new BigDecimal("100.00"), PayrollMoney.round(prod));

        BigDecimal div = PayrollMoney.divide(PayrollMoney.fromDouble(100.0), PayrollMoney.fromDouble(3.0), 10, PayrollRoundingPolicy.DIVISION_ROUNDING_MODE);
        assertTrue(div.compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    void reconciliation_gross_ded_net() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO grossEarning = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(50000.0)
                .build();
        SalarySlipComponentDTO taxDed = SalarySlipComponentDTO.builder()
                .componentType("DEDUCTION")
                .amount(12000.0)
                .build();
        dto.setComponents(List.of(grossEarning, taxDed));

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(50000.0, result.getGrossPay(), 0.01);
        assertEquals(12000.0, result.getTotalDeductions(), 0.01);
        assertEquals(38000.0, result.getNetPay(), 0.01);
    }

    @Test
    void componentAmount_fixedType() {
        SalaryComponent comp = new SalaryComponent();
        comp.setCalculationType(CalculationType.FIXED);
        comp.setAmount(5000.0);

        Map<String, Object> context = new HashMap<>();
        context.put("BASE", 10000.0);

        double amount = service().computeComponentAmount(comp, context);
        assertEquals(5000.0, amount, 0.01);
    }

    @Test
    void componentAmount_percentageType() {
        SalaryComponent comp = new SalaryComponent();
        comp.setCalculationType(CalculationType.PERCENTAGE);
        comp.setAmount(10.0); // 10%
        comp.setFormula(null);

        Map<String, Object> context = new HashMap<>();
        context.put("BASE", 10000.0);

        double amount = service().computeComponentAmount(comp, context);
        // 10000 * 10/100 = 1000
        assertEquals(1000.0, amount, 0.01);
    }

    @Test
    void componentAmount_formulaType() {
        SalaryComponent comp = new SalaryComponent();
        comp.setCalculationType(CalculationType.FORMULA);
        comp.setFormula("BASE * 0.4");

        Map<String, Object> context = new HashMap<>();
        context.put("BASE", 10000.0);

        double amount = service().computeComponentAmount(comp, context);
        assertEquals(4000.0, amount, 0.01);
    }

    @Test
    void conversion_preserves_scale() {
        BigDecimal original = new BigDecimal("1234.567");
        Double converted = PayrollMoney.toDouble(original);
        BigDecimal back = PayrollMoney.fromDouble(converted);
        assertEquals(0, new BigDecimal("1234.57").compareTo(PayrollMoney.round(back)));
    }

    @Test
    void zero_salary_components() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO earning = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(0.0)
                .build();
        dto.setComponents(List.of(earning));

        SalarySlipDTO result = service().calculateTotals(dto);

        assertEquals(0.0, result.getGrossPay(), 0.01);
        assertEquals(0.0, result.getNetPay(), 0.01);
    }

    @Test
    void null_component_amount_safe() {
        SalarySlipDTO dto = new SalarySlipDTO();
        SalarySlipComponentDTO earning = SalarySlipComponentDTO.builder()
                .componentType("EARNING")
                .amount(null)
                .build();
        dto.setComponents(List.of(earning));

        SalarySlipDTO result = service().calculateTotals(dto);

        // Null amount -> 0.0 via fromDouble
        assertEquals(0.0, result.getGrossPay(), 0.01);
    }
}
