package com.sellspark.SellsHRMS.entity.greetings;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "tbl_greeting_occasion_catalog", uniqueConstraints = {
        @UniqueConstraint(name = "uk_greeting_catalog_key", columnNames = "occasion_key")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GreetingOccasionCatalog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occasion_key", nullable = false, length = 64)
    private String occasionKey;

    @Column(name = "occasion_name", nullable = false, length = 120)
    private String occasionName;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_recurrence_type", nullable = false, length = 32)
    private GreetingRecurrenceType defaultRecurrenceType;

    @Column(name = "default_fixed_date")
    private LocalDate defaultFixedDate;

    @Column(name = "default_annual_month")
    private Integer defaultAnnualMonth;

    @Column(name = "default_annual_day")
    private Integer defaultAnnualDay;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean active = true;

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
