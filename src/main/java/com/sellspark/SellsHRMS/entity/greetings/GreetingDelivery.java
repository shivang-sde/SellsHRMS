package com.sellspark.SellsHRMS.entity.greetings;

import java.time.LocalDateTime;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_greeting_deliveries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_greeting_delivery_occurrence_employee_audience", columnNames = {
                "occurrence_id", "employee_id", "audience" }),
        @UniqueConstraint(name = "uk_greeting_delivery_id_org", columnNames = { "id", "organisation_id" })
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GreetingDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "occurrence_id", nullable = false)
    private GreetingOccurrence occurrence;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private GreetingDeliveryStatus status = GreetingDeliveryStatus.PENDING;

    @Builder.Default
    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @Column(name = "next_attempt_at")
    private LocalDateTime nextAttemptAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "failure_code", length = 128)
    private String failureCode;

    @Column(name = "claim_token", length = 64)
    private String claimToken;

    @Column(name = "processing_started_at")
    private LocalDateTime processingStartedAt;

    @Column(name = "claim_expires_at")
    private LocalDateTime claimExpiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "template_mode", length = 16)
    private GreetingTemplateMode templateMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience", length = 32)
    private GreetingTemplateAudience audience;

    @Column(name = "template_default_id")
    private Long templateDefaultId;

    @Column(name = "template_default_version")
    private Integer templateDefaultVersion;

    @Column(name = "custom_subject_snapshot", length = 500)
    private String customSubjectSnapshot;

    @Column(name = "custom_html_snapshot", columnDefinition = "LONGTEXT")
    private String customHtmlSnapshot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_reason", length = 500)
    private String resolvedReason;

    public void transitionTo(GreetingDeliveryStatus target, String failureCode) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Illegal greeting delivery status transition: " + status + " -> " + target);
        }
        status = target;
        if (target != GreetingDeliveryStatus.PROCESSING) {
            claimToken = null;
            claimExpiresAt = null;
        }
        if (target == GreetingDeliveryStatus.SENT) {
            sentAt = LocalDateTime.now();
            this.failureCode = null;
        } else if (target == GreetingDeliveryStatus.FAILED || target == GreetingDeliveryStatus.SKIPPED
                || target == GreetingDeliveryStatus.UNKNOWN) {
            this.failureCode = failureCode;
        }
    }

    @PrePersist
    void onCreate() {
        if (audience == null) {
            audience = GreetingTemplateAudience.PERSONAL;
        }
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
