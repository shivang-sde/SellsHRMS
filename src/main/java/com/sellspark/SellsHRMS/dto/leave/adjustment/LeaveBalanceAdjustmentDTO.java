package com.sellspark.SellsHRMS.dto.leave.adjustment;

import java.time.LocalDateTime;

import lombok.*;

/** One immutable adjustment history row, as shown to HR. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveBalanceAdjustmentDTO {

    private Long id;
    private Long organisationId;
    private Long employeeId;
    private String employeeName;
    private String employeeCode;
    private Long employeeLeaveBalanceId;
    private Long leaveTypeId;
    private String leaveTypeName;
    private String leaveYear;

    private String operation;
    private Double requestedAmount;
    private Double effectiveDelta;
    private Double previousClosingBalance;
    private Double newClosingBalance;
    private String reason;

    private Long performedByUserId;
    private String performedByName;
    private LocalDateTime performedAt;
}
