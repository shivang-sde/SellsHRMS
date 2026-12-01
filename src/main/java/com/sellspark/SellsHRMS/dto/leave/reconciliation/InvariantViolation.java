package com.sellspark.SellsHRMS.dto.leave.reconciliation;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvariantViolation {

    /** Invariant code: I1..I7. */
    private String type;

    private Long employeeId;

    /** BALANCE, LEAVE, ATTENDANCE_SUMMARY or EMPLOYEE. */
    private String entityType;

    private Long entityId;

    private String expected;

    private String actual;

    private String message;
}
