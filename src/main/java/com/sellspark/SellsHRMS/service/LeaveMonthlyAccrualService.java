package com.sellspark.SellsHRMS.service;

import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;

public interface LeaveMonthlyAccrualService {

    LeaveAccrualPreviewDTO preview(Long organisationId, String period);

    LeaveAccrualRunResultDTO executeManual(Long organisationId, String period, AdjustmentActor actor);

    LeaveAccrualRunResultDTO executeScheduled(Long organisationId);
}
