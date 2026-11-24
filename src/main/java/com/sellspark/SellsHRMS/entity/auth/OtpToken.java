package com.sellspark.SellsHRMS.entity.auth;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@Entity
@Table(name = "tbl_otp_token", indexes = {
        @Index(name = "idx_otp_user_org_purpose_created", columnList = "user_id, organisation_id, purpose, created_at")
})
@NoArgsConstructor
@AllArgsConstructor
public class OtpToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String identifier; // email or phone

    private String otpCode;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(10);
    private Boolean used = false;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String purpose = "GENERAL";

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "organisation_id")
    private Long organisationId;

    @Column(name = "challenge_id", unique = true, length = 36)
    private String challengeId;

    @Builder.Default
    @Column(name = "failed_attempts", nullable = false)
    private Integer failedAttempts = 0;

    @Column(name = "challenge_expires_at")
    private LocalDateTime challengeExpiresAt;

    @Column(name = "generation_window_started_at")
    private LocalDateTime generationWindowStartedAt;

    @Builder.Default
    @Column(name = "generation_count", nullable = false)
    private Integer generationCount = 0;

    @Column(name = "resend_available_at")
    private LocalDateTime resendAvailableAt;
}
