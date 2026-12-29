package com.sellspark.SellsHRMS.scheduler;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO.Outcome;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.RunStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.TriggerSource;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveMonthlyAccrualService;

class MonthlyLeaveAccrualSchedulerTest {

    @Test
    void schedulerBeanIsAbsentUnlessExplicitlyEnabled() {
        // application.yml defaults leave.accrual.scheduler.enabled to false; an
        // absent property must behave the same way.
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withBean(OrganisationRepository.class, () -> mock(OrganisationRepository.class))
                .withBean(LeaveMonthlyAccrualService.class, () -> mock(LeaveMonthlyAccrualService.class))
                .withUserConfiguration(MonthlyLeaveAccrualScheduler.class);

        runner.run(context -> assertNull(context.getBeanProvider(MonthlyLeaveAccrualScheduler.class).getIfAvailable()));
        runner.withPropertyValues("leave.accrual.scheduler.enabled=false")
                .run(context -> assertNull(
                        context.getBeanProvider(MonthlyLeaveAccrualScheduler.class).getIfAvailable()));
        runner.withPropertyValues("leave.accrual.scheduler.enabled=true")
                .run(context -> assertNotNull(
                        context.getBeanProvider(MonthlyLeaveAccrualScheduler.class).getIfAvailable()));
    }

    @Test
    void schedulerIsolatesOrganisationFailureAndContinuesWithRemainingOrganisations() {
        OrganisationRepository organisationRepository = mock(OrganisationRepository.class);
        LeaveMonthlyAccrualService accrualService = mock(LeaveMonthlyAccrualService.class);
        Organisation first = organisation(1L);
        Organisation second = organisation(2L);
        when(organisationRepository.findByIsActiveTrue()).thenReturn(List.of(first, second));
        when(accrualService.executeScheduled(1L)).thenThrow(new IllegalStateException("org one failed"));
        when(accrualService.executeScheduled(2L)).thenReturn(result(2L));

        new MonthlyLeaveAccrualScheduler(organisationRepository, accrualService).runMonthlyAccrual();

        verify(accrualService).executeScheduled(1L);
        verify(accrualService).executeScheduled(2L);
    }

    private Organisation organisation(Long id) {
        return Organisation.builder().id(id).name("Org " + id).timeZone("UTC").isActive(true).build();
    }

    private LeaveAccrualRunResultDTO result(Long orgId) {
        return LeaveAccrualRunResultDTO.builder()
                .runId(10L)
                .organisationId(orgId)
                .leaveYear("LY2026-27")
                .period("2026-10")
                .periodStart(LocalDate.of(2026, 10, 1))
                .periodEnd(LocalDate.of(2026, 10, 31))
                .status(RunStatus.COMPLETED)
                .outcome(Outcome.COMPLETED)
                .triggerSource(TriggerSource.SCHEDULED)
                .eligibleRowCount(1)
                .creditedRowCount(1)
                .totalCredited(new BigDecimal("1.50"))
                .totalCreditedDisplay("1.5")
                .startedAt(LocalDateTime.of(2026, 11, 1, 1, 15))
                .completedAt(LocalDateTime.of(2026, 11, 1, 1, 15))
                .message("completed")
                .build();
    }
}
