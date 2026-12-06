package com.sellspark.SellsHRMS.service.leave;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.sellspark.SellsHRMS.dto.leave.reconciliation.InvariantViolation;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;

import lombok.RequiredArgsConstructor;

/**
 * Post-action guard for balance mutations. Any code path that changes an
 * approved leave's contribution to a balance must call this afterwards; a
 * violation means the mutation targeted the wrong row or drifted from I1/I2 and
 * the surrounding transaction must roll back.
 */
@Component
@RequiredArgsConstructor
public class LeaveBalanceGuard {

    static final double EPSILON = 0.01;

    private final EmployeeLeaveBalanceRepository balanceRepository;
    private final LeaveRepository leaveRepository;

    public Optional<InvariantViolation> checkBalance(Long employeeId, Long leaveTypeId, String leaveYear) {
        Optional<EmployeeLeaveBalance> maybeBalance = balanceRepository
                .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(employeeId, leaveTypeId, leaveYear);
        if (maybeBalance.isEmpty()) {
            return Optional.of(InvariantViolation.builder()
                    .type("I1")
                    .employeeId(employeeId)
                    .entityType("BALANCE")
                    .expected("balance row for leaveYear=" + leaveYear)
                    .actual("missing")
                    .message("No leave balance row exists for employee " + employeeId
                            + ", leave type " + leaveTypeId + ", leave year " + leaveYear)
                    .build());
        }
        return checkBalance(maybeBalance.get());
    }

    public Optional<InvariantViolation> checkBalance(EmployeeLeaveBalance balance) {
        double storedAvailed = nz(balance.getAvailed());
        double expectedAvailed = nz(leaveRepository.sumApprovedLeaveDays(
                balance.getEmployee().getId(),
                balance.getLeaveType().getId(),
                balance.getLeaveYear()));

        if (Math.abs(storedAvailed - expectedAvailed) >= EPSILON) {
            return Optional.of(InvariantViolation.builder()
                    .type("I1")
                    .employeeId(balance.getEmployee().getId())
                    .entityType("BALANCE")
                    .entityId(balance.getId())
                    .expected(String.valueOf(expectedAvailed))
                    .actual(String.valueOf(storedAvailed))
                    .message("Balance availed " + storedAvailed + " does not match APPROVE leave days "
                            + expectedAvailed + " for leave year " + balance.getLeaveYear())
                    .build());
        }

        double expectedClosing = nz(balance.getOpeningBalance())
                + nz(balance.getAccrued())
                + nz(balance.getCarriedForward())
                + nz(balance.getAdjusted())
                - nz(balance.getEncashed())
                - storedAvailed;
        double storedClosing = nz(balance.getClosingBalance());
        if (Math.abs(storedClosing - expectedClosing) >= EPSILON) {
            return Optional.of(InvariantViolation.builder()
                    .type("I2")
                    .employeeId(balance.getEmployee().getId())
                    .entityType("BALANCE")
                    .entityId(balance.getId())
                    .expected(String.valueOf(expectedClosing))
                    .actual(String.valueOf(storedClosing))
                    .message("Balance math is broken: closing " + storedClosing + " but components give "
                            + expectedClosing)
                    .build());
        }
        return Optional.empty();
    }

    private double nz(Double value) {
        return value == null ? 0.0 : value;
    }
}
