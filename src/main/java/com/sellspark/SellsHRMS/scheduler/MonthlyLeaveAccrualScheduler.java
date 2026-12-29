package com.sellspark.SellsHRMS.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveMonthlyAccrualService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Opt-in monthly accrual trigger. Disabled by default and never runs on
 * startup. Each organisation is isolated; one failure never blocks the rest.
 * The service, not this scheduler, resolves the organisation timezone and
 * latest completed period and never catches up older missed periods.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "leave.accrual.scheduler", name = "enabled", havingValue = "true")
public class MonthlyLeaveAccrualScheduler {

    private final OrganisationRepository organisationRepository;
    private final LeaveMonthlyAccrualService accrualService;

    @Scheduled(cron = "${leave.accrual.scheduler.cron:0 0 12 1 * *}", zone = "UTC")
    public void runMonthlyAccrual() {
        log.info("[LEAVE_ACCRUAL_SCHEDULER_STARTED] trigger=UTC_CRON");
        for (Organisation org : organisationRepository.findByIsActiveTrue()) {
            try {
                LeaveAccrualRunResultDTO result = accrualService.executeScheduled(org.getId());
                String event = switch (result.getOutcome()) {
                    case COMPLETED -> "LEAVE_ACCRUAL_COMPLETED";
                    case ALREADY_COMPLETED -> "LEAVE_ACCRUAL_ALREADY_COMPLETED";
                    case PROCESSING -> "LEAVE_ACCRUAL_PROCESSING";
                    case FAILED -> "LEAVE_ACCRUAL_FAILED";
                };
                log.info("[{}] orgId={} leaveYear={} period={} runId={} outcome={} trigger=SCHEDULED "
                                + "eligible={} credited={} total={}",
                        event, org.getId(), result.getLeaveYear(), result.getPeriod(), result.getRunId(),
                        result.getOutcome(), result.getEligibleRowCount(), result.getCreditedRowCount(),
                        result.getTotalCredited());
            } catch (Exception exception) {
                log.error("[LEAVE_ACCRUAL_FAILED] orgId={} trigger=SCHEDULED failureCategory={} message={}",
                        org.getId(), exception.getClass().getSimpleName(),
                        exception.getMessage() != null ? exception.getMessage().replaceAll("\\s+", " ") : "");
                log.info("[LEAVE_ACCRUAL_SCHEDULER_SKIPPED] orgId={} reason=ORGANISATION_FAILED");
            }
        }
        log.info("[LEAVE_ACCRUAL_SCHEDULER_FINISHED] trigger=UTC_CRON");
    }
}
