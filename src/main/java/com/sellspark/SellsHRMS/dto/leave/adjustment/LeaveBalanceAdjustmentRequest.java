package com.sellspark.SellsHRMS.dto.leave.adjustment;

import lombok.*;

/**
 * Request body for previewing and applying an administrative leave balance
 * adjustment.
 *
 * {@code expectedClosingBalance} is the closing balance the admin saw in the
 * preview. Applying re-reads the balance under a write lock and rejects the
 * request when it no longer matches, so a stale preview or a duplicate submit
 * can never apply twice.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveBalanceAdjustmentRequest {

    /** CREDIT, DEBIT or SET_BALANCE. */
    private String operation;

    /** Days to add/deduct, or the target closing balance for SET_BALANCE. */
    private Double amount;

    private String reason;

    private Double expectedClosingBalance;
}
