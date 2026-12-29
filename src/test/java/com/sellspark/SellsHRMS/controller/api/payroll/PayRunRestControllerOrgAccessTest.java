package com.sellspark.SellsHRMS.controller.api.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.payroll.PayRunDTO;
import com.sellspark.SellsHRMS.entity.payroll.PayRun;
import com.sellspark.SellsHRMS.entity.payroll.PayRun.PayRunStatus;
import com.sellspark.SellsHRMS.service.payroll.PayRunService;
import com.sellspark.SellsHRMS.service.payroll.PayrollCalculationService;

@ExtendWith(MockitoExtension.class)
class PayRunRestControllerOrgAccessTest {

    @Mock
    private PayRunService payRunService;

    @Mock
    private PayrollCalculationService payrollCalculationService;

    @InjectMocks
    private PayRunRestController controller;

    @Test
    void processPayRun_sameOrg_succeeds() {
        PayRunDTO payRun = PayRunDTO.builder()
                .id(1L)
                .organisationId(1L)
                .startDate(java.time.LocalDate.now())
                .endDate(java.time.LocalDate.now().plusMonths(1))
                .status(PayRunStatus.READY)
                .build();

        when(payRunService.getPayRun(1L)).thenReturn(payRun);
        when(payrollCalculationService.runPayroll(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        ResponseEntity<List<com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO>> response =
                controller.process(1L, principal("ORG_ADMIN", 1L, null));

        assertEquals(200, response.getStatusCode().value());
        verify(payrollCalculationService).runPayroll(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void processPayRun_differentOrg_throwsAccessDenied() {
        PayRunDTO payRun = PayRunDTO.builder()
                .id(1L)
                .organisationId(2L)
                .startDate(java.time.LocalDate.now())
                .endDate(java.time.LocalDate.now().plusMonths(1))
                .status(PayRunStatus.READY)
                .build();

        when(payRunService.getPayRun(1L)).thenReturn(payRun);

        assertThrows(AccessDeniedException.class,
                () -> controller.process(1L, principal("ORG_ADMIN", 1L, null)));
        verifyNoInteractions(payrollCalculationService);
    }

    @Test
    void processPayRun_superAdmin_succeeds() {
        PayRunDTO payRun = PayRunDTO.builder()
                .id(1L)
                .organisationId(2L)
                .startDate(java.time.LocalDate.now())
                .endDate(java.time.LocalDate.now().plusMonths(1))
                .status(PayRunStatus.READY)
                .build();

        when(payRunService.getPayRun(1L)).thenReturn(payRun);
        when(payrollCalculationService.runPayroll(org.mockito.ArgumentMatchers.eq(2L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        ResponseEntity<List<com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO>> response =
                controller.process(1L, principal("SUPER_ADMIN", 9L, null));

        assertEquals(200, response.getStatusCode().value());
    }

    @Test
    void processPayRun_nonReadyStatus_throwsIllegalState() {
        PayRunDTO payRun = PayRunDTO.builder()
                .id(1L)
                .organisationId(1L)
                .startDate(java.time.LocalDate.now())
                .endDate(java.time.LocalDate.now().plusMonths(1))
                .status(PayRunStatus.COMPLETED)
                .build();

        when(payRunService.getPayRun(1L)).thenReturn(payRun);

        assertThrows(IllegalStateException.class,
                () -> controller.process(1L, principal("ORG_ADMIN", 1L, null)));
        verifyNoInteractions(payrollCalculationService);
    }

    @Test
    void getByOrg_sameOrg_succeeds() {
        when(payRunService.getPayRuns(1L)).thenReturn(List.of());

        ResponseEntity<List<PayRunDTO>> response =
                controller.getByOrg(1L, principal("ORG_ADMIN", 1L, null));

        assertEquals(200, response.getStatusCode().value());
        verify(payRunService).getPayRuns(1L);
    }

    @Test
    void getByOrg_differentOrg_throwsAccessDenied() {
        assertThrows(AccessDeniedException.class,
                () -> controller.getByOrg(2L, principal("ORG_ADMIN", 1L, null)));
        verifyNoInteractions(payRunService);
    }

    @Test
    void getByOrg_superAdmin_succeeds() {
        when(payRunService.getPayRuns(2L)).thenReturn(List.of());

        ResponseEntity<List<PayRunDTO>> response =
                controller.getByOrg(2L, principal("SUPER_ADMIN", 9L, null));

        assertEquals(200, response.getStatusCode().value());
        verify(payRunService).getPayRuns(2L);
    }

    @Test
    void processPayRun_nullPrincipal_succeeds() {
        PayRunDTO payRun = PayRunDTO.builder()
                .id(1L)
                .organisationId(1L)
                .startDate(java.time.LocalDate.now())
                .endDate(java.time.LocalDate.now().plusMonths(1))
                .status(PayRunStatus.READY)
                .build();

        when(payRunService.getPayRun(1L)).thenReturn(payRun);
        when(payrollCalculationService.runPayroll(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        ResponseEntity<List<com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO>> response =
                controller.process(1L, null);

        assertEquals(200, response.getStatusCode().value());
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