package com.sellspark.SellsHRMS.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.*;

/**
 * One monthly leave accrual run for an organisation, leave year and period.
 * The unique key is the database-enforced idempotency guard.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "tbl_leave_accrual_run",
        uniqueConstraints = @UniqueConstraint(name = "uk_leave_accrual_run_scope",
                columnNames = {"organisation_id", "leave_year", "period"}))
public class LeaveAccrualRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "leave_year", nullable = false, length = 20)
    private String leaveYear;

    @Column(name = "period", nullable = false, length = 7)
    private String period;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RunStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_source", nullable = false, length = 20)
    private TriggerSource triggerSource;

    @Column(name = "initiated_by_user_id")
    private Long initiatedByUserId;

    @Column(name = "initiated_by_name", length = 150)
    private String initiatedByName;

    @Builder.Default
    @Column(name = "eligible_row_count", nullable = false)
    private Integer eligibleRowCount = 0;

    @Builder.Default
    @Column(name = "credited_row_count", nullable = false)
    private Integer creditedRowCount = 0;

    @Builder.Default
    @Column(name = "total_credited", nullable = false)
    private Double totalCredited = 0.0;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "failure_info", length = 500)
    private String failureInfo;

    public enum RunStatus {
        PROCESSING, COMPLETED, FAILED
    }

    public enum TriggerSource {
        SCHEDULED, MANUAL
    }
}
