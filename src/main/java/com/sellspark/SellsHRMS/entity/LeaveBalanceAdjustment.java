package com.sellspark.SellsHRMS.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.*;

/**
 * Permanent audit row written for every administrative leave balance
 * adjustment.
 *
 * Rows are append-only: an incorrect adjustment is corrected by writing a new
 * compensating adjustment, never by editing or deleting an existing row. The
 * signed {@code effectiveDelta} is what was added to the persisted
 * {@code adjusted} column of the balance, so the history can always be summed
 * back to the current balance.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "tbl_leave_balance_adjustment")
public class LeaveBalanceAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "employee_leave_balance_id", nullable = false)
    private Long employeeLeaveBalanceId;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(name = "leave_year", nullable = false, length = 20)
    private String leaveYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false, length = 20)
    private Operation operation;

    /** Days requested for CREDIT/DEBIT, or the requested target for SET_BALANCE. */
    @Column(name = "requested_amount", nullable = false)
    private Double requestedAmount;

    /** Signed change actually applied to the balance. */
    @Column(name = "effective_delta", nullable = false)
    private Double effectiveDelta;

    @Column(name = "previous_closing_balance", nullable = false)
    private Double previousClosingBalance;

    @Column(name = "new_closing_balance", nullable = false)
    private Double newClosingBalance;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "performed_by_user_id")
    private Long performedByUserId;

    @Column(name = "performed_by_name", length = 150)
    private String performedByName;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    public enum Operation {
        CREDIT, DEBIT, SET_BALANCE
    }
}
