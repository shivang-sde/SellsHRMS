package com.sellspark.SellsHRMS.dto.leave.rollover;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Confirmation payload: only the target leave year, everything else is recomputed server side. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LeaveYearRolloverRequest {

    private String leaveYear;
}
