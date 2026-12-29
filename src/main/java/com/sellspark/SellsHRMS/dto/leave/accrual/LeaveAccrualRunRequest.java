package com.sellspark.SellsHRMS.dto.leave.accrual;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Explicit monthly accrual period in {@code YYYY-MM} form. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveAccrualRunRequest {
    private String period;
}
