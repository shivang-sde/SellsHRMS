package com.sellspark.SellsHRMS.dto.leave.rollover;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A leave year an organisation admin is allowed to prepare balances for. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveYearOptionDTO {

    private String leaveYear;
    private LocalDate leaveYearStart;
    private LocalDate leaveYearEnd;
    /** True for the leave year that contains today. */
    private boolean currentYear;
    /** Balance rows that already exist for this leave year. */
    private long initializedRows;
}
