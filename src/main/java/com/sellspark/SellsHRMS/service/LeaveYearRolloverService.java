package com.sellspark.SellsHRMS.service;

import java.util.List;

import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearOptionDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverPlanDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverResultDTO;

/**
 * Leave year rollover: previews and safely creates the missing
 * employee/leave-type balance rows for the current or next leave year,
 * including eligible carry-forward from the previous year's closing balance.
 */
public interface LeaveYearRolloverService {

    /** Current and immediately upcoming leave year, the only prepares allowed. */
    List<LeaveYearOptionDTO> availableYears(Long organisationId);

    /** Read-only preview of what preparation would create. */
    LeaveYearRolloverPlanDTO preview(Long organisationId, String leaveYear);

    /** Creates only the missing rows; existing rows are never touched. */
    LeaveYearRolloverResultDTO prepare(Long organisationId, String leaveYear, AdjustmentActor actor);

    /**
     * Lifecycle hook used when an employee is onboarded: applies the same
     * policy, eligibility and carry-forward rules for one employee and returns
     * the number of rows created.
     */
    int initializeEmployee(Long organisationId, Long employeeId, String leaveYear);

    /**
     * Lifecycle hook used when a leave type is added during an already initialized
     * leave year: applies the same eligibility, opening balance, accrual and
     * carry-forward rules to that one type for every eligible employee, never
     * touching rows that already exist. Returns the number of rows created.
     */
    int initializeLeaveType(Long organisationId, Long leaveTypeId, String leaveYear);
}
