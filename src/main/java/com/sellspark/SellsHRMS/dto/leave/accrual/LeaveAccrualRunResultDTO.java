package com.sellspark.SellsHRMS.dto.leave.accrual;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.RunStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.TriggerSource;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Safe result of a manual or scheduled accrual request. Failure details stay
 * in server logs and the run row; this DTO never exposes exception text.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveAccrualRunResultDTO {

    public enum Outcome {
        COMPLETED, ALREADY_COMPLETED, PROCESSING, FAILED
    }

    private Long runId;
    private Long organisationId;
    private String leaveYear;
    private String period;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private RunStatus status;
    private Outcome outcome;
    private TriggerSource triggerSource;
    private int eligibleRowCount;
    private int creditedRowCount;
    private BigDecimal totalCredited;
    private String totalCreditedDisplay;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long initiatedByUserId;
    private String initiatedByName;
    private String message;
}
