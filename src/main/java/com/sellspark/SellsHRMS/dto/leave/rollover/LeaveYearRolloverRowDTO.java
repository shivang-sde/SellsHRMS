package com.sellspark.SellsHRMS.dto.leave.rollover;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One employee/leave-type row of a leave-year preparation preview.
 *
 * {@code projectedClosingBalance} is the closing balance the row would be
 * created with (opening + carry-forward + 0 accrued - 0 availed/encashed), or
 * the persisted closing balance when the row already exists.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveYearRolloverRowDTO {

    public enum Status {
        /** Missing row that will be created as previewed. */
        READY,
        /** Row already exists and will be left exactly as it is. */
        ALREADY_INITIALIZED,
        /** Employee/leave-type combination is not eligible for this leave year. */
        SKIPPED,
        /** Leave type configuration is incomplete; the row must not be created. */
        NEEDS_CONFIGURATION
    }

    private Long employeeId;
    private String employeeName;
    private String employeeCode;
    private String employmentType;
    private LocalDate dateOfJoining;

    private Long leaveTypeId;
    private String leaveTypeName;
    private String accrualMethod;
    private Integer annualEntitlement;

    private String previousLeaveYear;
    private Double previousClosingBalance;

    private Boolean carryForwardAllowed;
    private Integer carryForwardLimit;
    private Double carryForwardAmount;
    private String carryForwardReason;

    private Double openingBalance;
    private Double expectedAccrual;
    private Double projectedClosingBalance;

    private Status status;
    private String reason;
}
