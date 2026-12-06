package com.sellspark.SellsHRMS.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearOptionDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverPlanDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverPlanDTO.SkippedEmployee;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverResultDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverRowDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverRowDTO.Status;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverSummaryDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveYearRolloverService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.LeaveYearUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Leave year rollover and balance initialization.
 *
 * Accounting convention (unchanged invariant):
 * {@code closing = opening + accrued + carriedForward + adjusted - encashed - availed}.
 *
 * A prepared row starts with {@code accrued = adjusted = availed = encashed = 0}
 * and {@code closing = opening + carriedForward}. The previous year's closing
 * balance is the single source of truth for carry-forward; its components are
 * never copied, and the previous year's rows are never read for writing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveYearRolloverServiceImpl implements LeaveYearRolloverService {

    private final OrganisationRepository organisationRepository;
    private final OrganisationPolicyRepository organisationPolicyRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeLeaveBalanceRepository balanceRepository;
    private final LeaveBalanceGuard balanceGuard;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<LeaveYearOptionDTO> availableYears(Long organisationId) {
        Organisation organisation = requireOrganisation(organisationId);
        OrganisationPolicy policy = requirePolicy(organisation);
        LocalDate currentStart = LeaveYearUtil.startForDate(LocalDate.now(clock),
                LeaveYearUtil.startMonth(policy));

        List<LeaveYearOptionDTO> options = new ArrayList<>();
        for (int offset = 0; offset <= 1; offset++) {
            LocalDate start = currentStart.plusYears(offset);
            String label = LeaveYearUtil.label(start);
            options.add(LeaveYearOptionDTO.builder()
                    .leaveYear(label)
                    .leaveYearStart(start)
                    .leaveYearEnd(LeaveYearUtil.end(start))
                    .currentYear(offset == 0)
                    .initializedRows(balanceRepository.findByOrganisationIdAndLeaveYear(organisationId, label).size())
                    .build());
        }
        return options;
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveYearRolloverPlanDTO preview(Long organisationId, String leaveYear) {
        Organisation organisation = requireOrganisation(organisationId);
        OrganisationPolicy policy = requirePolicy(organisation);
        String targetYear = requirePreparableYear(policy, leaveYear);

        Evaluation evaluation = evaluate(organisation, policy, targetYear,
                employeeRepository.findByOrganisationIdAndDeletedFalseOrderByIdDesc(organisationId),
                leaveTypeRepository.findByOrganisationOrderByIdDesc(organisation));
        return evaluation.plan();
    }

    @Override
    @Transactional
    public LeaveYearRolloverResultDTO prepare(Long organisationId, String leaveYear, AdjustmentActor actor) {
        requirePreparer(actor);

        // Lock the organisation row first: preparation and onboarding creation
        // both take this lock, so two preparations cannot interleave and insert
        // the same employee/leave-type/year row twice.
        Organisation organisation = organisationRepository.findByIdForUpdate(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
        OrganisationPolicy policy = requirePolicy(organisation);
        String targetYear = requirePreparableYear(policy, leaveYear);

        Evaluation evaluation = evaluate(organisation, policy, targetYear,
                employeeRepository.findByOrganisationIdAndDeletedFalseOrderByIdDesc(organisationId),
                leaveTypeRepository.findByOrganisationOrderByIdDesc(organisation));

        List<LeaveYearRolloverRowDTO> created = new ArrayList<>();
        double totalCarryForward = 0.0;
        for (Evaluated candidate : evaluation.candidates()) {
            EmployeeLeaveBalance balance = createRow(organisation, targetYear, candidate);
            created.add(candidate.row());
            totalCarryForward += candidate.row().getCarryForwardAmount();
        }

        LeaveYearRolloverSummaryDTO summary = evaluation.plan().getSummary();
        log.info("Leave year {} prepared for organisation {}: {} created, {} already initialized, {} skipped, "
                        + "{} needing configuration, actor user {}",
                targetYear, organisationId, created.size(), summary.getAlreadyInitializedRows(),
                summary.getSkippedRows(), summary.getNeedsConfigurationRows(),
                actor != null ? actor.userId() : null);

        return LeaveYearRolloverResultDTO.builder()
                .leaveYear(targetYear)
                .createdRows(created.size())
                .alreadyInitializedRows(summary.getAlreadyInitializedRows())
                .skippedRows(summary.getSkippedRows())
                .skippedEmployees(summary.getSkippedEmployees())
                .needsConfigurationRows(summary.getNeedsConfigurationRows())
                .failedRows(0)
                .totalCarryForward(LeaveYearUtil.round2(totalCarryForward))
                .created(created)
                .message(created.isEmpty()
                        ? "No new balances were needed for " + targetYear + "; existing rows were left unchanged."
                        : created.size() + " balance row" + (created.size() == 1 ? "" : "s") + " created for "
                                + targetYear + ".")
                .build();
    }

    @Override
    @Transactional
    public int initializeEmployee(Long organisationId, Long employeeId, String leaveYear) {
        Employee employee = employeeRepository.findByIdAndDeletedFalse(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        if (employee.getOrganisation() == null || !employee.getOrganisation().getId().equals(organisationId)) {
            throw new AccessDeniedException("This employee belongs to another organisation.");
        }

        Organisation organisation = organisationRepository.findByIdForUpdate(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
        OrganisationPolicy policy = requirePolicy(organisation);
        String targetYear = normalizeYear(policy, leaveYear);

        Evaluation evaluation = evaluate(organisation, policy, targetYear, List.of(employee),
                leaveTypeRepository.findByOrganisationOrderByIdDesc(organisation));
        for (Evaluated candidate : evaluation.candidates()) {
            createRow(organisation, targetYear, candidate);
        }
        return evaluation.candidates().size();
    }

    @Override
    @Transactional
    public int initializeLeaveType(Long organisationId, Long leaveTypeId, String leaveYear) {
        // Same organisation lock as onboarding and preparation, so a new leave type
        // cannot race an organisation-wide preparation into the unique constraint.
        Organisation organisation = organisationRepository.findByIdForUpdate(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
        LeaveType leaveType = leaveTypeRepository.findByIdAndOrganisation(leaveTypeId, organisation)
                .orElseThrow(() -> new ResourceNotFoundException("LeaveType", "id", leaveTypeId));
        OrganisationPolicy policy = requirePolicy(organisation);
        String targetYear = normalizeYear(policy, leaveYear);

        Evaluation evaluation = evaluate(organisation, policy, targetYear,
                employeeRepository.findByOrganisationIdAndDeletedFalseOrderByIdDesc(organisationId),
                List.of(leaveType));
        for (Evaluated candidate : evaluation.candidates()) {
            createRow(organisation, targetYear, candidate);
        }
        log.info("Leave type {} initialized for year {} in organisation {}: {} row(s) created",
                leaveTypeId, targetYear, organisationId, evaluation.candidates().size());
        return evaluation.candidates().size();
    }

    // -----------------------------------------------------------------------
    // Planning
    // -----------------------------------------------------------------------

    private Evaluation evaluate(Organisation organisation, OrganisationPolicy policy, String targetYear,
            List<Employee> employees, List<LeaveType> leaveTypes) {
        int startMonth = LeaveYearUtil.startMonth(policy);
        LocalDate yearStart = LeaveYearUtil.startForLabel(targetYear, startMonth);
        LocalDate yearEnd = LeaveYearUtil.end(yearStart);
        String previousYear = LeaveYearUtil.label(yearStart.minusYears(1));
        Long organisationId = organisation.getId();

        Map<String, EmployeeLeaveBalance> existing = index(
                balanceRepository.findByOrganisationIdAndLeaveYear(organisationId, targetYear));
        Map<String, EmployeeLeaveBalance> previous = index(
                balanceRepository.findByOrganisationIdAndLeaveYear(organisationId, previousYear));

        boolean carryForwardEnabled = !Boolean.FALSE.equals(policy.getCarryForwardEnabled());
        Set<Long> skippedLeaveTypeIds = new LinkedHashSet<>();
        List<String> leaveTypeWarnings = new ArrayList<>();
        for (LeaveType type : leaveTypes) {
            if (!Boolean.TRUE.equals(type.getIsActive())) {
                skippedLeaveTypeIds.add(type.getId());
                leaveTypeWarnings.add("Leave type '" + type.getName()
                        + "' is inactive and was not prepared.");
            }
        }
        List<LeaveType> activeTypes = leaveTypes.stream()
                .filter(type -> Boolean.TRUE.equals(type.getIsActive()))
                .toList();

        List<Evaluated> candidates = new ArrayList<>();
        List<LeaveYearRolloverRowDTO> rows = new ArrayList<>();
        List<SkippedEmployee> skippedEmployees = new ArrayList<>();

        for (Employee employee : employees) {
            String employeeSkipReason = employeeSkipReason(employee, yearStart, yearEnd);
            if (employeeSkipReason != null) {
                skippedEmployees.add(SkippedEmployee.builder()
                        .employeeId(employee.getId())
                        .employeeName(employeeName(employee))
                        .employeeCode(employee.getEmployeeCode())
                        .employmentType(employee.getEmploymentType() != null
                                ? employee.getEmploymentType().name() : null)
                        .reason(employeeSkipReason)
                        .build());
                continue;
            }
            for (LeaveType type : activeTypes) {
                Evaluated evaluated = evaluateRow(employee, type, targetYear, previousYear, yearStart,
                        existing.get(key(employee.getId(), type.getId())),
                        previous.get(key(employee.getId(), type.getId())),
                        carryForwardEnabled);
                rows.add(evaluated.row());
                if (evaluated.row().getStatus() == Status.READY) {
                    candidates.add(evaluated);
                }
                if (evaluated.row().getStatus() == Status.NEEDS_CONFIGURATION) {
                    skippedLeaveTypeIds.add(type.getId());
                }
            }
        }

        return new Evaluation(candidates, LeaveYearRolloverPlanDTO.builder()
                .leaveYear(targetYear)
                .leaveYearStart(yearStart)
                .leaveYearEnd(yearEnd)
                .currentYear(targetYear.equals(LeaveYearUtil.label(LeaveYearUtil.startForDate(LocalDate.now(clock),
                        startMonth))))
                .carryForwardEnabled(carryForwardEnabled)
                .rows(rows)
                .skippedEmployees(skippedEmployees)
                .leaveTypeWarnings(leaveTypeWarnings)
                .summary(summarize(rows, skippedEmployees, skippedLeaveTypeIds.size()))
                .build());
    }

    private Evaluated evaluateRow(Employee employee, LeaveType type, String targetYear, String previousYear,
            LocalDate yearStart, EmployeeLeaveBalance existing, EmployeeLeaveBalance previous,
            boolean carryForwardEnabled) {

        LeaveYearRolloverRowDTO.LeaveYearRolloverRowDTOBuilder row = LeaveYearRolloverRowDTO.builder()
                .employeeId(employee.getId())
                .employeeName(employeeName(employee))
                .employeeCode(employee.getEmployeeCode())
                .employmentType(employee.getEmploymentType() != null ? employee.getEmploymentType().name() : null)
                .dateOfJoining(employee.getDateOfJoining())
                .leaveTypeId(type.getId())
                .leaveTypeName(type.getName())
                .accrualMethod(type.getAccrualMethod() != null ? type.getAccrualMethod().name() : null)
                .annualEntitlement(type.getAnnualLimit())
                .previousLeaveYear(previousYear)
                .previousClosingBalance(previous != null ? round(previous.getClosingBalance()) : null)
                .carryForwardAllowed(Boolean.TRUE.equals(type.getCarryForwardAllowed()))
                .carryForwardLimit(type.getCarryForwardLimit())
                .carryForwardAmount(0.0);

        if (existing != null) {
            // Never overwrite a prepared row, its adjustments, carry-forward or consumption.
            return new Evaluated(employee, type, row
                    .status(Status.ALREADY_INITIALIZED)
                    .carryForwardAmount(round(existing.getCarriedForward()))
                    .openingBalance(round(existing.getOpeningBalance()))
                    .expectedAccrual(0.0)
                    .projectedClosingBalance(round(existing.getClosingBalance()))
                    .carryForwardReason("Balance already exists for this leave year")
                    .reason("Balance already exists; it is left exactly as it is.")
                    .build());
        }

        String configurationProblem = configurationProblem(type, carryForwardEnabled,
                previous != null ? round(previous.getClosingBalance()) : null);
        if (configurationProblem != null) {
            return new Evaluated(employee, type, row
                    .status(Status.NEEDS_CONFIGURATION)
                    .openingBalance(0.0)
                    .expectedAccrual(0.0)
                    .projectedClosingBalance(0.0)
                    .carryForwardReason(configurationProblem)
                    .reason(configurationProblem)
                    .build());
        }

        if (type.getApplicableGender() != LeaveType.ApplicableGender.ALL
                && (employee.getGender() == null
                        || !type.getApplicableGender().name().equalsIgnoreCase(employee.getGender().name()))) {
            return new Evaluated(employee, type, row
                    .status(Status.SKIPPED)
                    .openingBalance(0.0)
                    .expectedAccrual(0.0)
                    .projectedClosingBalance(0.0)
                    .carryForwardReason("Not applicable to this employee")
                    .reason("This leave type is not applicable to the employee's gender.")
                    .build());
        }

        if (onProbationDuring(employee, yearStart) && !Boolean.TRUE.equals(type.getAvailableDuringProbation())) {
            return new Evaluated(employee, type, row
                    .status(Status.SKIPPED)
                    .openingBalance(0.0)
                    .expectedAccrual(0.0)
                    .projectedClosingBalance(0.0)
                    .carryForwardReason("Not available during probation")
                    .reason("This leave type is not available during probation.")
                    .build());
        }

        CarryForward carry = carryForward(type, previous, carryForwardEnabled);
        double opening = type.getAccrualMethod() == LeaveType.AccrualMethod.MONTHLY
                // Monthly types are credited by the accrual job, never pre-credited.
                ? 0.0
                : LeaveYearUtil.proratedAnnualOpening(employee.getDateOfJoining(), type, yearStart);
        double expectedAccrual = expectedAccrual(type);
        double projected = LeaveYearUtil.round2(opening + carry.amount());

        return new Evaluated(employee, type, row
                .status(Status.READY)
                .carryForwardAmount(carry.amount())
                .carryForwardReason(carry.reason())
                .openingBalance(LeaveYearUtil.round2(opening))
                .expectedAccrual(expectedAccrual)
                .projectedClosingBalance(projected)
                .reason(carry.amount() > 0
                        ? "Ready to prepare with carry-forward from " + previousYear
                        : "Ready to prepare")
                .build());
    }

    /**
     * {@code carryForward = min(max(previousYearClosingBalance, 0), carryForwardLimit)}
     * and only when both the leave type and the organisation policy allow it.
     */
    private CarryForward carryForward(LeaveType type, EmployeeLeaveBalance previous, boolean carryForwardEnabled) {
        if (!Boolean.TRUE.equals(type.getCarryForwardAllowed())) {
            return new CarryForward(0.0, "Carry-forward is not allowed for this leave type");
        }
        if (!carryForwardEnabled) {
            return new CarryForward(0.0, "Carry-forward is disabled in the organisation policy");
        }
        if (previous == null) {
            return new CarryForward(0.0, "No previous-year balance exists");
        }
        double previousClosing = round(previous.getClosingBalance());
        if (previousClosing <= 0) {
            return new CarryForward(0.0, "Previous-year closing balance is not positive, nothing to carry forward");
        }
        int limit = type.getCarryForwardLimit();
        double amount = Math.min(previousClosing, limit);
        return new CarryForward(LeaveYearUtil.round2(amount),
                amount < previousClosing
                        ? "Limited to the configured cap of " + limit + " days"
                        : "Full positive previous-year closing balance carried forward");
    }

    /**
     * Annual amount the accrual job will credit during the leave year. Annual and
     * pro-rata types already receive their entitlement as the opening balance, so
     * only monthly accrual produces a separate amount.
     */
    private double expectedAccrual(LeaveType type) {
        if (type.getAccrualMethod() != LeaveType.AccrualMethod.MONTHLY) {
            return 0.0;
        }
        double rate = type.getAccrualRate() != null ? type.getAccrualRate() : 0.0;
        double yearTotal = rate * 12;
        if (type.getAnnualLimit() != null && type.getAnnualLimit() > 0) {
            yearTotal = Math.min(yearTotal, type.getAnnualLimit());
        }
        return LeaveYearUtil.round2(yearTotal);
    }

    private String configurationProblem(LeaveType type, boolean carryForwardEnabled, Double previousClosing) {
        if (type.getAccrualMethod() == null) {
            return "Accrual method is not configured for this leave type";
        }
        switch (type.getAccrualMethod()) {
            case MONTHLY -> {
                if (type.getAccrualRate() == null || type.getAccrualRate() <= 0) {
                    return "Monthly accrual rate is not configured for this leave type";
                }
            }
            case ANNUAL, PRO_RATA -> {
                if (type.getAnnualLimit() == null) {
                    return "Annual entitlement is not configured for this leave type";
                }
            }
            case NONE -> {
                // No accrual configuration required.
            }
        }
        if (Boolean.TRUE.equals(type.getCarryForwardAllowed())
                && carryForwardEnabled
                && type.getCarryForwardLimit() == null
                && previousClosing != null
                && previousClosing > 0) {
            return "Carry-forward limit is not configured for this leave type";
        }
        return null;
    }

    private LeaveYearRolloverSummaryDTO summarize(List<LeaveYearRolloverRowDTO> rows,
            List<SkippedEmployee> skippedEmployees, int skippedLeaveTypes) {
        long ready = rows.stream().filter(row -> row.getStatus() == Status.READY).count();
        long alreadyInitialized = rows.stream().filter(row -> row.getStatus() == Status.ALREADY_INITIALIZED).count();
        long skipped = rows.stream().filter(row -> row.getStatus() == Status.SKIPPED).count();
        long needsConfiguration = rows.stream().filter(row -> row.getStatus() == Status.NEEDS_CONFIGURATION).count();
        double totalCarryForward = rows.stream()
                .filter(row -> row.getStatus() == Status.READY)
                .mapToDouble(row -> row.getCarryForwardAmount() != null ? row.getCarryForwardAmount() : 0.0)
                .sum();
        long totalEmployees = rows.stream().map(LeaveYearRolloverRowDTO::getEmployeeId).distinct().count()
                + skippedEmployees.size();

        return LeaveYearRolloverSummaryDTO.builder()
                .eligibleRows(ready)
                .alreadyInitializedRows(alreadyInitialized)
                .skippedRows(skipped)
                .skippedEmployees(skippedEmployees.size())
                .skippedLeaveTypes(skippedLeaveTypes)
                .needsConfigurationRows(needsConfiguration)
                .totalEmployees(totalEmployees)
                .totalCarryForward(LeaveYearUtil.round2(totalCarryForward))
                .build();
    }

    // -----------------------------------------------------------------------
    // Writing
    // -----------------------------------------------------------------------

    private EmployeeLeaveBalance createRow(Organisation organisation, String leaveYear, Evaluated candidate) {
        EmployeeLeaveBalance balance = EmployeeLeaveBalance.builder()
                .organisation(organisation)
                .employee(candidate.employee())
                .leaveType(candidate.leaveType())
                .leaveYear(leaveYear)
                .openingBalance(candidate.row().getOpeningBalance())
                .carriedForward(candidate.row().getCarryForwardAmount())
                .adjusted(0.0)
                .accrued(0.0)
                .availed(0.0)
                .encashed(0.0)
                .closingBalance(candidate.row().getProjectedClosingBalance())
                .balanceStatus(EmployeeLeaveBalance.BalanceStatus.ACTIVE)
                .lastUpdatedOn(LocalDateTime.now(clock))
                .build();
        balanceRepository.saveAndFlush(balance);

        balanceGuard.checkBalance(balance).ifPresent(violation -> {
            throw new IllegalStateException(
                    "Leave balance invariant violated after year preparation: " + violation.getMessage());
        });
        log.info("Prepared leave balance {} for employee {}, leave type {}, year {} (opening={}, carry={})",
                balance.getId(), candidate.employee().getId(), candidate.leaveType().getId(), leaveYear,
                balance.getOpeningBalance(), balance.getCarriedForward());
        return balance;
    }

    // -----------------------------------------------------------------------
    // Eligibility & validation
    // -----------------------------------------------------------------------

    private String employeeSkipReason(Employee employee, LocalDate yearStart, LocalDate yearEnd) {
        // Employment type is deliberately not an eligibility criterion: the schema
        // has no per-leave-type employment-type mapping, and onboarding creates
        // balances for every employment type. Excluding one here would leave those
        // employees with leave they can apply for but never get approved.
        if (employee.getStatus() == null || employee.getStatus() != Employee.EmployeeStatus.ACTIVE) {
            return "Employee is not active"
                    + (employee.getStatus() != null ? " (" + employee.getStatus() + ")" : "");
        }
        if (employee.getDateOfJoining() == null) {
            return "Joining date is not recorded";
        }
        if (employee.getDateOfJoining().isAfter(yearEnd)) {
            return "Not yet joined in this leave year";
        }
        if (employee.getDateOfExit() != null && employee.getDateOfExit().isBefore(yearStart)) {
            return "Employee left before this leave year started";
        }
        return null;
    }

    private boolean onProbationDuring(Employee employee, LocalDate yearStart) {
        if (employee.getServiceStage() == Employee.ServiceStage.PROBATION) {
            return true;
        }
        return employee.getProbationEndDate() != null && employee.getProbationEndDate().isAfter(yearStart);
    }

    private String requirePreparableYear(OrganisationPolicy policy, String leaveYear) {
        LocalDate currentStart = LeaveYearUtil.startForDate(LocalDate.now(clock), LeaveYearUtil.startMonth(policy));
        String current = LeaveYearUtil.label(currentStart);
        String next = LeaveYearUtil.label(currentStart.plusYears(1));
        String requested = leaveYear == null ? "" : leaveYear.trim();
        if (!current.equals(requested) && !next.equals(requested)) {
            throw new InvalidOperationException("Leave balances can only be prepared for the current leave year ("
                    + current + ") or the immediately upcoming one (" + next + ").");
        }
        return requested;
    }

    private String normalizeYear(OrganisationPolicy policy, String leaveYear) {
        if (leaveYear == null || leaveYear.isBlank()) {
            throw new InvalidOperationException("A leave year is required.");
        }
        String trimmed = leaveYear.trim();
        try {
            LeaveYearUtil.startForLabel(trimmed, LeaveYearUtil.startMonth(policy));
        } catch (RuntimeException exception) {
            throw new InvalidOperationException("Unsupported leave year format: " + leaveYear);
        }
        return trimmed;
    }

    private Organisation requireOrganisation(Long organisationId) {
        if (organisationId == null) {
            throw new AccessDeniedException("No organisation is selected for this session.");
        }
        return organisationRepository.findById(organisationId)
                .orElseThrow(() -> new OrganisationNotFoundException(organisationId));
    }

    private OrganisationPolicy requirePolicy(Organisation organisation) {
        return organisationPolicyRepository.findByOrganisation(organisation)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId",
                        organisation.getId()));
    }

    private void requirePreparer(AdjustmentActor actor) {
        if (actor == null) {
            throw new AccessDeniedException("Only organisation admins can prepare leave balances.");
        }
        String role = actor.systemRole();
        if (!"ORG_ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
            throw new AccessDeniedException("Only ORG_ADMIN or SUPER_ADMIN can prepare leave balances.");
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Map<String, EmployeeLeaveBalance> index(List<EmployeeLeaveBalance> balances) {
        Map<String, EmployeeLeaveBalance> byKey = new HashMap<>();
        for (EmployeeLeaveBalance balance : balances) {
            if (balance.getEmployee() != null && balance.getLeaveType() != null) {
                byKey.put(key(balance.getEmployee().getId(), balance.getLeaveType().getId()), balance);
            }
        }
        return byKey;
    }

    private String key(Long employeeId, Long leaveTypeId) {
        return employeeId + ":" + leaveTypeId;
    }

    private double round(Double value) {
        return value == null ? 0.0 : LeaveYearUtil.round2(value);
    }

    private String employeeName(Employee employee) {
        String name = ((employee.getFirstName() != null ? employee.getFirstName() : "")
                + (employee.getLastName() != null ? " " + employee.getLastName() : "")).trim();
        return name.isEmpty() ? "N/A" : name;
    }

    private record CarryForward(double amount, String reason) {
    }

    private record Evaluated(Employee employee, LeaveType leaveType, LeaveYearRolloverRowDTO row) {
    }

    private record Evaluation(List<Evaluated> candidates, LeaveYearRolloverPlanDTO plan) {
    }
}
