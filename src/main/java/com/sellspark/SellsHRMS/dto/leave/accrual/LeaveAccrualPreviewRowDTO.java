package com.sellspark.SellsHRMS.dto.leave.accrual;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One employee/leave-type expected monthly credit. Numeric values retain
 * two-decimal calculation precision; {@code *Display} values apply the
 * one-decimal display policy and are never used for persistence.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveAccrualPreviewRowDTO {
    private Long employeeId;
    private String employeeCode;
    private String employeeName;
    private Long leaveTypeId;
    private String leaveTypeName;
    private Long balanceId;
    private LocalDate joiningDate;

    private BigDecimal existingAccrued;
    private String existingAccruedDisplay;
    private BigDecimal annualCap;
    private String annualCapDisplay;
    private BigDecimal remainingEntitlement;
    private String remainingEntitlementDisplay;
    private BigDecimal expectedCredit;
    private String expectedCreditDisplay;
    private BigDecimal projectedAccrued;
    private String projectedAccruedDisplay;

    private Long eligibleDays;
    private Long totalDays;
    private String calculationBasis;
}
