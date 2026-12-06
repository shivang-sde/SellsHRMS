package com.sellspark.SellsHRMS.dto.leave.adjustment;

/** Authenticated org-admin performing an adjustment. */
public record AdjustmentActor(Long userId, Long employeeId, String name, String systemRole) {
}
