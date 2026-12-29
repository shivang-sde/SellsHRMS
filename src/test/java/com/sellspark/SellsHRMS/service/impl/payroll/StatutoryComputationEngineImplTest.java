package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.EmployeeSalaryAssignment;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryComponent;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryComponentMapping;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryRule;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentMappingRepository;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryRuleRepository;
import com.sellspark.SellsHRMS.service.impl.payroll.StatutoryComputationEngineImpl.StatutoryResult;

@ExtendWith(MockitoExtension.class)
class StatutoryComputationEngineImplTest {

    @Mock
    private StatutoryComponentMappingRepository mappingRepository;

    @Mock
    private StatutoryRuleRepository ruleRepository;

    @InjectMocks
    private StatutoryComputationEngineImpl engine;

    private EmployeeSalaryAssignment assignmentWithBase(double basePay) {
        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setBasePay(basePay);
        Employee emp = new Employee();
        emp.setEmployeeCode("EMP1");
        assignment.setEmployee(emp);
        return assignment;
    }

    private Organisation org() {
        Organisation o = new Organisation();
        o.setId(1L);
        return o;
    }

    @Test
    void computeDetailed_withNoMappings_returnsEmpty() {
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of());

        Map<String, StatutoryResult> result = engine.computeDetailed(
                assignmentWithBase(50000.0), new HashMap<>(), org());

        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_withMappingsAndRule_computesContributions() {
        // Build statutory component
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L);
        sc.setCode("EPF");
        sc.setName("Provident Fund");

        // Build salary component
        SalaryComponent salComp = new SalaryComponent();
        salComp.setId(2L);
        salComp.setName("Basic Pay");
        salComp.setAbbreviation("BASIC");

        // Build mapping
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc);
        mapping.setSalaryComponent(salComp);
        mapping.setActive(true);
        mapping.setEmployeePercent(12.0);
        mapping.setEmployerPercent(12.0);

        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        // Build rule
        StatutoryRule rule = new StatutoryRule();
        rule.setId(1L);
        rule.setStatutoryComponent(sc);
        rule.setEmployeeContributionPercent(12.0);
        rule.setEmployerContributionPercent(12.0);
        rule.setMaxApplicableSalary(999999.0);
        rule.setMinApplicableSalary(0.0);
        rule.setEffectiveFrom(LocalDate.now().minusDays(1));

        when(ruleRepository.findByStatutoryComponentId(1L)).thenReturn(List.of(rule));

        EmployeeSalaryAssignment assignment = assignmentWithBase(50000.0);
        Map<SalaryComponent, Double> componentValues = new HashMap<>();
        componentValues.put(salComp, 50000.0);

        Map<String, StatutoryResult> result = engine.computeDetailed(assignment, componentValues, org());

        assertEquals(1, result.size());
        assertTrue(result.containsKey("EPF"));
        StatutoryResult epf = result.get("EPF");
        // Base = 50000 + 0 (no component values) = 50000
        // emp = 50000 * 12/100 = 6000
        // org = 50000 * 12/100 = 6000
        assertEquals(6000.0, epf.employeeDeduction(), 0.01);
        assertEquals(6000.0, epf.employerContribution(), 0.01);
    }

    @Test
    void computeDetailed_employerSeparateFromEmployee() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L);
        sc.setCode("ESI");

        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc);
        mapping.setSalaryComponent(null);
        mapping.setActive(true);
        mapping.setEmployeePercent(0.75);
        mapping.setEmployerPercent(3.25);

        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(sc);
        rule.setEmployeeContributionPercent(0.75);
        rule.setEmployerContributionPercent(3.25);
        rule.setMaxApplicableSalary(999999.0);
        rule.setMinApplicableSalary(0.0);
        rule.setEffectiveFrom(LocalDate.now().minusDays(1));

        when(ruleRepository.findByStatutoryComponentId(1L)).thenReturn(List.of(rule));

        EmployeeSalaryAssignment assignment = assignmentWithBase(50000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignment, new HashMap<>(), org());

        assertEquals(1, result.size());
        StatutoryResult esi = result.get("ESI");
        // emp = 50000 * 0.75/100 = 375
        // org = 50000 * 3.25/100 = 1625
        assertEquals(375.0, esi.employeeDeduction(), 0.01);
        assertEquals(1625.0, esi.employerContribution(), 0.01);
        // Employer contribution separate from employee deduction
        assertTrue(esi.employerContribution() > esi.employeeDeduction());
    }

    @Test
    void computeDetailed_zeroBase_returnsNoContribution() {
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of());

        Map<String, StatutoryResult> result = engine.computeDetailed(
                assignmentWithBase(0.0), new HashMap<>(), org());

        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_largeAmount_precision() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L);
        sc.setCode("EPF");

        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc);
        mapping.setSalaryComponent(null);
        mapping.setActive(true);
        mapping.setEmployeePercent(12.0);
        mapping.setEmployerPercent(12.0);

        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(sc);
        rule.setEmployeeContributionPercent(12.0);
        rule.setEmployerContributionPercent(12.0);
        rule.setMaxApplicableSalary(99999999.0);
        rule.setMinApplicableSalary(0.0);
        rule.setEffectiveFrom(LocalDate.now().minusDays(1));

        when(ruleRepository.findByStatutoryComponentId(1L)).thenReturn(List.of(rule));

        EmployeeSalaryAssignment assignment = assignmentWithBase(999999.99);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignment, new HashMap<>(), org());

        assertEquals(1, result.size());
        StatutoryResult epf = result.get("EPF");
        // emp = 999999.99 * 12/100 = 119999.9988 -> 120000.00 (HALF_UP)
        assertEquals(119999.9988, epf.employeeDeduction(), 0.01);
    }
}
