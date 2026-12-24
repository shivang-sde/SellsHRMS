package com.sellspark.SellsHRMS.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.*;

/**
 * Audit row written for every manual attendance edit performed by a manager or
 * administrator. Before/after values are mandatory so a correction can always be
 * explained and, if needed, reversed by hand.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "tbl_attendance_audit")
public class AttendanceAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "summary_id", nullable = false)
    private Long summaryId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "editor_id")
    private Long editorId;

    @Column(name = "editor_role", length = 50)
    private String editorRole;

    @Column(name = "attendance_date", nullable = false)
    private java.time.LocalDate attendanceDate;

    @Column(name = "old_punch_in")
    private java.time.Instant oldPunchIn;

    @Column(name = "old_punch_out")
    private java.time.Instant oldPunchOut;

    @Column(name = "old_status", length = 30)
    private String oldStatus;

    @Column(name = "new_punch_in")
    private java.time.Instant newPunchIn;

    @Column(name = "new_punch_out")
    private java.time.Instant newPunchOut;

    @Column(name = "new_status", length = 30)
    private String newStatus;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "edited_at", nullable = false)
    private LocalDateTime editedAt;

    @PrePersist
    protected void onCreate() {
        if (editedAt == null) {
            editedAt = LocalDateTime.now();
        }
    }
}
