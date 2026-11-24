package com.sellspark.SellsHRMS.controller.api.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.SalarySlip;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalarySlipRepository;
import com.sellspark.SellsHRMS.service.files.FileStorageService;
import com.sellspark.SellsHRMS.service.impl.payroll.SalarySlipServiceImpl;

@ExtendWith(MockitoExtension.class)
class PayslipRestControllerSelfAccessTest {

    @Mock
    private SalarySlipServiceImpl slipService;

    @Mock
    private SalarySlipRepository slipRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private PayslipRestController controller;

    @Test
    void employeeCanReadOwnSlips() {
        Employee employee = employee(10L, 1L);
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(slipService.getAllByEmployee(10L)).thenReturn(List.of());

        ResponseEntity<?> response = controller.getAllForEmployee(10L, principal("EMPLOYEE", 1L, 10L));

        assertEquals(true, ((Map<?, ?>) response.getBody()).get("success"));
        verify(slipService).getAllByEmployee(10L);
    }

    @Test
    void employeeCannotReadAnotherEmployeesSlips() {
        Employee employee = employee(11L, 1L);
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));

        assertThrows(AccessDeniedException.class,
                () -> controller.getAllForEmployee(11L, principal("EMPLOYEE", 1L, 10L)));
        verifyNoInteractions(slipService);
    }

    @Test
    void orgAdminCanReadSameOrganisationSlips() {
        Employee employee = employee(11L, 1L);
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
        when(slipService.getAllByEmployee(11L)).thenReturn(List.of());

        controller.getAllForEmployee(11L, principal("ORG_ADMIN", 1L, null));

        verify(slipService).getAllByEmployee(11L);
    }

    @Test
    void accountantCanReadSameOrganisationSlips() {
        Employee employee = employee(11L, 1L);
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
        when(slipService.getAllByEmployee(11L)).thenReturn(List.of());

        controller.getAllForEmployee(11L, principal("ACCOUNTANT", 1L, null));

        verify(slipService).getAllByEmployee(11L);
    }

    @Test
    void orgAdminCannotReadAnotherOrganisationSlips() {
        Employee employee = employee(11L, 2L);
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));

        assertThrows(AccessDeniedException.class,
                () -> controller.getAllForEmployee(11L, principal("ORG_ADMIN", 1L, null)));
        verifyNoInteractions(slipService);
    }

    @Test
    void superAdminCanReadAnyOrganisationSlips() {
        Employee employee = employee(11L, 2L);
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
        when(slipService.getAllByEmployee(11L)).thenReturn(List.of());

        controller.getAllForEmployee(11L, principal("SUPER_ADMIN", 9L, null));

        verify(slipService).getAllByEmployee(11L);
    }

    @Test
    void employeeCannotReadAnotherEmployeesSlipById() {
        when(slipRepository.findById(5L)).thenReturn(Optional.of(slip(5L, 11L, 1L)));

        assertThrows(AccessDeniedException.class,
                () -> controller.getSlip(5L, principal("EMPLOYEE", 1L, 10L)));
        verifyNoInteractions(slipService);
    }

    @Test
    void employeeCannotDownloadAnotherEmployeesPayslipPdf() {
        when(slipRepository.findById(5L)).thenReturn(Optional.of(slip(5L, 11L, 1L)));

        assertThrows(AccessDeniedException.class,
                () -> controller.downloadPayslipPdf(5L, principal("EMPLOYEE", 1L, 10L)));
    }

    @Test
    void employeeCannotGenerateAnotherEmployeesPayslipPdf() {
        when(slipRepository.findById(5L)).thenReturn(Optional.of(slip(5L, 11L, 1L)));

        assertThrows(AccessDeniedException.class,
                () -> controller.generatePdf(5L, 1L, principal("EMPLOYEE", 1L, 10L)));
        verifyNoInteractions(slipService);
    }

    private Employee employee(Long id, Long organisationId) {
        return Employee.builder()
                .id(id)
                .organisation(Organisation.builder().id(organisationId).build())
                .build();
    }

    private SalarySlip slip(Long id, Long employeeId, Long organisationId) {
        return SalarySlip.builder()
                .id(id)
                .employee(employee(employeeId, organisationId))
                .organisation(Organisation.builder().id(organisationId).build())
                .build();
    }

    private UserPrincipal principal(String role, Long organisationId, Long employeeId) {
        return UserPrincipal.builder()
                .id(99L)
                .systemRole(role)
                .organisationId(organisationId)
                .employeeId(employeeId)
                .build();
    }
}
