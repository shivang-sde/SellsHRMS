package com.sellspark.SellsHRMS.dto.leave.rollover;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Totals shown above the preparation preview table. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveYearRolloverSummaryDTO {

    private long eligibleRows;
    private long alreadyInitializedRows;
    private long skippedRows;
    private long skippedEmployees;
    private long skippedLeaveTypes;
    private long needsConfigurationRows;
    private long totalEmployees;
    private double totalCarryForward;
}
