package com.sellspark.SellsHRMS.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal HRMS-side synchronization record for a remote session owned by
 * Connect (Phase 5.6). Connect remains the owner of session state, consent
 * and audit; this row only scopes the session to an HRMS organisation and
 * requester so it can be listed and reconciled. It never stores credentials,
 * consent assertions, LiveKit passes or key material.
 */
@Entity
@Table(name = "hrms_connect_remote_sessions",
        indexes = {
                @Index(name = "idx_hrms_connect_remote_org", columnList = "organisation_id, sync_status"),
                @Index(name = "idx_hrms_connect_remote_requester", columnList = "requested_by_user_id"),
                @Index(name = "idx_hrms_connect_remote_employee", columnList = "employee_user_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HrmsConnectRemoteSession {

    public static final String SYNC_PENDING = "PENDING";
    public static final String SYNC_SYNCED = "SYNCED";
    public static final String SYNC_FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "requested_by_user_id", nullable = false)
    private Long requestedByUserId;

    @Column(name = "employee_user_id", nullable = false)
    private Long employeeUserId;

    @Column(name = "external_ref", nullable = false, length = 191, unique = true)
    private String externalRef;

    @Column(name = "connect_meeting_id", length = 64)
    private String connectMeetingId;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Column(name = "requested_access", nullable = false, length = 16)
    @Builder.Default
    private String requestedAccess = "view";

    @Column(name = "sync_status", nullable = false, length = 16)
    @Builder.Default
    private String syncStatus = SYNC_PENDING;

    @Column(name = "connect_status", length = 32)
    private String connectStatus;

    @Column(name = "view_status", length = 16)
    private String viewStatus;

    @Column(name = "control_status", length = 16)
    private String controlStatus;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (syncStatus == null) syncStatus = SYNC_PENDING;
        if (requestedAccess == null || requestedAccess.isBlank()) requestedAccess = "view";
        if (version == null) version = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
