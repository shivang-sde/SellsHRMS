package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.payroll.StructureUpdatePreviewDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.EmployeeSalaryAssignment;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.payroll.EmployeeSalaryAssignmentRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalaryComponentRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalaryStructureRepository;
import com.sellspark.SellsHRMS.service.payroll.EmployeeSalaryAssignmentService;

@ExtendWith(MockitoExtension.class)
class SalaryStructureServiceImplPreviewImpactTest {

    @Mock
    private SalaryStructureRepository structureRepository;
    @Mock
    private SalaryComponentRepository componentRepository;
    @Mock
    private OrganisationRepository organisationRepository;
    @Mock
    private EmployeeSalaryAssignmentRepository assignmentRepository;
    @Mock
    private EmployeeSalaryAssignmentService assignmentService;

    @Test
    void previewImpact_simulationCloneKeepsEffectiveFrom() {
        LocalDate effectiveFrom = LocalDate.of(2024, 4, 1);
        Employee employee = new Employee();
        employee.setFirstName("Test");
        employee.setLastName("Employee");

        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setBasePay(10000.0);
        assignment.setMonthlyGrossTarget(11000.0);
        assignment.setEmployee(employee);
        assignment.setOrganisation(new Organisation());
        assignment.setEffectiveFrom(effectiveFrom);

        when(assignmentRepository.findBySalaryStructureIdAndActiveTrue(10L))
                .thenReturn(List.of(assignment));
        when(componentRepository.findAllById(List.of(20L)))
                .thenReturn(List.of(new SalaryComponent()));
        doAnswer(invocation -> {
            EmployeeSalaryAssignment clone = invocation.getArgument(0);
            assertNotSame(assignment, clone);
            clone.setMonthlyGrossTarget(12000.0);
            return null;
        }).when(assignmentService).calculateAndSetBaseline(any(EmployeeSalaryAssignment.class));

        SalaryStructureServiceImpl service = new SalaryStructureServiceImpl(
                structureRepository, componentRepository, organisationRepository,
                assignmentRepository, assignmentService);

        StructureUpdatePreviewDTO preview = service.previewImpact(10L, List.of(20L));

        ArgumentCaptor<EmployeeSalaryAssignment> cloneCaptor =
                ArgumentCaptor.forClass(EmployeeSalaryAssignment.class);
        verify(assignmentService).calculateAndSetBaseline(cloneCaptor.capture());
        assertEquals(effectiveFrom, cloneCaptor.getValue().getEffectiveFrom());
        assertEquals(11000.0, preview.getCurrentTotalMonthlyGross(), 0.001);
        assertEquals(12000.0, preview.getNewTotalMonthlyGross(), 0.001);
        assertEquals(1000.0, preview.getDifference(), 0.001);
    }
}
