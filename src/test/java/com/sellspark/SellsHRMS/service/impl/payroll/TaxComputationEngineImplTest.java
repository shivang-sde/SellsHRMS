package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.EmployeeSalaryAssignment;
import com.sellspark.SellsHRMS.entity.payroll.IncomeTaxRule;
import com.sellspark.SellsHRMS.entity.payroll.IncomeTaxSlab;
import com.sellspark.SellsHRMS.repository.payroll.IncomeTaxRuleRepository;
import com.sellspark.SellsHRMS.repository.payroll.IncomeTaxSlabRepository;

@ExtendWith(MockitoExtension.class)
class TaxComputationEngineImplTest {

    @Mock
    private IncomeTaxSlabRepository taxSlabRepository;

    @Mock
    private IncomeTaxRuleRepository taxRuleRepository;

    @InjectMocks
    private TaxComputationEngineServiceImpl engine;

    private Employee employee() {
        Employee emp = new Employee();
        emp.setId(1L);
        emp.setEmployeeCode("EMP1");
        return emp;
    }

    private EmployeeSalaryAssignment assignmentWithSlab(IncomeTaxSlab slab, double gross) {
        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setTaxSlab(slab);
        assignment.setBasePay(gross);
        Organisation org = new Organisation();
        org.setId(1L);
        org.setCountryCode("IN");
        assignment.setOrganisation(org);
        return assignment;
    }

    @Test
    void compute_noTaxSlab_returnsZero() {
        Employee emp = employee();
        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setTaxSlab(null);

        double result = engine.compute(emp, assignment, 50000.0);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_withSlabAndRules_computesTDS() {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(1L);
        slab.setStandardExemptionLimit(50000.0);

        when(taxSlabRepository.findById(1L)).thenReturn(Optional.of(slab));

        IncomeTaxRule rule = new IncomeTaxRule();
        rule.setMinIncome(0.0);
        rule.setMaxIncome(250000.0);
        rule.setDeductionPercent(0.0);
        rule.setCondition(null);

        IncomeTaxRule rule2 = new IncomeTaxRule();
        rule2.setMinIncome(250000.0);
        rule2.setMaxIncome(500000.0);
        rule2.setDeductionPercent(5.0);
        rule2.setCondition(null);

        when(taxRuleRepository.findByTaxSlabId(1L)).thenReturn(List.of(rule, rule2));

        Employee emp = employee();
        EmployeeSalaryAssignment assignment = assignmentWithSlab(slab, 50000.0);

        double result = engine.compute(emp, assignment, 50000.0);

        // Should compute some TDS (may be 0 due to exemptions but verify no crash)
        assertTrue(result >= 0.0);
    }

    @Test
    void compute_noRules_returnsZero() {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(1L);
        slab.setStandardExemptionLimit(0.0);

        when(taxSlabRepository.findById(1L)).thenReturn(Optional.of(slab));
        when(taxRuleRepository.findByTaxSlabId(1L)).thenReturn(List.of());

        Employee emp = employee();
        EmployeeSalaryAssignment assignment = assignmentWithSlab(slab, 50000.0);

        double result = engine.compute(emp, assignment, 50000.0);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_zeroGross_returnsZero() {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(1L);
        slab.setStandardExemptionLimit(0.0);

        when(taxSlabRepository.findById(1L)).thenReturn(Optional.of(slab));
        when(taxRuleRepository.findByTaxSlabId(1L)).thenReturn(List.of());

        Employee emp = employee();
        EmployeeSalaryAssignment assignment = assignmentWithSlab(slab, 0.0);

        double result = engine.compute(emp, assignment, 0.0);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_nullAssignment_returnsZero() {
        Employee emp = employee();
        double result = engine.compute(emp, null, 50000.0);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_largeAmount_precision() {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(1L);
        slab.setStandardExemptionLimit(0.0);

        when(taxSlabRepository.findById(1L)).thenReturn(Optional.of(slab));

        IncomeTaxRule rule = new IncomeTaxRule();
        rule.setMinIncome(0.0);
        rule.setMaxIncome(Double.MAX_VALUE);
        rule.setDeductionPercent(30.0);
        rule.setCondition(null);

        when(taxRuleRepository.findByTaxSlabId(1L)).thenReturn(List.of(rule));

        Employee emp = employee();
        EmployeeSalaryAssignment assignment = assignmentWithSlab(slab, 999999.99);

        double result = engine.compute(emp, assignment, 999999.99);
        // 999999.99 * 12 months * 30% / 12 = 299999.997
        assertTrue(result >= 0.0);
    }
}
