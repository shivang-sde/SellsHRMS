package com.sellspark.SellsHRMS.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.InvariantViolation;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.ReconciliationReport;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveReconciliationAudit;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.LeaveReconciliationAuditRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveReconciliationService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveReconciliationServiceImpl implements LeaveReconciliationService {

    private static final double EPSILON = 0.01;

    private final OrganisationRepository organisationRepository;
    private final OrganisationPolicyRepository policyRepository;
    private final EmployeeLeaveBalanceRepository balanceRepository;
    private final LeaveRepository leaveRepository;
    private final AttendanceSummaryRepository attendanceSummaryRepository;
    private final LeaveReconciliationAuditRepository auditRepository;
    private final LeaveService leaveService;
    private final LeaveBalanceGuard balanceGuard;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public ReconciliationReport reconcile(Long organisationId, String leaveYear) {
        String year = resolveYear(organisationId, leaveYear);
        LocalDate start = leaveYearStart(organisationId, year);
        LocalDate end = start.plusYears(1).minusDays(1);
        List<InvariantViolation> violations = new ArrayList<>();

        List<EmployeeLeaveBalance> balances = balanceRepository
                .findByOrganisationIdAndLeaveYear(organisationId, year);

        // I1 + I2 for ACTIVE rows; I2 still applies to LOCKED/ARCHIVED rows.
        for (EmployeeLeaveBalance balance : balances) {
            if (balance.getBalanceStatus() == EmployeeLeaveBalance.BalanceStatus.ACTIVE) {
                balanceGuard.checkBalance(balance).ifPresent(violations::add);
            } else {
                checkClosingMath(balance).ifPresent(violations::add);
            }
        }

        List<Leave> orgLeaves = leaveRepository.findByOrganisationId(organisationId);

        // I3 + I7.
        for (Leave leave : orgLeaves) {
            checkLeaveYear(organisationId, leave).ifPresent(violations::add);
            checkAppliedOn(leave).ifPresent(violations::add);
        }

        // I4: overlapping APPROVE leaves per employee + leave type. Query the
        // whole window so leaves spanning the year boundary are compared too.
        violations.addAll(checkOverlappingApprovedLeaves(organisationId, start, end));

        // I5: every attendance -> leave link must point at a leave that covers the date
        // and belongs to the same leave year.
        List<AttendanceSummary> summaries = attendanceSummaryRepository
                .findByOrganisationIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(organisationId, start, end);
        for (AttendanceSummary summary : summaries) {
            if (summary.getLeave() != null) {
                checkAttendanceLink(organisationId, summary).ifPresent(violations::add);
            }
        }

        // I6: attendance ON_LEAVE/HALF_DAY days must equal APPROVE leave days.
        violations.addAll(checkAttendanceTotals(organisationId, year, start, end));

        return ReconciliationReport.builder()
                .organisationId(organisationId)
                .leaveYear(year)
                .healthy(violations.isEmpty())
                .violations(violations)
                .checkedAt(LocalDateTime.now(clock))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationReport> reconcileAll(Long organisationId) {
        return activeLeaveYears(organisationId).stream()
                .map(year -> reconcile(organisationId, year))
                .toList();
    }

    @Override
    public Optional<InvariantViolation> checkBalance(Long employeeId, Long leaveTypeId, String leaveYear) {
        return balanceGuard.checkBalance(employeeId, leaveTypeId, leaveYear);
    }

    @Override
    @Transactional
    public List<LeaveReconciliationAudit> heal(Long organisationId, String leaveYear, Long actorUserId) {
        requireAdmin();
        String year = resolveYear(organisationId, leaveYear);
        List<LeaveReconciliationAudit> auditTrail = new ArrayList<>();

        List<EmployeeLeaveBalance> balances = balanceRepository
                .findByOrganisationIdAndLeaveYear(organisationId, year)
                .stream()
                .filter(b -> b.getBalanceStatus() == EmployeeLeaveBalance.BalanceStatus.ACTIVE)
                .toList();

        for (EmployeeLeaveBalance balance : balances) {
            double beforeAvailed = nz(balance.getAvailed());
            double beforeClosing = nz(balance.getClosingBalance());
            double expectedAvailed = nz(leaveRepository.sumApprovedLeaveDays(
                    balance.getEmployee().getId(), balance.getLeaveType().getId(), year));
            double expectedClosing = nz(balance.getOpeningBalance())
                    + nz(balance.getAccrued())
                    + nz(balance.getCarriedForward())
                    + nz(balance.getAdjusted())
                    - nz(balance.getEncashed())
                    - expectedAvailed;

            if (Math.abs(beforeAvailed - expectedAvailed) < EPSILON
                    && Math.abs(beforeClosing - expectedClosing) < EPSILON) {
                continue;
            }

            LeaveReconciliationAudit audit = LeaveReconciliationAudit.builder()
                    .organisationId(organisationId)
                    .leaveYear(year)
                    .actorUserId(actorUserId)
                    .employeeId(balance.getEmployee().getId())
                    .leaveTypeId(balance.getLeaveType().getId())
                    .beforeAvailed(beforeAvailed)
                    .afterAvailed(expectedAvailed)
                    .beforeClosingBalance(beforeClosing)
                    .afterClosingBalance(expectedClosing)
                    .repairedAt(LocalDateTime.now(clock))
                    .notes("Recomputed from APPROVE leaves")
                    .build();
            auditTrail.add(auditRepository.save(audit));

            balance.setAvailed(expectedAvailed);
            balance.setClosingBalance(expectedClosing);
            balance.setLastUpdatedOn(LocalDateTime.now(clock));
            balanceRepository.save(balance);

            log.warn("Healed leave balance {} (employee {}, type {}, year {}): availed {} -> {}, closing {} -> {}",
                    balance.getId(), balance.getEmployee().getId(), balance.getLeaveType().getId(), year,
                    beforeAvailed, expectedAvailed, beforeClosing, expectedClosing);
        }
        return auditTrail;
    }

    private Optional<InvariantViolation> checkClosingMath(EmployeeLeaveBalance balance) {
        double expected = nz(balance.getOpeningBalance())
                + nz(balance.getAccrued())
                + nz(balance.getCarriedForward())
                + nz(balance.getAdjusted())
                - nz(balance.getEncashed())
                - nz(balance.getAvailed());
        double actual = nz(balance.getClosingBalance());
        if (Math.abs(expected - actual) < EPSILON) {
            return Optional.empty();
        }
        return Optional.of(InvariantViolation.builder()
                .type("I2")
                .employeeId(balance.getEmployee().getId())
                .entityType("BALANCE")
                .entityId(balance.getId())
                .expected(String.valueOf(expected))
                .actual(String.valueOf(actual))
                .message("Balance math is broken: closing " + actual + " but components give " + expected)
                .build());
    }

    private Optional<InvariantViolation> checkLeaveYear(Long organisationId, Leave leave) {
        if (leave.getStartDate() == null) {
            return Optional.of(violation("I3", leave, "non-null start_date", "null",
                    "Leave " + leave.getId() + " has no start date, so its leave year cannot be derived"));
        }
        if (leave.getLeaveYear() == null || leave.getLeaveYear().isBlank()) {
            return Optional.of(violation("I3", leave, "non-empty leave_year", String.valueOf(leave.getLeaveYear()),
                    "Leave " + leave.getId() + " has no leave year"));
        }
        String expected = leaveService.getLeaveYearForDate(organisationId, leave.getStartDate());
        if (!expected.equals(leave.getLeaveYear())) {
            return Optional.of(violation("I3", leave, expected, leave.getLeaveYear(),
                    "Leave " + leave.getId() + " leave_year " + leave.getLeaveYear()
                            + " does not match start date " + leave.getStartDate() + " (" + expected + ")"));
        }
        return Optional.empty();
    }

    /**
     * I7 as implemented: applied_on must exist and must not be in the future
     * relative to today. A back-dated leave legitimately has applied_on after
     * start_date, so comparing applied_on to start_date would flag every
     * attendance regularization; the "future" check is what catches corruption.
     */
    private Optional<InvariantViolation> checkAppliedOn(Leave leave) {
        if (leave.getAppliedOn() == null) {
            return Optional.of(violation("I7", leave, "non-null applied_on", "null",
                    "Leave " + leave.getId() + " has no applied_on timestamp"));
        }
        LocalDate today = LocalDate.now(clock);
        if (leave.getAppliedOn().isAfter(today)) {
            return Optional.of(violation("I7", leave, "applied_on <= " + today,
                    String.valueOf(leave.getAppliedOn()),
                    "Leave " + leave.getId() + " was applied on " + leave.getAppliedOn()
                            + ", which is in the future (today is " + today + ")"));
        }
        return Optional.empty();
    }

    private List<InvariantViolation> checkOverlappingApprovedLeaves(Long organisationId, LocalDate start,
            LocalDate end) {
        Map<String, List<Leave>> byEmployeeAndType = new HashMap<>();
        for (Leave leave : leaveRepository
                .findByOrganisationIdAndLeaveStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        organisationId, Leave.LeaveStatus.APPROVE, end, start)) {
            String key = leave.getEmployee().getId() + ":" + leave.getLeaveType().getId();
            byEmployeeAndType.computeIfAbsent(key, k -> new ArrayList<>()).add(leave);
        }

        List<InvariantViolation> violations = new ArrayList<>();
        for (List<Leave> leaves : byEmployeeAndType.values()) {
            leaves.sort(Comparator.comparing(Leave::getStartDate,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            for (int i = 1; i < leaves.size(); i++) {
                Leave previous = leaves.get(i - 1);
                Leave current = leaves.get(i);
                if (previous.getStartDate() == null || previous.getEndDate() == null
                        || current.getStartDate() == null || current.getEndDate() == null) {
                    continue; // I3 reports the null dates already.
                }
                if (!current.getStartDate().isAfter(previous.getEndDate())) {
                    violations.add(violation("I4", current,
                            "no overlap with leave " + previous.getId(),
                            current.getStartDate() + ".." + current.getEndDate(),
                            "Employee " + current.getEmployee().getId() + " has overlapping APPROVE "
                                    + current.getLeaveType().getName() + " leaves " + previous.getId()
                                    + " and " + current.getId()));
                }
            }
        }
        return violations;
    }

    private Optional<InvariantViolation> checkAttendanceLink(Long organisationId, AttendanceSummary summary) {
        Leave leave = summary.getLeave();
        String expectedYear = leaveService.getLeaveYearForDate(organisationId, summary.getAttendanceDate());
        if (leave.getLeaveYear() == null || !leave.getLeaveYear().equals(expectedYear)) {
            return Optional.of(InvariantViolation.builder()
                    .type("I5")
                    .employeeId(summary.getEmployee().getId())
                    .entityType("ATTENDANCE_SUMMARY")
                    .entityId(summary.getId())
                    .expected(expectedYear)
                    .actual(leave.getLeaveYear())
                    .message("AttendanceSummary " + summary.getId() + " on " + summary.getAttendanceDate()
                            + " links leave " + leave.getId() + " of leave year " + leave.getLeaveYear()
                            + " but the date belongs to " + expectedYear)
                    .build());
        }
        if (leave.getStartDate() == null || leave.getEndDate() == null
                || summary.getAttendanceDate().isBefore(leave.getStartDate())
                || summary.getAttendanceDate().isAfter(leave.getEndDate())) {
            return Optional.of(InvariantViolation.builder()
                    .type("I5")
                    .employeeId(summary.getEmployee().getId())
                    .entityType("ATTENDANCE_SUMMARY")
                    .entityId(summary.getId())
                    .expected(leave.getStartDate() + ".." + leave.getEndDate())
                    .actual(String.valueOf(summary.getAttendanceDate()))
                    .message("AttendanceSummary " + summary.getId() + " on " + summary.getAttendanceDate()
                            + " is outside leave " + leave.getId() + " range "
                            + leave.getStartDate() + ".." + leave.getEndDate())
                    .build());
        }
        return Optional.empty();
    }

    private List<InvariantViolation> checkAttendanceTotals(Long organisationId, String leaveYear,
            LocalDate start, LocalDate end) {
        Map<Long, Double> attendanceDays = new HashMap<>();
        for (Object[] row : attendanceSummaryRepository.sumLeaveLikeDaysByEmployee(organisationId, start, end)) {
            attendanceDays.put((Long) row[0], ((Number) row[1]).doubleValue());
        }
        Map<Long, Double> leaveDays = new HashMap<>();
        for (Object[] row : leaveRepository.sumApprovedLeaveDaysByEmployee(organisationId, leaveYear)) {
            leaveDays.put((Long) row[0], ((Number) row[1]).doubleValue());
        }

        Set<Long> employeeIds = new TreeSet<>(attendanceDays.keySet());
        employeeIds.addAll(leaveDays.keySet());

        List<InvariantViolation> violations = new ArrayList<>();
        for (Long employeeId : employeeIds) {
            double attendance = attendanceDays.getOrDefault(employeeId, 0.0);
            double approved = leaveDays.getOrDefault(employeeId, 0.0);
            if (Math.abs(attendance - approved) >= EPSILON) {
                violations.add(InvariantViolation.builder()
                        .type("I6")
                        .employeeId(employeeId)
                        .entityType("EMPLOYEE")
                        .entityId(employeeId)
                        .expected(String.valueOf(approved))
                        .actual(String.valueOf(attendance))
                        .message("Employee " + employeeId + " has " + attendance
                                + " attendance leave day(s) but " + approved
                                + " APPROVE leave day(s) in " + leaveYear)
                        .build());
            }
        }
        return violations;
    }

    private InvariantViolation violation(String type, Leave leave, String expected, String actual, String message) {
        return InvariantViolation.builder()
                .type(type)
                .employeeId(leave.getEmployee() != null ? leave.getEmployee().getId() : null)
                .entityType("LEAVE")
                .entityId(leave.getId())
                .expected(expected)
                .actual(actual)
                .message(message)
                .build();
    }

    private Set<String> activeLeaveYears(Long organisationId) {
        Set<String> years = new TreeSet<>(Comparator.reverseOrder());
        years.addAll(balanceRepository.findDistinctLeaveYearsByOrganisationId(organisationId));
        years.addAll(leaveRepository.findDistinctLeaveYearsByOrganisationId(organisationId));
        if (years.isEmpty()) {
            years.add(leaveService.getCurrentLeaveYear(organisationId));
        }
        return new LinkedHashSet<>(years);
    }

    private String resolveYear(Long organisationId, String leaveYear) {
        if (organisationRepository.findById(organisationId).isEmpty()) {
            throw new OrganisationNotFoundException(organisationId);
        }
        if (leaveYear == null || leaveYear.isBlank()) {
            return leaveService.getCurrentLeaveYear(organisationId);
        }
        return leaveYear;
    }

    private LocalDate leaveYearStart(Long organisationId, String leaveYear) {
        int startYear = Integer.parseInt(leaveYear.substring(2, 6));
        int month = policyRepository.findByOrganisationId(organisationId)
                .map(policy -> {
                    if (policy.getLeaveYearStartMonth() != null) {
                        return policy.getLeaveYearStartMonth();
                    }
                    if (policy.getFinancialYearStartMonth() != null) {
                        return policy.getFinancialYearStartMonth();
                    }
                    return 4;
                })
                .orElse(4);
        return LocalDate.of(startYear, month, 1);
    }

    private void requireAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Only ORG_ADMIN or SUPER_ADMIN can heal leave balances.");
        }
        boolean admin = auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .anyMatch(a -> "ORG_ADMIN".equals(a) || "SUPER_ADMIN".equals(a));
        if (!admin && auth.getPrincipal() instanceof UserPrincipal principal) {
            admin = "ORG_ADMIN".equals(principal.getSystemRole()) || "SUPER_ADMIN".equals(principal.getSystemRole());
        }
        if (!admin) {
            throw new AccessDeniedException("Only ORG_ADMIN or SUPER_ADMIN can heal leave balances.");
        }
    }

    private double nz(Double value) {
        return value == null ? 0.0 : value;
    }
}
