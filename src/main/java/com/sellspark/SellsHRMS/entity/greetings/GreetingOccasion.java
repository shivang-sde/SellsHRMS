package com.sellspark.SellsHRMS.entity.greetings;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;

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
@Table(name = "tbl_greeting_occasions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_greeting_occasion_org_key", columnNames = { "organisation_id", "occasion_key" }),
        @UniqueConstraint(name = "uk_greeting_occasion_org_catalog", columnNames = { "organisation_id",
                "system_catalog_id" }),
        @UniqueConstraint(name = "uk_greeting_occasion_id_org", columnNames = { "id", "organisation_id" })
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GreetingOccasion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_catalog_id")
    private GreetingOccasionCatalog systemCatalog;

    @Column(name = "occasion_key", nullable = false, length = 64)
    private String occasionKey;

    @Column(name = "occasion_name", nullable = false, length = 120)
    private String occasionName;

    @Column(length = 500)
    private String description;

    @Builder.Default
    @Column(nullable = false)
    private Boolean enabled = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "recurrence_type", nullable = false, length = 32)
    private GreetingRecurrenceType recurrenceType;

    @Column(name = "fixed_date")
    private LocalDate fixedDate;

    @Column(name = "annual_month")
    private Integer annualMonth;

    @Column(name = "annual_day")
    private Integer annualDay;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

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
