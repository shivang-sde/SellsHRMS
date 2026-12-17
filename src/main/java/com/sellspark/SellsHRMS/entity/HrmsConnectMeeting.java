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
 * Minimal HRMS-side synchronization record for a meeting owned by Connect
 * (Phase 5.5). Connect remains the owner of the meeting; this row exists only
 * so an HRMS create can be durable before the remote call, retried with the
 * same stable external reference, and scoped to its organisation.
 */
@Entity
@Table(name = "hrms_connect_meetings",
        indexes = {
                @Index(name = "idx_hrms_connect_meeting_org", columnList = "organisation_id, sync_status"),
                @Index(name = "idx_hrms_connect_meeting_creator", columnList = "created_by_user_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HrmsConnectMeeting {

    public static final String SYNC_PENDING = "PENDING";
    public static final String SYNC_SYNCED = "SYNCED";
    public static final String SYNC_FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "external_ref", nullable = false, length = 191, unique = true)
    private String externalRef;

    @Column(name = "connect_meeting_id", length = 64)
    private String connectMeetingId;

    @Column(name = "meeting_code", length = 32)
    private String meetingCode;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "duration_min", nullable = false)
    @Builder.Default
    private Integer durationMin = 30;

    @Column(name = "timezone", nullable = false, length = 64)
    @Builder.Default
    private String timezone = "Asia/Kolkata";

    @Column(name = "sync_status", nullable = false, length = 16)
    @Builder.Default
    private String syncStatus = SYNC_PENDING;

    @Column(name = "connect_status", length = 16)
    private String connectStatus;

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
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (syncStatus == null) {
            syncStatus = SYNC_PENDING;
        }
        if (durationMin == null) {
            durationMin = 30;
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "Asia/Kolkata";
        }
        if (version == null) {
            version = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
