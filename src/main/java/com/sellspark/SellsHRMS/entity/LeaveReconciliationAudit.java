package com.sellspark.SellsHRMS.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.*;

/**
 * Audit row written for every balance repaired by
 * {@code LeaveReconciliationService.heal}. Before/after values are mandatory so
 * a repair can always be explained and, if needed, reversed by hand.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "tbl_leave_reconciliation_audit")
public class LeaveReconciliationAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "leave_year", nullable = false, length = 20)
    private String leaveYear;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "leave_type_id")
    private Long leaveTypeId;

    @Column(name = "before_availed")
    private Double beforeAvailed;

    @Column(name = "after_availed")
    private Double afterAvailed;

    @Column(name = "before_closing_balance")
    private Double beforeClosingBalance;

    @Column(name = "after_closing_balance")
    private Double afterClosingBalance;

    @Column(name = "repaired_at", nullable = false)
    private LocalDateTime repairedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @PrePersist
    protected void onCreate() {
        if (repairedAt == null) {
            repairedAt = LocalDateTime.now();
        }
    }
}
