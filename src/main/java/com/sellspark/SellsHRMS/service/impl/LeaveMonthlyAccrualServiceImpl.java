package com.sellspark.SellsHRMS.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualPreviewRowDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO.Outcome;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance.BalanceStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualDetail;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.RunStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.TriggerSource;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.LeaveType.AccrualMethod;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.LeaveAccrualDetailRepository;
import com.sellspark.SellsHRMS.repository.LeaveAccrualRunRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveMonthlyAccrualService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator.AccrualInput;
import com.sellspark.SellsHRMS.util.LeaveAccrualCalculator.MonthlyAccrualResult;
import com.sellspark.SellsHRMS.util.LeaveYearUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Safe, idempotent monthly leave accrual.
 *
 * <p>The run reservation, posting and failure update use separate transactions:
 * the reservation commits the PROCESSING row (DB-unique per organisation/leave
 * year/period), posting credits all eligible balances and audit rows atomically
 * with the COMPLETED transition, and a posting failure rolls back every balance
 * and audit row before a separate transaction records FAILED. If a process
 * crashes while PROCESSING, an operator must verify no detail rows exist for the
 * run and mark it FAILED before retrying; see the Phase B report recovery
 * protocol.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveMonthlyAccrualServiceImpl implements LeaveMonthlyAccrualService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final DateTimeFormatter PERIOD_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM")
            .withResolverStyle(ResolverStyle.STRICT);

    private final OrganisationRepository organisationRepository;
    private final OrganisationPolicyRepository organisationPolicyRepository;
    private final EmployeeLeaveBalanceRepository balanceRepository;
    private final LeaveAccrualRunRepository runRepository;
    private final LeaveAccrualDetailRepository detailRepository;
    private final LeaveBalanceGuard balanceGuard;
    private final Clock clock;
    private final PlatformTransactionManager transactionManager;

    @Override
    @Transactional(readOnly = true)
    public LeaveAccrualPreviewDTO preview(Long organisationId, String period) {
        requireOrganisationId(organisationId);
        Organisation organisation = requireOrganisation(organisationId);
        OrganisationPolicy policy = requirePolicy(organisation);
        ZoneId zone = resolveZone(organisation);
        String normalizedPeriod = normalizePeriod(period);
        PeriodContext context = resolvePeriod(normalizedPeriod, LeaveYearUtil.startMonth(policy),
                LocalDate.now(clock.withZone(zone)));

        List<EmployeeLeaveBalance> balances = balanceRepository.findAccruable(
                organisationId, context.leaveYear(), BalanceStatus.ACTIVE,
                Employee.EmployeeStatus.ACTIVE, AccrualMethod.MONTHLY);
        List<Candidate> candidates = evaluate(context, balances);
        return buildPreview(organisation, context, candidates);
    }

    @Override
    public LeaveAccrualRunResultDTO executeManual(Long organisationId, String period, AdjustmentActor actor) {
        requireAccrualAdmin(actor);
        requireOrganisationId(organisationId);
        String normalizedPeriod = normalizePeriod(period);
        return execute(organisationId, normalizedPeriod, TriggerSource.MANUAL, actor);
    }

    @Override
    public LeaveAccrualRunResultDTO executeScheduled(Long organisationId) {
        requireOrganisationId(organisationId);
        Organisation organisation = requireOrganisation(organisationId);
        ZoneId zone = resolveZone(organisation);
        String period = YearMonth.from(LocalDate.now(clock.withZone(zone))).minusMonths(1).toString();
        return execute(organisationId, period, TriggerSource.SCHEDULED, null);
    }

    private LeaveAccrualRunResultDTO execute(Long organisationId, String period, TriggerSource source,
            AdjustmentActor actor) {
        Claim claim;
        try {
            claim = inNewTransaction(false, status -> reserve(organisationId, period, source, actor));
        } catch (DataIntegrityViolationException exception) {
            // Defensive fallback for the DB-enforced unique key if two callers ever
            // race past the organisation lock. Never retry a unique conflict here.
            LeaveAccrualRun existing = runRepository.findByOrganisationIdAndPeriod(organisationId, period)
                    .orElseThrow(() -> exception);
            Outcome outcome = switch (existing.getStatus()) {
                case COMPLETED -> Outcome.ALREADY_COMPLETED;
                case PROCESSING -> Outcome.PROCESSING;
                case FAILED -> Outcome.FAILED;
            };
                                String resolvedEvent = switch (existing.getStatus()) {
                        case COMPLETED -> "LEAVE_ACCRUAL_ALREADY_COMPLETED";
                        case PROCESSING -> "LEAVE_ACCRUAL_PROCESSING";
                        case FAILED -> "LEAVE_ACCRUAL_FAILED";
                    };
                    log.info("[{}] orgId={} leaveYear={} period={} runId={} outcome={} trigger={}",
                            resolvedEvent, organisationId, existing.getLeaveYear(), existing.getPeriod(),
                            existing.getId(), existing.getStatus(), existing.getTriggerSource());
            return toResult(existing, outcome);
        }

        if (!claim.process()) {
            log.info("Monthly leave accrual org={} year={} period={} run={} outcome={}",
                    organisationId, claim.run().getLeaveYear(), claim.run().getPeriod(), claim.run().getId(),
                    claim.outcome());
            return toResult(claim.run(), claim.outcome());
        }

        try {
            LeaveAccrualRun completed = inNewTransaction(false, status -> post(organisationId, claim.run().getId()));
            Outcome outcome = completed.getStatus() == RunStatus.COMPLETED
                    ? Outcome.COMPLETED
                    : completed.getStatus() == RunStatus.PROCESSING ? Outcome.PROCESSING : Outcome.FAILED;
            return toResult(completed, outcome);
        } catch (Exception exception) {
            log.error("[LEAVE_ACCRUAL_FAILED] orgId={} leaveYear={} period={} runId={} outcome=FAILED "
                            + "trigger={} failureCategory={} message={}",
                    organisationId, claim.run().getLeaveYear(), claim.run().getPeriod(), claim.run().getId(),
                    claim.run().getTriggerSource(), exception.getClass().getSimpleName(),
                    exception.getMessage() != null ? exception.getMessage().replaceAll("\\s+", " ") : "");
            LeaveAccrualRun failed = markFailed(claim.run().getId(), exception);
            if (failed == null) {
                return toResult(claim.run(), Outcome.PROCESSING);
            }
            return toResult(failed, Outcome.FAILED);
        }
    }

    private Claim reserve(Long organisationId, String period, TriggerSource source, AdjustmentActor actor) {
        Organisation organisation = organisationRepository.findByIdForUpdate(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
        OrganisationPolicy policy = requirePolicy(organisation);
        ZoneId zone = resolveZone(organisation);
        PeriodContext context = resolvePeriod(period, LeaveYearUtil.startMonth(policy),
                LocalDate.now(clock.withZone(zone)));
        LocalDateTime now = LocalDateTime.now(clock);

        LeaveAccrualRun existing = runRepository.findByOrganisationIdAndPeriod(organisationId, period)
                .orElse(null);
        if (existing != null) {
            if (!context.leaveYear().equals(existing.getLeaveYear())) {
                throw new InvalidOperationException("An accrual run already exists for period " + period
                        + " under leave year " + existing.getLeaveYear() + ".");
            }
            switch (existing.getStatus()) {
                case COMPLETED:
                    return new Claim(existing, false, Outcome.ALREADY_COMPLETED);
                case PROCESSING:
                    return new Claim(existing, false, Outcome.PROCESSING);
                case FAILED:
                    LeaveAccrualRun locked = runRepository.findByIdForUpdate(existing.getId())
                            .orElseThrow(() -> new IllegalStateException("Accrual run disappeared before retry."));
                    resetForAttempt(locked, source, actor, now);
                    LeaveAccrualRun saved = runRepository.saveAndFlush(locked);
                    log.info("[LEAVE_ACCRUAL_STARTED] orgId={} leaveYear={} period={} runId={} trigger={}",
                            organisationId, saved.getLeaveYear(), saved.getPeriod(), saved.getId(), source);
                    return new Claim(saved, true, null);
            }
        }

        LeaveAccrualRun run = LeaveAccrualRun.builder()
                .organisationId(organisationId)
                .leaveYear(context.leaveYear())
                .period(context.period())
                .periodStart(context.periodStart())
                .periodEnd(context.periodEnd())
                .status(RunStatus.PROCESSING)
                .triggerSource(source)
                .initiatedByUserId(actor != null ? actor.userId() : null)
                .initiatedByName(actor != null ? actor.name() : null)
                .eligibleRowCount(0)
                .creditedRowCount(0)
                .totalCredited(0.0)
                .startedAt(now)
                .build();
        LeaveAccrualRun saved = runRepository.saveAndFlush(run);
        log.info("Monthly leave accrual started org={} year={} period={} run={} trigger={}",
                organisationId, saved.getLeaveYear(), saved.getPeriod(), saved.getId(), source);
        return new Claim(saved, true, null);
    }

    private LeaveAccrualRun post(Long organisationId, Long runId) {
        Organisation organisation = organisationRepository.findByIdForUpdate(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
        LeaveAccrualRun run = runRepository.findByIdForUpdate(runId)
                .orElseThrow(() -> new IllegalStateException("Accrual run " + runId + " no longer exists."));
        if (run.getStatus() == RunStatus.COMPLETED || run.getStatus() == RunStatus.FAILED) {
            return run;
        }
        if (run.getStatus() != RunStatus.PROCESSING) {
            throw new IllegalStateException("Accrual run " + runId + " is not processable.");
        }

        OrganisationPolicy policy = requirePolicy(organisation);
        int startMonth = LeaveYearUtil.startMonth(policy);
        LocalDate yearStart = LeaveYearUtil.startForDate(run.getPeriodStart(), startMonth);
        String expectedYear = LeaveYearUtil.label(yearStart);
        if (!expectedYear.equals(run.getLeaveYear())) {
            throw new IllegalStateException("Accrual run " + runId + " leave year no longer matches policy.");
        }
        PeriodContext context = new PeriodContext(run.getPeriod(), YearMonth.parse(run.getPeriod()),
                run.getPeriodStart(), run.getPeriodEnd(), run.getLeaveYear(), yearStart,
                LeaveYearUtil.end(yearStart));

        List<EmployeeLeaveBalance> balances = balanceRepository.findAccruableForUpdate(
                organisationId, run.getLeaveYear(), BalanceStatus.ACTIVE,
                Employee.EmployeeStatus.ACTIVE, AccrualMethod.MONTHLY);
        List<Candidate> candidates = evaluate(context, balances);
        LocalDateTime now = LocalDateTime.now(clock);

        BigDecimal totalCredited = ZERO;
        int creditedRows = 0;
        for (Candidate candidate : candidates) {
            EmployeeLeaveBalance balance = candidate.balance();
            BigDecimal credited = candidate.calculation().amount();
            BigDecimal previousAccrued = candidate.previousAccrued();
            BigDecimal newAccrued = normalize(previousAccrued.add(credited));
            BigDecimal previousClosing = amount(balance.getClosingBalance());
            BigDecimal newClosing = normalize(previousClosing.add(credited));

            balance.setAccrued(newAccrued.doubleValue());
            balance.setClosingBalance(newClosing.doubleValue());
            balance.setLastUpdatedOn(now);
            balanceRepository.saveAndFlush(balance);

            balanceGuard.checkBalance(balance).ifPresent(violation -> {
                throw new IllegalStateException(
                        "Leave balance invariant violated after monthly accrual: " + violation.getMessage());
            });

            detailRepository.saveAndFlush(LeaveAccrualDetail.builder()
                    .accrualRunId(run.getId())
                    .organisationId(organisationId)
                    .employeeId(balance.getEmployee().getId())
                    .leaveTypeId(balance.getLeaveType().getId())
                    .employeeLeaveBalanceId(balance.getId())
                    .leaveYear(run.getLeaveYear())
                    .period(run.getPeriod())
                    .periodStart(run.getPeriodStart())
                    .periodEnd(run.getPeriodEnd())
                    .previousAccrued(previousAccrued.doubleValue())
                    .creditedAmount(credited.doubleValue())
                    .newAccrued(newAccrued.doubleValue())
                    .calculationBasis(candidate.calculationBasis())
                    .joiningDate(balance.getEmployee().getDateOfJoining())
                    .annualEntitlement(candidate.annualEntitlement() != null
                            ? candidate.annualEntitlement().doubleValue() : null)
                    .annualCap(candidate.annualCap().doubleValue())
                    .previousClosingBalance(previousClosing.doubleValue())
                    .newClosingBalance(newClosing.doubleValue())
                    .calculatedAt(now)
                    .build());

            totalCredited = normalize(totalCredited.add(credited));
            creditedRows++;
        }

        run.setEligibleRowCount(candidates.size());
        run.setCreditedRowCount(creditedRows);
        run.setTotalCredited(totalCredited.doubleValue());
        run.setStatus(RunStatus.COMPLETED);
        run.setCompletedAt(now);
        run.setFailureInfo(null);
        LeaveAccrualRun completed = runRepository.saveAndFlush(run);
        log.info("[LEAVE_ACCRUAL_COMPLETED] orgId={} leaveYear={} period={} runId={} outcome=COMPLETED "
                        + "trigger={} eligible={} credited={} total={} startedAt={} completedAt={}",
                organisationId, completed.getLeaveYear(), completed.getPeriod(), completed.getId(),
                completed.getTriggerSource(), completed.getEligibleRowCount(), completed.getCreditedRowCount(),
                completed.getTotalCredited(), completed.getStartedAt(), completed.getCompletedAt());
        return completed;
    }

    private LeaveAccrualRun markFailed(Long runId, Exception exception) {
        try {
            return inNewTransaction(false, status -> {
                LeaveAccrualRun run = runRepository.findByIdForUpdate(runId).orElse(null);
                if (run == null || run.getStatus() != RunStatus.PROCESSING) {
                    return run;
                }
                run.setStatus(RunStatus.FAILED);
                run.setEligibleRowCount(0);
                run.setCreditedRowCount(0);
                run.setTotalCredited(0.0);
                run.setCompletedAt(LocalDateTime.now(clock));
                run.setFailureInfo(failureInfo(exception));
                return runRepository.saveAndFlush(run);
            });
        } catch (Exception markingException) {
            log.error("[LEAVE_ACCRUAL_RECOVERY_REQUIRED] runId={} reason=MARK_FAILED_ERROR failureCategory={} message={}",
                    runId, markingException.getClass().getSimpleName(),
                    markingException.getMessage() != null ? markingException.getMessage().replaceAll("\\s+", " ") : "");
            return null;
        }
    }

    private List<Candidate> evaluate(PeriodContext context, List<EmployeeLeaveBalance> balances) {
        List<Candidate> candidates = new ArrayList<>();
        for (EmployeeLeaveBalance balance : balances) {
            Employee employee = balance.getEmployee();
            LeaveType type = balance.getLeaveType();
            if (employee == null || type == null) {
                continue;
            }
            String ineligibility = ineligibilityReason(employee, type, context);
            if (ineligibility != null) {
                log.debug("Skipping monthly accrual balance {}: {}", balance.getId(), ineligibility);
                continue;
            }
            Double rateValue = type.getAccrualRate();
            if (rateValue == null || !Double.isFinite(rateValue) || rateValue <= 0) {
                log.debug("Skipping monthly accrual balance {}: monthly accrual rate is not configured",
                        balance.getId());
                continue;
            }
            BigDecimal rate = BigDecimal.valueOf(rateValue);
            BigDecimal annualCap = effectiveAnnualCap(type, rate);
            BigDecimal previousAccrued = amount(balance.getAccrued());
            if (previousAccrued.signum() < 0) {
                throw new IllegalStateException(
                        "Leave balance " + balance.getId() + " has a negative accrued amount.");
            }
            BigDecimal remaining = annualCap.subtract(previousAccrued);
            if (remaining.signum() <= 0) {
                log.debug("Skipping monthly accrual balance {}: fully capped for the leave year",
                        balance.getId());
                continue;
            }

            MonthlyAccrualResult calculation;
            try {
                calculation = LeaveAccrualCalculator.calculateMonthlyAccrual(AccrualInput.builder()
                        .joiningDate(employee.getDateOfJoining())
                        .accrualPeriodStart(context.periodStart())
                        .accrualPeriodEnd(context.periodEnd())
                        .leaveYearStart(context.leaveYearStart())
                        .leaveYearEnd(context.leaveYearEnd())
                        .accrualMethod(type.getAccrualMethod())
                        .annualEntitlement(annualCap)
                        .monthlyAccrualRate(rate)
                        .eligible(true)
                        .balanceStatus(BalanceStatus.ACTIVE)
                        .alreadyAccruedInLeaveYear(previousAccrued)
                        .build());
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid monthly accrual configuration for leave balance "
                        + balance.getId() + ": " + exception.getMessage(), exception);
            }
            if (calculation.amount().signum() <= 0) {
                log.debug("Skipping monthly accrual balance {}: calculated credit is zero", balance.getId());
                continue;
            }

            BigDecimal annualEntitlement = type.getAnnualLimit() != null
                    ? BigDecimal.valueOf(type.getAnnualLimit()) : null;
            String basis = calculationBasis(type, rate, calculation, previousAccrued, annualCap, remaining);
            candidates.add(new Candidate(balance, previousAccrued, annualEntitlement, annualCap, remaining,
                    calculation, basis));
        }
        return candidates;
    }

    private String ineligibilityReason(Employee employee, LeaveType type, PeriodContext context) {
        if (employee.getDateOfJoining() == null) {
            return "joining date is not recorded";
        }
        if (employee.getDateOfJoining().isAfter(context.periodEnd())) {
            return "employee joined after the accrual period";
        }
        if (employee.getDateOfExit() != null && employee.getDateOfExit().isBefore(context.periodStart())) {
            return "employee exited before the accrual period";
        }
        LeaveType.ApplicableGender applicable = type.getApplicableGender();
        if (applicable != null && applicable != LeaveType.ApplicableGender.ALL
                && (employee.getGender() == null
                        || !applicable.name().equalsIgnoreCase(employee.getGender().name()))) {
            return "leave type is not applicable to the employee's gender";
        }
        if (onProbationDuring(employee, context.periodStart())
                && !Boolean.TRUE.equals(type.getAvailableDuringProbation())) {
            return "leave type is not available during probation";
        }
        return null;
    }

    private boolean onProbationDuring(Employee employee, LocalDate periodStart) {
        if (employee.getServiceStage() == Employee.ServiceStage.PROBATION) {
            return true;
        }
        return employee.getProbationEndDate() != null && employee.getProbationEndDate().isAfter(periodStart);
    }

    /**
     * Existing rollover behaviour treats monthly types without an explicit
     * annual limit as capped by rate x 12; keep that policy boundary unchanged.
     */
    private BigDecimal effectiveAnnualCap(LeaveType type, BigDecimal rate) {
        if (type.getAnnualLimit() != null) {
            return normalize(BigDecimal.valueOf(type.getAnnualLimit()));
        }
        return normalize(rate.multiply(BigDecimal.valueOf(12)));
    }

    private String calculationBasis(LeaveType type, BigDecimal rate, MonthlyAccrualResult calculation,
            BigDecimal previousAccrued, BigDecimal annualCap, BigDecimal remaining) {
        String basis = String.format(Locale.ROOT,
                "MONTHLY rate=%s eligibleDays=%d totalDays=%d gross=%s priorAccrued=%s annualCap=%s remaining=%s; "
                        + "2dp HALF_UP via LeaveAccrualCalculator",
                normalize(rate).toPlainString(), calculation.eligibleDays(), calculation.totalDays(),
                calculation.grossAmount().toPlainString(), previousAccrued.toPlainString(),
                annualCap.toPlainString(), remaining.toPlainString());
        if (type.getAnnualLimit() == null) {
            basis += "; annual limit unset, implicit cap = rate x 12";
        }
        return basis.length() <= 1000 ? basis : basis.substring(0, 1000);
    }

    private LeaveAccrualPreviewDTO buildPreview(Organisation organisation, PeriodContext context,
            List<Candidate> candidates) {
        BigDecimal total = ZERO;
        List<LeaveAccrualPreviewRowDTO> rows = new ArrayList<>();
        for (Candidate candidate : candidates) {
            EmployeeLeaveBalance balance = candidate.balance();
            Employee employee = balance.getEmployee();
            LeaveType type = balance.getLeaveType();
            BigDecimal expected = candidate.calculation().amount();
            BigDecimal projected = normalize(candidate.previousAccrued().add(expected));
            total = normalize(total.add(expected));
            rows.add(LeaveAccrualPreviewRowDTO.builder()
                    .employeeId(employee.getId())
                    .employeeCode(employee.getEmployeeCode())
                    .employeeName(employeeName(employee))
                    .leaveTypeId(type.getId())
                    .leaveTypeName(type.getName())
                    .balanceId(balance.getId())
                    .joiningDate(employee.getDateOfJoining())
                    .existingAccrued(candidate.previousAccrued())
                    .existingAccruedDisplay(display(candidate.previousAccrued()))
                    .annualCap(candidate.annualCap())
                    .annualCapDisplay(display(candidate.annualCap()))
                    .remainingEntitlement(candidate.remainingEntitlement())
                    .remainingEntitlementDisplay(display(candidate.remainingEntitlement()))
                    .expectedCredit(expected)
                    .expectedCreditDisplay(display(expected))
                    .projectedAccrued(projected)
                    .projectedAccruedDisplay(display(projected))
                    .eligibleDays(candidate.calculation().eligibleDays())
                    .totalDays(candidate.calculation().totalDays())
                    .calculationBasis(candidate.calculationBasis())
                    .build());
        }
        int employeeCount = (int) candidates.stream()
                .map(candidate -> candidate.balance().getEmployee().getId()).distinct().count();
        int leaveTypeCount = (int) candidates.stream()
                .map(candidate -> candidate.balance().getLeaveType().getId()).distinct().count();
        return LeaveAccrualPreviewDTO.builder()
                .organisationId(organisation.getId())
                .organisationName(organisation.getName())
                .leaveYear(context.leaveYear())
                .leaveYearStart(context.leaveYearStart())
                .leaveYearEnd(context.leaveYearEnd())
                .period(context.period())
                .periodStart(context.periodStart())
                .periodEnd(context.periodEnd())
                .eligibleRowCount(candidates.size())
                .eligibleEmployeeCount(employeeCount)
                .eligibleLeaveTypeCount(leaveTypeCount)
                .totalProposedCredit(total)
                .totalProposedCreditDisplay(display(total))
                .rows(rows)
                .build();
    }

    private LeaveAccrualRunResultDTO toResult(LeaveAccrualRun run, Outcome outcome) {
        BigDecimal total = amount(run.getTotalCredited());
        String message = switch (outcome) {
            case COMPLETED -> "Monthly leave accrual completed for " + run.getPeriod() + ": "
                    + run.getCreditedRowCount() + " row(s) credited.";
            case ALREADY_COMPLETED -> "Monthly leave accrual for " + run.getPeriod()
                    + " was already completed; no balances were changed.";
            case PROCESSING -> "Monthly leave accrual for " + run.getPeriod()
                    + " is already being processed; no balances were changed by this request.";
            case FAILED -> "Monthly leave accrual for " + run.getPeriod()
                    + " failed and no balances were credited. The run can be retried for the current completed period.";
        };
        return LeaveAccrualRunResultDTO.builder()
                .runId(run.getId())
                .organisationId(run.getOrganisationId())
                .leaveYear(run.getLeaveYear())
                .period(run.getPeriod())
                .periodStart(run.getPeriodStart())
                .periodEnd(run.getPeriodEnd())
                .status(run.getStatus())
                .outcome(outcome)
                .triggerSource(run.getTriggerSource())
                .eligibleRowCount(run.getEligibleRowCount() != null ? run.getEligibleRowCount() : 0)
                .creditedRowCount(run.getCreditedRowCount() != null ? run.getCreditedRowCount() : 0)
                .totalCredited(total)
                .totalCreditedDisplay(display(total))
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .initiatedByUserId(run.getInitiatedByUserId())
                .initiatedByName(run.getInitiatedByName())
                .message(message)
                .build();
    }

    private PeriodContext resolvePeriod(String period, int startMonth, LocalDate today) {
        YearMonth requested = YearMonth.parse(period, PERIOD_FORMAT);
        YearMonth latestCompleted = YearMonth.from(today).minusMonths(1);
        if (!requested.equals(latestCompleted)) {
            throw new InvalidOperationException("Only the latest completed calendar month (" + latestCompleted
                    + ") can be accrued; period " + period + " is not eligible. Retroactive and future periods "
                    + "are not supported.");
        }
        LocalDate periodStart = requested.atDay(1);
        LocalDate periodEnd = requested.atEndOfMonth();
        LocalDate leaveYearStart = LeaveYearUtil.startForDate(periodStart, startMonth);
        LocalDate leaveYearEnd = LeaveYearUtil.end(leaveYearStart);
        if (periodStart.isBefore(leaveYearStart) || periodEnd.isAfter(leaveYearEnd)) {
            throw new InvalidOperationException("Accrual period " + period + " crosses a leave-year boundary.");
        }
        return new PeriodContext(period, requested, periodStart, periodEnd,
                LeaveYearUtil.label(leaveYearStart), leaveYearStart, leaveYearEnd);
    }

    private String normalizePeriod(String period) {
        if (period == null || period.isBlank()) {
            throw new InvalidOperationException("An accrual period in YYYY-MM format is required.");
        }
        String trimmed = period.trim();
        try {
            return YearMonth.parse(trimmed, PERIOD_FORMAT).toString();
        } catch (DateTimeParseException exception) {
            throw new InvalidOperationException("Unsupported accrual period '" + period + "'. Use YYYY-MM.");
        }
    }

    private String failureInfo(Exception exception) {
        String message = exception.getClass().getSimpleName();
        if (exception.getMessage() != null && !exception.getMessage().isBlank()) {
            message += ": " + exception.getMessage();
        }
        String normalized = message.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
    }

    private Organisation requireOrganisation(Long organisationId) {
        return organisationRepository.findById(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
    }

    private OrganisationPolicy requirePolicy(Organisation organisation) {
        return organisationPolicyRepository.findByOrganisation(organisation)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId",
                        organisation.getId()));
    }

    private void requireOrganisationId(Long organisationId) {
        if (organisationId == null) {
            throw new AccessDeniedException("No organisation is selected for this session.");
        }
    }

    private void requireAccrualAdmin(AdjustmentActor actor) {
        if (actor == null) {
            throw new AccessDeniedException("Only organisation admins can run monthly leave accrual.");
        }
        String role = actor.systemRole();
        if (!"ORG_ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
            throw new AccessDeniedException("Only ORG_ADMIN or SUPER_ADMIN can run monthly leave accrual.");
        }
    }

    private ZoneId resolveZone(Organisation organisation) {
        String timeZone = organisation.getTimeZone();
        if (timeZone == null || timeZone.isBlank()) {
            throw new InvalidOperationException("The organisation time zone is not configured.");
        }
        try {
            return ZoneId.of(timeZone.trim());
        } catch (DateTimeException exception) {
            throw new InvalidOperationException("The organisation time zone is not valid.");
        }
    }

    private void resetForAttempt(LeaveAccrualRun run, TriggerSource source, AdjustmentActor actor,
            LocalDateTime now) {
        run.setStatus(RunStatus.PROCESSING);
        run.setTriggerSource(source);
        run.setInitiatedByUserId(actor != null ? actor.userId() : null);
        run.setInitiatedByName(actor != null ? actor.name() : null);
        run.setEligibleRowCount(0);
        run.setCreditedRowCount(0);
        run.setTotalCredited(0.0);
        run.setStartedAt(now);
        run.setCompletedAt(null);
        run.setFailureInfo(null);
    }

    private <T> T inNewTransaction(boolean readOnly, TransactionCallback<T> action) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setReadOnly(readOnly);
        T result = template.execute(action);
        if (result == null) {
            throw new IllegalStateException("Transaction returned no result.");
        }
        return result;
    }

    private BigDecimal amount(Double value) {
        if (value == null) {
            return ZERO;
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalize(BigDecimal value) {
        if (value == null || value.signum() == 0) {
            return ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String display(BigDecimal value) {
        return LeaveAccrualCalculator.formatForDisplay(value);
    }

    private String employeeName(Employee employee) {
        String name = ((employee.getFirstName() != null ? employee.getFirstName() : "")
                + (employee.getLastName() != null ? " " + employee.getLastName() : "")).trim();
        return name.isEmpty() ? "N/A" : name;
    }

    private record PeriodContext(String period, YearMonth yearMonth, LocalDate periodStart, LocalDate periodEnd,
            String leaveYear, LocalDate leaveYearStart, LocalDate leaveYearEnd) {
    }

    private record Candidate(EmployeeLeaveBalance balance, BigDecimal previousAccrued,
            BigDecimal annualEntitlement, BigDecimal annualCap, BigDecimal remainingEntitlement,
            MonthlyAccrualResult calculation, String calculationBasis) {
    }

    private record Claim(LeaveAccrualRun run, boolean process, Outcome outcome) {
    }
}
