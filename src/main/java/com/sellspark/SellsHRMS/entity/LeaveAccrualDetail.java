package com.sellspark.SellsHRMS.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.*;

/**
 * Append-only audit row for one balance credited by a monthly accrual run.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "tbl_leave_accrual_detail",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_leave_accrual_detail_run_balance",
                        columnNames = {"accrual_run_id", "employee_leave_balance_id"}),
                @UniqueConstraint(name = "uk_leave_accrual_detail_scope",
                        columnNames = {"organisation_id", "employee_id", "leave_type_id", "leave_year", "period"})
        })
public class LeaveAccrualDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "accrual_run_id", nullable = false)
    private Long accrualRunId;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_id", nullable = false)
    private Long leaveTypeId;

    @Column(name = "employee_leave_balance_id", nullable = false)
    private Long employeeLeaveBalanceId;

    @Column(name = "leave_year", nullable = false, length = 20)
    private String leaveYear;

    @Column(name = "period", nullable = false, length = 7)
    private String period;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "previous_accrued", nullable = false)
    private Double previousAccrued;

    @Column(name = "credited_amount", nullable = false)
    private Double creditedAmount;

    @Column(name = "new_accrued", nullable = false)
    private Double newAccrued;

    @Column(name = "calculation_basis", nullable = false, length = 1000)
    private String calculationBasis;

    @Column(name = "joining_date")
    private LocalDate joiningDate;

    @Column(name = "annual_entitlement")
    private Double annualEntitlement;

    @Column(name = "annual_cap", nullable = false)
    private Double annualCap;

    @Column(name = "previous_closing_balance", nullable = false)
    private Double previousClosingBalance;

    @Column(name = "new_closing_balance", nullable = false)
    private Double newClosingBalance;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;
}
