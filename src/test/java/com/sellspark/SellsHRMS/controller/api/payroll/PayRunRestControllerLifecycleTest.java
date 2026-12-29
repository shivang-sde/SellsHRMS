package com.sellspark.SellsHRMS.controller.api.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.payroll.PayRunDTO;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.PayRun;
import com.sellspark.SellsHRMS.entity.payroll.PayRun.PayRunStatus;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.payroll.PayRunRepository;
import com.sellspark.SellsHRMS.service.payroll.PayrollCalculationService;
import com.sellspark.SellsHRMS.service.impl.payroll.PayRunServiceImpl;

@ExtendWith(MockitoExtension.class)
class PayRunRestControllerLifecycleTest {

    @Mock
    private OrganisationRepository organisationRepository;

    @Mock
    private PayRunRepository payRunRepository;

    @Mock
    private PayrollCalculationService payrollCalculationService;

    @InjectMocks
    private PayRunServiceImpl payRunService;

    private PayRun payRunReady;
    private PayRun payRunCompleted;
    private PayRun payRunFailed;

    @BeforeEach
    void setUp() {
        payRunReady = PayRun.builder()
                .id(1L)
                .organisation(Organisation.builder().id(1L).build())
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusMonths(1))
                .month(1)
                .year(2026)
                .periodLabel("JANUARY 2026")
                .status(PayRunStatus.READY)
                .build();

        payRunCompleted = PayRun.builder()
                .id(2L)
                .organisation(Organisation.builder().id(1L).build())
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusMonths(1))
                .month(1)
                .year(2026)
                .periodLabel("JANUARY 2026")
                .status(PayRunStatus.COMPLETED)
                .build();

        payRunFailed = PayRun.builder()
                .id(3L)
                .organisation(Organisation.builder().id(1L).build())
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusMonths(1))
                .month(1)
                .year(2026)
                .periodLabel("JANUARY 2026")
                .status(PayRunStatus.FAILED)
                .build();

    }

    private void stubRunPayroll() {
        when(payrollCalculationService.runPayroll(anyLong(), any())).thenAnswer(invocation -> {
            return List.of();
        });
    }

    @Test
    void processPayRun_readyStatus_succeeds() {
        stubRunPayroll();
        when(payRunRepository.findById(1L)).thenReturn(Optional.of(payRunReady));
        when(payRunRepository.save(payRunReady)).thenReturn(payRunReady);

        PayRunDTO result = payRunService.processPayRun(1L);

        assertEquals(PayRunStatus.COMPLETED, result.getStatus());
    }

    @Test
    void processPayRun_completedStatus_throwsException() {
        when(payRunRepository.findById(2L)).thenReturn(Optional.of(payRunCompleted));

        assertThrows(IllegalStateException.class,
                () -> payRunService.processPayRun(2L));
    }

    @Test
    void processPayRun_failedStatus_throwsException() {
        when(payRunRepository.findById(3L)).thenReturn(Optional.of(payRunFailed));

        assertThrows(IllegalStateException.class,
                () -> payRunService.processPayRun(3L));
    }

    @Test
    void getPayRuns_returnsList() {
        when(payRunRepository.findByOrganisation_IdOrderByStartDateDesc(1L))
                .thenReturn(List.of(payRunReady));

        List<PayRunDTO> result = payRunService.getPayRuns(1L);

        assertEquals(1, result.size());
    }
}