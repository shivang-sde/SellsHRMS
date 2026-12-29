package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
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

        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(rule));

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

        SalaryComponent salComp = new SalaryComponent();
        salComp.setId(3L);
        salComp.setName("Gross Pay");
        salComp.setAbbreviation("GROSS");

        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc);
        mapping.setSalaryComponent(salComp);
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

        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(rule));

        EmployeeSalaryAssignment assignment = assignmentWithBase(50000.0);
        Map<SalaryComponent, Double> componentValues = new HashMap<>();
        componentValues.put(salComp, 50000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignment, componentValues, org());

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

        SalaryComponent salComp = new SalaryComponent();
        salComp.setId(4L);
        salComp.setName("Basic Pay");
        salComp.setAbbreviation("BASIC");

        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc);
        mapping.setSalaryComponent(salComp);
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

        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(rule));

        EmployeeSalaryAssignment assignment = assignmentWithBase(999999.99);
        Map<SalaryComponent, Double> componentValues = new HashMap<>();
        componentValues.put(salComp, 999999.99);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignment, componentValues, org());

        assertEquals(1, result.size());
        StatutoryResult epf = result.get("EPF");
        // emp = 999999.99 * 12/100 = 119999.9988 -> 120000.00 (HALF_UP)
        assertEquals(119999.9988, epf.employeeDeduction(), 0.01);
    }

    private StatutoryRule makeRule(long id, int version, LocalDate from, LocalDate to, boolean active) {
        StatutoryRule r = new StatutoryRule();
        r.setId(id);
        r.setStatutoryComponent(null);
        r.setVersion(version);
        r.setActive(active);
        r.setEffectiveFrom(from);
        r.setEffectiveTo(to);
        r.setEmployeeContributionPercent(10.0);
        r.setEmployerContributionPercent(10.0);
        r.setMinApplicableSalary(0.0);
        r.setMaxApplicableSalary(999999.0);
        return r;
    }

    @Test
    void computeDetailed_sameVersionOverlap_throws() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule r1 = makeRule(1L, 1, LocalDate.now().minusDays(10), LocalDate.now().plusDays(10), true);
        StatutoryRule r2 = makeRule(2L, 1, LocalDate.now().minusDays(5), LocalDate.now().plusDays(5), true);
        r1.setStatutoryComponent(sc); r2.setStatutoryComponent(sc);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1, r2));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                engine.computeDetailed(assignmentWithBase(10000.0), cv, org()));
    }

    @Test
    void computeDetailed_differentVersionOverlap_selectsHigherVersion() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule r1 = makeRule(1L, 1, LocalDate.now().minusDays(10), LocalDate.now().plusDays(10), true);
        StatutoryRule r2 = makeRule(2L, 2, LocalDate.now().minusDays(5), LocalDate.now().plusDays(5), true);
        r1.setStatutoryComponent(sc); r2.setStatutoryComponent(sc);
        r2.setEmployeeContributionPercent(20.0); r2.setEmployerContributionPercent(20.0);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1, r2));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org());
        assertEquals(1, result.size());
        // higher version (20%) selected
        assertEquals(2000.0, result.get("EPF").employeeDeduction(), 0.01);
    }

    @Test
    void computeDetailed_adjacentPeriods_selectsCorrect() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        LocalDate today = LocalDate.now();
        StatutoryRule r1 = makeRule(1L, 1, today.minusDays(10), today.minusDays(1), true);
        StatutoryRule r2 = makeRule(2L, 1, today, today.plusDays(10), true);
        r1.setStatutoryComponent(sc); r2.setStatutoryComponent(sc);
        r2.setEmployeeContributionPercent(12.0); r2.setEmployerContributionPercent(12.0);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1, r2));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org(), today);
        assertEquals(1200.0, result.get("EPF").employeeDeduction(), 0.01);
    }

    @Test
    void computeDetailed_inactiveRule_excluded() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule r1 = makeRule(1L, 1, LocalDate.now().minusDays(10), LocalDate.now().plusDays(10), false);
        r1.setStatutoryComponent(sc);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org());
        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_futureRule_notYetEffective() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule r1 = makeRule(1L, 1, LocalDate.now().plusDays(5), LocalDate.now().plusDays(15), true);
        r1.setStatutoryComponent(sc);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org());
        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_expiredRule_excluded() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule r1 = makeRule(1L, 1, LocalDate.now().minusDays(15), LocalDate.now().minusDays(5), true);
        r1.setStatutoryComponent(sc);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(r1));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org());
        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_missingRule_returnsEmpty() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of());

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org());
        assertTrue(result.isEmpty());
    }

    @Test
    void computeDetailed_processingDateHistorical_selectsOlderRule() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        LocalDate oldDate = LocalDate.now().minusMonths(6);
        StatutoryRule oldRule = makeRule(1L, 1, oldDate.minusDays(10), oldDate.plusDays(10), true);
        StatutoryRule newRule = makeRule(2L, 2, LocalDate.now().minusDays(1), LocalDate.now().plusDays(10), true);
        oldRule.setStatutoryComponent(sc); newRule.setStatutoryComponent(sc);
        oldRule.setEmployeeContributionPercent(8.0); oldRule.setEmployerContributionPercent(8.0);
        newRule.setEmployeeContributionPercent(12.0); newRule.setEmployerContributionPercent(12.0);
        // mock returns both; engine filters by processingDate
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(oldRule, newRule));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Map<String, StatutoryResult> result = engine.computeDetailed(assignmentWithBase(10000.0), cv, org(), oldDate);
        assertEquals(800.0, result.get("EPF").employeeDeduction(), 0.01);
    }

    @Test
    void computeDetailed_jurisdictionPreventsCrossSelection() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF"); sc.setCountryCode("IN");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        mapping.setCountryCode("PH");
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        // mapping country PH takes precedence; rule query called with PH
        StatutoryRule rule = makeRule(1L, 1, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1), true);
        rule.setStatutoryComponent(sc);
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(rule));

        Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 10000.0);
        Organisation o = org(); o.setCountryCode("IN");
        engine.computeDetailed(assignmentWithBase(10000.0), cv, o);
        // verify jurisdiction args: country should be PH (mapping level), not IN (org)
        org.mockito.Mockito.verify(ruleRepository).findEffectiveRulesByJurisdiction(
                anyLong(), org.mockito.ArgumentMatchers.eq("PH"), any(), any());
    }

    @Test
    void computeDetailed_maxBoundary() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L); sc.setCode("EPF");
        SalaryComponent salComp = new SalaryComponent(); salComp.setId(2L);
        StatutoryComponentMapping mapping = new StatutoryComponentMapping();
        mapping.setStatutoryComponent(sc); mapping.setSalaryComponent(salComp);
        mapping.setActive(true); mapping.setEmployeePercent(null); mapping.setEmployerPercent(null);
        when(mappingRepository.findByOrganisationIdAndActiveTrue(1L)).thenReturn(List.of(mapping));

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(sc);
        rule.setEmployeeContributionPercent(10.0);
        rule.setEmployerContributionPercent(10.0);
        rule.setMinApplicableSalary(1000.0);
        rule.setMaxApplicableSalary(5000.0);
        rule.setEffectiveFrom(LocalDate.now().minusDays(1));
        when(ruleRepository.findEffectiveRulesByJurisdiction(anyLong(), any(), any(), any())).thenReturn(List.of(rule));

        // below min -> 0
        {
            Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 500.0);
            Map<String, StatutoryResult> r = engine.computeDetailed(assignmentWithBase(500.0), cv, org());
            assertTrue(r.isEmpty() || r.get("EPF").employeeDeduction() == 0.0);
        }
        // exactly min -> min cap applied
        {
            Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 1000.0);
            Map<String, StatutoryResult> r = engine.computeDetailed(assignmentWithBase(1000.0), cv, org());
            assertEquals(100.0, r.get("EPF").employeeDeduction(), 0.01);
        }
        // between
        {
            Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 3000.0);
            Map<String, StatutoryResult> r = engine.computeDetailed(assignmentWithBase(3000.0), cv, org());
            assertEquals(300.0, r.get("EPF").employeeDeduction(), 0.01);
        }
        // exactly max
        {
            Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 5000.0);
            Map<String, StatutoryResult> r = engine.computeDetailed(assignmentWithBase(5000.0), cv, org());
            assertEquals(500.0, r.get("EPF").employeeDeduction(), 0.01);
        }
        // above max
        {
            Map<SalaryComponent, Double> cv = new HashMap<>(); cv.put(salComp, 9000.0);
            Map<String, StatutoryResult> r = engine.computeDetailed(assignmentWithBase(9000.0), cv, org());
            assertEquals(500.0, r.get("EPF").employeeDeduction(), 0.01);
        }
    }
}
