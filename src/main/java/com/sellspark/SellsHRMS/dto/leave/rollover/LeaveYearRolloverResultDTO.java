package com.sellspark.SellsHRMS.dto.leave.rollover;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Outcome of a confirmed leave-year preparation. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveYearRolloverResultDTO {

    private String leaveYear;
    private long createdRows;
    private long alreadyInitializedRows;
    private long skippedRows;
    private long skippedEmployees;
    private long needsConfigurationRows;
    private long failedRows;
    private double totalCarryForward;
    private String message;

    @Builder.Default
    private List<LeaveYearRolloverRowDTO> created = new ArrayList<>();
}
