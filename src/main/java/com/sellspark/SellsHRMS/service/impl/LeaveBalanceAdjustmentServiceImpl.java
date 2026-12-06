package com.sellspark.SellsHRMS.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentRequest;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentResultDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.LeaveBalanceAdjustment;
import com.sellspark.SellsHRMS.entity.LeaveBalanceAdjustment.Operation;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveBalanceAdjustmentRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.service.LeaveBalanceAdjustmentService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Administrative leave balance adjustments (credit, debit, set balance).
 *
 * Adjustments live in their own signed {@code adjusted} component so
 * {@code availed} stays exactly the approved-leave consumption that I1 checks
 * and {@code accrued} stays accrual reporting. Every apply writes both the
 * balance column and an immutable audit row inside one transaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveBalanceAdjustmentServiceImpl implements LeaveBalanceAdjustmentService {

    private static final double EPSILON = 0.01;
    private static final int REASON_MAX_LENGTH = 500;

    private final EmployeeLeaveBalanceRepository balanceRepository;
    private final LeaveBalanceAdjustmentRepository adjustmentRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceGuard balanceGuard;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public EmployeeLeaveBalanceDTO getBalance(Long organisationId, Long balanceId) {
        return toBalanceDto(requireBalance(organisationId, balanceId));
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceAdjustmentPreviewDTO preview(Long organisationId, Long balanceId,
            LeaveBalanceAdjustmentRequest request) {
        EmployeeLeaveBalance balance = requireBalance(organisationId, balanceId);
        requireAdjustable(balance);

        Operation operation = parseOperation(request != null ? request.getOperation() : null);
        double amount = validateAmount(operation, request != null ? request.getAmount() : null);
        double current = round2(nz(balance.getClosingBalance()));
        double delta = effectiveDelta(operation, amount, current);

        return LeaveBalanceAdjustmentPreviewDTO.builder()
                .balanceId(balance.getId())
                .employeeId(balance.getEmployee().getId())
                .employeeName(employeeName(balance.getEmployee()))
                .employeeCode(balance.getEmployee().getEmployeeCode())
                .leaveTypeId(balance.getLeaveType().getId())
                .leaveTypeName(balance.getLeaveType().getName())
                .leaveYear(balance.getLeaveYear())
                .currentClosingBalance(current)
                .operation(operation.name())
                .requestedAmount(amount)
                .effectiveDelta(delta)
                .projectedClosingBalance(round2(current + delta))
                .build();
    }

    @Override
    @Transactional
    public LeaveBalanceAdjustmentResultDTO apply(Long organisationId, Long balanceId,
            LeaveBalanceAdjustmentRequest request, AdjustmentActor actor) {
        requireAdjuster(actor);

        EmployeeLeaveBalance balance = balanceRepository.findByIdForUpdate(balanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance", "id", balanceId));
        requireSameOrganisation(organisationId, balance);
        requireNotSelfAdjustment(balance, actor);
        requireAdjustable(balance);

        Operation operation = parseOperation(request.getOperation());
        double amount = validateAmount(operation, request.getAmount());
        String reason = validateReason(request.getReason());
        Double expected = request.getExpectedClosingBalance();
        if (expected == null || !Double.isFinite(expected)) {
            throw new InvalidOperationException(
                    "Review the adjustment preview before applying it; the previous balance is required.");
        }

        // Re-read under the row lock; never trust the preview's numbers.
        double previous = round2(nz(balance.getClosingBalance()));
        if (Math.abs(previous - expected) >= EPSILON) {
            throw new InvalidOperationException("This leave balance was changed by another action (now "
                    + format(previous) + " days). Review the latest balance and apply the adjustment again.");
        }

        double delta = effectiveDelta(operation, amount, previous);
        if (Math.abs(delta) < EPSILON) {
            throw new InvalidOperationException(
                    "The balance is already " + format(previous) + " days; no adjustment is needed.");
        }

        double newAdjusted = round2(nz(balance.getAdjusted()) + delta);
        double projected = round2(nz(balance.getOpeningBalance())
                + nz(balance.getAccrued())
                + nz(balance.getCarriedForward())
                + newAdjusted
                - nz(balance.getEncashed())
                - nz(balance.getAvailed()));

        balance.setAdjusted(newAdjusted);
        balance.setClosingBalance(projected);
        balance.setLastUpdatedOn(LocalDateTime.now(clock));
        balanceRepository.saveAndFlush(balance);

        balanceGuard.checkBalance(balance).ifPresent(violation -> {
            throw new IllegalStateException(
                    "Leave balance invariant violated after adjustment: " + violation.getMessage());
        });

        LeaveBalanceAdjustment audit = adjustmentRepository.saveAndFlush(LeaveBalanceAdjustment.builder()
                .organisationId(balance.getOrganisation().getId())
                .employeeId(balance.getEmployee().getId())
                .employeeLeaveBalanceId(balance.getId())
                .leaveTypeId(balance.getLeaveType().getId())
                .leaveYear(balance.getLeaveYear())
                .operation(operation)
                .requestedAmount(amount)
                .effectiveDelta(delta)
                .previousClosingBalance(previous)
                .newClosingBalance(projected)
                .reason(reason)
                .performedByUserId(actor.userId())
                .performedByName(actor.name())
                .performedAt(LocalDateTime.now(clock))
                .build());

        log.info("Leave balance {} adjusted by {} ({} {} days): {} -> {}, actor user {}",
                balance.getId(), delta, operation, amount, previous, projected, actor.userId());

        return LeaveBalanceAdjustmentResultDTO.builder()
                .balance(toBalanceDto(balance))
                .adjustment(toDto(audit, balance.getEmployee(), balance.getLeaveType()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceAdjustmentDTO> history(Long organisationId, Long employeeId, Long leaveTypeId,
            String leaveYear) {
        String year = (leaveYear == null || leaveYear.isBlank()) ? null : leaveYear.trim();
        return mapHistory(adjustmentRepository.search(organisationId, employeeId, leaveTypeId, year));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceAdjustmentDTO> historyForBalance(Long organisationId, Long balanceId) {
        EmployeeLeaveBalance balance = requireBalance(organisationId, balanceId);
        return mapHistory(adjustmentRepository.findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(balance.getId()));
    }

    private List<LeaveBalanceAdjustmentDTO> mapHistory(List<LeaveBalanceAdjustment> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, Employee> employees = employeeRepository
                .findAllById(rows.stream().map(LeaveBalanceAdjustment::getEmployeeId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        Map<Long, LeaveType> leaveTypes = leaveTypeRepository
                .findAllById(rows.stream().map(LeaveBalanceAdjustment::getLeaveTypeId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(LeaveType::getId, Function.identity()));

        return rows.stream()
                .map(row -> toDto(row, employees.get(row.getEmployeeId()), leaveTypes.get(row.getLeaveTypeId())))
                .toList();
    }

    private EmployeeLeaveBalance requireBalance(Long organisationId, Long balanceId) {
        EmployeeLeaveBalance balance = balanceRepository.findById(balanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance", "id", balanceId));
        requireSameOrganisation(organisationId, balance);
        return balance;
    }

    private void requireSameOrganisation(Long organisationId, EmployeeLeaveBalance balance) {
        if (organisationId == null || balance.getOrganisation() == null
                || !organisationId.equals(balance.getOrganisation().getId())) {
            throw new AccessDeniedException("This leave balance belongs to another organisation.");
        }
        if (balance.getEmployee() == null || balance.getLeaveType() == null) {
            throw new InvalidOperationException("This leave balance is incomplete and cannot be adjusted.");
        }
    }

    private void requireAdjuster(AdjustmentActor actor) {
        if (actor == null) {
            throw new AccessDeniedException("Only organisation admins can adjust leave balances.");
        }
        String role = actor.systemRole();
        if (!"ORG_ADMIN".equals(role) && !"SUPER_ADMIN".equals(role)) {
            throw new AccessDeniedException("Only ORG_ADMIN or SUPER_ADMIN can adjust leave balances.");
        }
    }

    private void requireNotSelfAdjustment(EmployeeLeaveBalance balance, AdjustmentActor actor) {
        if (actor.employeeId() != null && actor.employeeId().equals(balance.getEmployee().getId())) {
            throw new AccessDeniedException("You cannot adjust your own leave balance.");
        }
    }

    private void requireAdjustable(EmployeeLeaveBalance balance) {
        if (balance.getBalanceStatus() == EmployeeLeaveBalance.BalanceStatus.ARCHIVED) {
            throw new InvalidOperationException("Archived leave balances cannot be adjusted.");
        }
    }

    private Operation parseOperation(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidOperationException("Select an adjustment operation: CREDIT, DEBIT or SET_BALANCE.");
        }
        try {
            return Operation.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidOperationException("Unsupported adjustment operation: " + value);
        }
    }

    private double validateAmount(Operation operation, Double value) {
        if (value == null || !Double.isFinite(value)) {
            throw new InvalidOperationException("Enter a valid number of days.");
        }
        double amount = round2(value);
        if (operation != Operation.SET_BALANCE && amount <= 0) {
            throw new InvalidOperationException("The adjustment amount must be greater than 0 days.");
        }
        return amount;
    }

    private String validateReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidOperationException("A reason is required for every leave balance adjustment.");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX_LENGTH) {
            throw new InvalidOperationException("The reason must be " + REASON_MAX_LENGTH + " characters or fewer.");
        }
        return trimmed;
    }

    private double effectiveDelta(Operation operation, double amount, double current) {
        return switch (operation) {
            case CREDIT -> amount;
            case DEBIT -> -amount;
            case SET_BALANCE -> round2(amount - current);
        };
    }

    private EmployeeLeaveBalanceDTO toBalanceDto(EmployeeLeaveBalance balance) {
        return EmployeeLeaveBalanceDTO.builder()
                .id(balance.getId())
                .employeeId(balance.getEmployee().getId())
                .employeeName(employeeName(balance.getEmployee()))
                .employeeCode(balance.getEmployee().getEmployeeCode())
                .departmentName(balance.getEmployee().getDepartment() != null
                        ? balance.getEmployee().getDepartment().getName()
                        : "-")
                .designationName(balance.getEmployee().getDesignation() != null
                        ? balance.getEmployee().getDesignation().getTitle()
                        : "-")
                .leaveTypeId(balance.getLeaveType().getId())
                .leaveTypeName(balance.getLeaveType().getName())
                .isPaid(balance.getLeaveType().getIsPaid())
                .leaveYear(balance.getLeaveYear())
                .openingBalance(nz(balance.getOpeningBalance()))
                .accrued(nz(balance.getAccrued()))
                .availed(nz(balance.getAvailed()))
                .carriedForward(nz(balance.getCarriedForward()))
                .adjusted(nz(balance.getAdjusted()))
                .encashed(nz(balance.getEncashed()))
                .closingBalance(nz(balance.getClosingBalance()))
                .build();
    }

    private LeaveBalanceAdjustmentDTO toDto(LeaveBalanceAdjustment row, Employee employee, LeaveType leaveType) {
        return LeaveBalanceAdjustmentDTO.builder()
                .id(row.getId())
                .organisationId(row.getOrganisationId())
                .employeeId(row.getEmployeeId())
                .employeeName(employee != null ? employeeName(employee) : "N/A")
                .employeeCode(employee != null ? employee.getEmployeeCode() : null)
                .employeeLeaveBalanceId(row.getEmployeeLeaveBalanceId())
                .leaveTypeId(row.getLeaveTypeId())
                .leaveTypeName(leaveType != null ? leaveType.getName() : "N/A")
                .leaveYear(row.getLeaveYear())
                .operation(row.getOperation().name())
                .requestedAmount(row.getRequestedAmount())
                .effectiveDelta(row.getEffectiveDelta())
                .previousClosingBalance(row.getPreviousClosingBalance())
                .newClosingBalance(row.getNewClosingBalance())
                .reason(row.getReason())
                .performedByUserId(row.getPerformedByUserId())
                .performedByName(row.getPerformedByName())
                .performedAt(row.getPerformedAt())
                .build();
    }

    private String employeeName(Employee employee) {
        if (employee == null) {
            return "N/A";
        }
        String name = ((employee.getFirstName() != null ? employee.getFirstName() : "")
                + (employee.getLastName() != null ? " " + employee.getLastName() : "")).trim();
        return name.isEmpty() ? "N/A" : name;
    }

    private String format(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private double nz(Double value) {
        return value == null ? 0.0 : value;
    }
}
