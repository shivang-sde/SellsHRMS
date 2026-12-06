package com.sellspark.SellsHRMS.dto.leave.adjustment;

import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;

import lombok.*;

/** Result of a successfully applied adjustment. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveBalanceAdjustmentResultDTO {

    private EmployeeLeaveBalanceDTO balance;
    private LeaveBalanceAdjustmentDTO adjustment;
}
