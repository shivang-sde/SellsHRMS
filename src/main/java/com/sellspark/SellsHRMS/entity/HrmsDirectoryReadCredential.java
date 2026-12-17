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
 * Dedicated, narrowly scoped credential used by trusted service callers (such as Connect)
 * to read the HRMS directory snapshot. Only a secure hash of the opaque credential is
 * persisted; the raw value is returned exactly once at generation/rotation time.
 */
@Entity
@Table(name = "tbl_hrms_directory_read_credential",
        indexes = {
                @Index(name = "idx_hrms_dir_cred_org", columnList = "organisation_id"),
                @Index(name = "idx_hrms_dir_cred_prefix", columnList = "key_prefix")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HrmsDirectoryReadCredential {

    public static final String SCOPE_DIRECTORY_READ = "directory:read";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @Column(name = "key_hash", nullable = false, length = 64, unique = true)
    private String keyHash;

    @Column(name = "key_prefix", nullable = false, length = 16)
    private String keyPrefix;

    @Column(name = "scope", nullable = false, length = 64)
    @Builder.Default
    private String scope = SCOPE_DIRECTORY_READ;

    @Column(name = "label", length = 120)
    private String label;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = Boolean.TRUE;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_reason", length = 255)
    private String revokedReason;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (isActive == null) {
            isActive = Boolean.TRUE;
        }
        if (scope == null || scope.isBlank()) {
            scope = SCOPE_DIRECTORY_READ;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}