package com.sellspark.SellsHRMS.entity.greetings;

import java.time.LocalDateTime;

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
@Table(name = "tbl_greeting_occurrences", uniqueConstraints = {
        @UniqueConstraint(name = "uk_greeting_occurrence_id_org", columnNames = { "id", "organisation_id" }),
        @UniqueConstraint(name = "uk_greeting_occurrence_org_occasion_year_subject", columnNames = {
                "organisation_id", "occasion_id", "occurrence_year", "subject_key" })
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GreetingOccurrence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "occasion_id", nullable = false)
    private GreetingOccasion occasion;

    /**
     * Employee this occurrence is about for employee-based occasions. NULL for
     * organisation-wide occurrences.
     */
    @Column(name = "subject_employee_id")
    private Long subjectEmployeeId;

    /**
     * Database-generated discriminator that lets one organisation-wide row and
     * many employee-scoped rows coexist for the same occasion and year.
     */
    @Column(name = "subject_key", insertable = false, updatable = false,
            columnDefinition = "BIGINT GENERATED ALWAYS AS (COALESCE(subject_employee_id, 0))")
    private Long subjectKey;

    @Column(name = "occurrence_year", nullable = false)
    private Integer occurrenceYear;

    @Column(name = "scheduled_local_datetime", nullable = false)
    private LocalDateTime scheduledLocalDateTime;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Column(name = "scheduled_at_utc", nullable = false)
    private LocalDateTime scheduledAtUtc;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private GreetingOccurrenceStatus status = GreetingOccurrenceStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
