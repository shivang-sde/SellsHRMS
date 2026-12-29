package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.EmployeeSalaryAssignment;
import com.sellspark.SellsHRMS.entity.payroll.SalaryStructure;
import com.sellspark.SellsHRMS.service.impl.payroll.StatutoryComputationEngineImpl.StatutoryResult;
import com.sellspark.SellsHRMS.service.payroll.PayrollCalculationService;
import com.sellspark.SellsHRMS.service.payroll.StatutoryComputationEngineService;

@ExtendWith(MockitoExtension.class)
class EmployeeSalaryAssignmentServiceImplBaselineTest {

    @Mock
    private PayrollCalculationService payrollCalculationService;
    @Mock
    private StatutoryComputationEngineService statutoryEngine;

    private EmployeeSalaryAssignmentServiceImpl service() {
        return new EmployeeSalaryAssignmentServiceImpl(
                null, payrollCalculationService, statutoryEngine,
                null, null, null, null, new ObjectMapper());
    }

    private EmployeeSalaryAssignment assignment(LocalDate effectiveFrom) {
        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setBasePay(10000.0);
        assignment.setEffectiveFrom(effectiveFrom);
        assignment.setOrganisation(new Organisation());
        SalaryStructure structure = new SalaryStructure();
        structure.setComponents(new ArrayList<>());
        assignment.setSalaryStructure(structure);
        return assignment;
    }

    private LocalDate capturedProcessingDate() {
        ArgumentCaptor<LocalDate> date = ArgumentCaptor.forClass(LocalDate.class);
        verify(statutoryEngine).computeDetailed(any(), anyMap(), any(), date.capture());
        return date.getValue();
    }

    @Test
    void explicitProcessingDateIsPreferredOverEffectiveFrom() {
        LocalDate effectiveFrom = LocalDate.of(2024, 4, 1);
        LocalDate explicitDate = LocalDate.of(2025, 1, 15);
        EmployeeSalaryAssignment assignment = assignment(effectiveFrom);
        when(statutoryEngine.computeDetailed(any(), anyMap(), any(), any()))
                .thenReturn(Map.<String, StatutoryResult>of());

        service().calculateAndSetBaseline(assignment, explicitDate);

        verify(statutoryEngine).computeDetailed(eq(assignment), anyMap(),
                eq(assignment.getOrganisation()), eq(explicitDate));
    }

    @Test
    void explicitProcessingDateWorksWhenEffectiveFromIsNull() {
        LocalDate explicitDate = LocalDate.of(2025, 2, 1);
        EmployeeSalaryAssignment assignment = assignment(null);
        when(statutoryEngine.computeDetailed(any(), anyMap(), any(), any()))
                .thenReturn(Map.<String, StatutoryResult>of());

        service().calculateAndSetBaseline(assignment, explicitDate);

        assertEquals(explicitDate, capturedProcessingDate());
    }

    @Test
    void effectiveFromIsUsedWhenExplicitDateIsNull() {
        LocalDate effectiveFrom = LocalDate.of(2024, 5, 1);
        EmployeeSalaryAssignment assignment = assignment(effectiveFrom);
        when(statutoryEngine.computeDetailed(any(), anyMap(), any(), any()))
                .thenReturn(Map.<String, StatutoryResult>of());

        service().calculateAndSetBaseline(assignment, null);

        assertEquals(effectiveFrom, capturedProcessingDate());
    }

    @Test
    void singleArgCallerUsesEffectiveFrom() {
        LocalDate effectiveFrom = LocalDate.of(2024, 6, 1);
        EmployeeSalaryAssignment assignment = assignment(effectiveFrom);
        when(statutoryEngine.computeDetailed(any(), anyMap(), any(), any()))
                .thenReturn(Map.<String, StatutoryResult>of());

        service().calculateAndSetBaseline(assignment);

        assertEquals(effectiveFrom, capturedProcessingDate());
    }

    @Test
    void nullProcessingDateAndEffectiveFromFailClearly() {
        EmployeeSalaryAssignment assignment = assignment(null);

        IllegalArgumentException oneArg = assertThrows(IllegalArgumentException.class,
                () -> service().calculateAndSetBaseline(assignment));
        assertTrue(oneArg.getMessage().contains("processing date"));

        IllegalArgumentException twoArg = assertThrows(IllegalArgumentException.class,
                () -> service().calculateAndSetBaseline(assignment, null));
        assertTrue(twoArg.getMessage().contains("processing date"));

        verifyNoInteractions(statutoryEngine);
    }
}
