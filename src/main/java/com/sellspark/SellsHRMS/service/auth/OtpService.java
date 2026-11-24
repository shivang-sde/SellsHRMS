package com.sellspark.SellsHRMS.service.auth;

import java.time.LocalDateTime;

public interface OtpService {

    /**
     * Generate a new OTP for a given identifier (email or phone)
     * 
     * @param identifier the email or phone number
     * @return generated OTP code (for simulation only)
     */
    String generateOtp(String identifier);

    /**
     * Validate an OTP for a given identifier.
     * Marks it as used if valid.
     * 
     * @param identifier email or phone
     * @param otpCode    OTP code to validate
     * @return true if valid
     */
    boolean validateOtp(String identifier, String otpCode);

    LoginOtpIssue issueLoginOtp(Long userId, Long organisationId);

    LoginOtpVerification verifyLoginOtp(
            Long userId, Long organisationId, String challengeId, String otpCode);

    LoginOtpResend resendLoginOtp(Long userId, Long organisationId, String challengeId);

    void cancelLoginOtp(Long userId, Long organisationId, String challengeId);

    record LoginOtpIssue(
            String challengeId,
            String code,
            LocalDateTime expiresAt,
            LocalDateTime challengeExpiresAt,
            LocalDateTime resendAvailableAt) {
    }

    enum LoginOtpVerification {
        VERIFIED,
        INVALID,
        EXPIRED,
        LOCKED
    }

    enum LoginOtpResendStatus {
        SENT,
        COOLDOWN,
        RATE_LIMITED,
        EXPIRED,
        LOCKED,
        NOT_FOUND
    }

    record LoginOtpResend(
            LoginOtpResendStatus status,
            LoginOtpIssue issue,
            long retryAfterSeconds) {
    }
}
