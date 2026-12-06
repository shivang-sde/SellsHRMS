package com.sellspark.SellsHRMS.service;

import java.util.List;

import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentRequest;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentResultDTO;

public interface LeaveBalanceAdjustmentService {

    EmployeeLeaveBalanceDTO getBalance(Long organisationId, Long balanceId);

    LeaveBalanceAdjustmentPreviewDTO preview(Long organisationId, Long balanceId,
            LeaveBalanceAdjustmentRequest request);

    LeaveBalanceAdjustmentResultDTO apply(Long organisationId, Long balanceId,
            LeaveBalanceAdjustmentRequest request, AdjustmentActor actor);

    List<LeaveBalanceAdjustmentDTO> history(Long organisationId, Long employeeId, Long leaveTypeId, String leaveYear);

    List<LeaveBalanceAdjustmentDTO> historyForBalance(Long organisationId, Long balanceId);
}
