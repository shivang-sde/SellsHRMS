package com.sellspark.SellsHRMS.dto.leave.accrual;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Read-only preview of a monthly accrual run; creates no run or balance change. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveAccrualPreviewDTO {
    private Long organisationId;
    private String organisationName;
    private String leaveYear;
    private LocalDate leaveYearStart;
    private LocalDate leaveYearEnd;
    private String period;
    private LocalDate periodStart;
    private LocalDate periodEnd;

    private int eligibleRowCount;
    private int eligibleEmployeeCount;
    private int eligibleLeaveTypeCount;
    private BigDecimal totalProposedCredit;
    private String totalProposedCreditDisplay;
    private List<LeaveAccrualPreviewRowDTO> rows;
}
