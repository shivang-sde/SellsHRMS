package com.sellspark.SellsHRMS.dto.leave.adjustment;

import lombok.*;

/** Read-only projection of what an adjustment would do. Never mutates data. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveBalanceAdjustmentPreviewDTO {

    private Long balanceId;
    private Long employeeId;
    private String employeeName;
    private String employeeCode;
    private Long leaveTypeId;
    private String leaveTypeName;
    private String leaveYear;

    private Double currentClosingBalance;
    private String operation;
    private Double requestedAmount;
    /** Signed change that would be applied to the balance. */
    private Double effectiveDelta;
    private Double projectedClosingBalance;
}
