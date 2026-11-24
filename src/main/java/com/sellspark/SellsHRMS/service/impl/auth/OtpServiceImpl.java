package com.sellspark.SellsHRMS.service.impl.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.auth.OtpToken;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.repository.auth.OtpTokenRepository;
import com.sellspark.SellsHRMS.service.auth.OtpService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class OtpServiceImpl implements OtpService {

    private static final String GENERAL_PURPOSE = "GENERAL";
    private static final String LOGIN_PURPOSE = "LOGIN";
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final int MAX_GENERATIONS_PER_WINDOW = 5;
    private static final Duration GENERATION_WINDOW = Duration.ofMinutes(15);
    private static final Duration LOGIN_OTP_LIFETIME = Duration.ofMinutes(5);
    private static final Duration LOGIN_CHALLENGE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final OtpTokenRepository otpTokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public String generateOtp(String identifier) {
        String code = randomCode(7);
        LocalDateTime now = LocalDateTime.now();
        List<OtpToken> existing = otpTokenRepository.findByIdentifierAndPurposeForUpdate(identifier, GENERAL_PURPOSE);
        OtpToken token = existing.isEmpty() ? new OtpToken() : existing.get(0);
        token.setIdentifier(identifier);
        token.setOtpCode(passwordEncoder.encode(code));
        token.setPurpose(GENERAL_PURPOSE);
        token.setUserId(null);
        token.setOrganisationId(null);
        token.setChallengeId(null);
        token.setFailedAttempts(0);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusMinutes(10));
        token.setChallengeExpiresAt(null);
        token.setGenerationWindowStartedAt(null);
        token.setGenerationCount(0);
        token.setResendAvailableAt(null);
        token.setUsed(false);
        otpTokenRepository.save(token);
        return code;
    }

    @Override
    public boolean validateOtp(String identifier, String otpCode) {
        List<OtpToken> tokens = otpTokenRepository
                .findUnusedByIdentifierAndPurposeForUpdate(identifier, GENERAL_PURPOSE);
        if (tokens.isEmpty()) {
            throw new HRMSException("OTP is invalid or expired", "OTP_NOT_FOUND", HttpStatus.BAD_REQUEST);
        }

        OtpToken token = tokens.get(0);
        if (token.getExpiresAt() == null || token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            throw new HRMSException("OTP is invalid or expired", "OTP_EXPIRED", HttpStatus.BAD_REQUEST);
        }
        if (!matchesCode(otpCode, token.getOtpCode(), true)) {
            throw new HRMSException("OTP is invalid or expired", "OTP_INVALID", HttpStatus.BAD_REQUEST);
        }

        token.setUsed(true);
        otpTokenRepository.save(token);
        return true;
    }

    @Override
    public LoginOtpIssue issueLoginOtp(Long userId, Long organisationId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new HRMSException("Unable to start login verification",
                        "OTP_CHALLENGE_INVALID", HttpStatus.UNAUTHORIZED));
        if (!Boolean.TRUE.equals(user.getIsActive())
                || user.getOrganisation() == null
                || !organisationId.equals(user.getOrganisation().getId())
                || user.getSystemRole() == User.SystemRole.SUPER_ADMIN) {
            throw new HRMSException("Unable to start login verification",
                    "OTP_CHALLENGE_INVALID", HttpStatus.UNAUTHORIZED);
        }

        LocalDateTime now = LocalDateTime.now();
        List<OtpToken> latest = otpTokenRepository
                .findLatestByUserAndPurposeForUpdate(userId, organisationId, LOGIN_PURPOSE);
        LocalDateTime windowStart = now;
        int generationCount = 1;
        if (!latest.isEmpty()) {
            OtpToken previous = latest.get(0);
            LocalDateTime previousWindow = previous.getGenerationWindowStartedAt();
            if (previousWindow != null && previousWindow.plus(GENERATION_WINDOW).isAfter(now)) {
                if (previous.getGenerationCount() >= MAX_GENERATIONS_PER_WINDOW) {
                    throw rateLimited();
                }
                windowStart = previousWindow;
                generationCount = previous.getGenerationCount() + 1;
            }
        }

        otpTokenRepository.findUnusedLoginTokensForUpdate(userId, organisationId, LOGIN_PURPOSE)
                .forEach(token -> {
                    token.setUsed(true);
                    otpTokenRepository.save(token);
                });

        String challengeId = UUID.randomUUID().toString();
        String code = randomCode(6);
        OtpToken token = OtpToken.builder()
                .identifier("LOGIN:" + challengeId)
                .otpCode(passwordEncoder.encode(code))
                .createdAt(now)
                .expiresAt(now.plus(LOGIN_OTP_LIFETIME))
                .challengeExpiresAt(now.plus(LOGIN_CHALLENGE_LIFETIME))
                .purpose(LOGIN_PURPOSE)
                .userId(userId)
                .organisationId(organisationId)
                .challengeId(challengeId)
                .failedAttempts(0)
                .generationWindowStartedAt(windowStart)
                .generationCount(generationCount)
                .resendAvailableAt(now.plus(RESEND_COOLDOWN))
                .used(false)
                .build();
        otpTokenRepository.save(token);
        return issueFor(token, code);
    }

    @Override
    public LoginOtpVerification verifyLoginOtp(
            Long userId, Long organisationId, String challengeId, String otpCode) {
        Optional<OtpToken> tokenOptional = otpTokenRepository.findChallengeForUpdate(
                challengeId, userId, organisationId, LOGIN_PURPOSE);
        if (tokenOptional.isEmpty()) {
            return LoginOtpVerification.INVALID;
        }

        OtpToken token = tokenOptional.get();
        if (Boolean.TRUE.equals(token.getUsed())) {
            return LoginOtpVerification.INVALID;
        }

        LocalDateTime now = LocalDateTime.now();
        if (token.getChallengeExpiresAt() == null || !token.getChallengeExpiresAt().isAfter(now)
                || token.getExpiresAt() == null || !token.getExpiresAt().isAfter(now)) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            return LoginOtpVerification.EXPIRED;
        }
        if (token.getFailedAttempts() >= MAX_LOGIN_ATTEMPTS) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            return LoginOtpVerification.LOCKED;
        }
        if (!matchesCode(otpCode, token.getOtpCode(), false)) {
            int failedAttempts = token.getFailedAttempts() + 1;
            token.setFailedAttempts(failedAttempts);
            if (failedAttempts >= MAX_LOGIN_ATTEMPTS) {
                token.setUsed(true);
            }
            otpTokenRepository.save(token);
            return failedAttempts >= MAX_LOGIN_ATTEMPTS
                    ? LoginOtpVerification.LOCKED
                    : LoginOtpVerification.INVALID;
        }

        token.setUsed(true);
        otpTokenRepository.save(token);
        return LoginOtpVerification.VERIFIED;
    }

    @Override
    public LoginOtpResend resendLoginOtp(Long userId, Long organisationId, String challengeId) {
        User user = userRepository.findByIdForUpdate(userId).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())
                || user.getOrganisation() == null
                || !organisationId.equals(user.getOrganisation().getId())) {
            return new LoginOtpResend(LoginOtpResendStatus.NOT_FOUND, null, 0);
        }

        OtpToken token = otpTokenRepository.findChallengeForUpdate(
                challengeId, userId, organisationId, LOGIN_PURPOSE).orElse(null);
        if (token == null || Boolean.TRUE.equals(token.getUsed())) {
            return new LoginOtpResend(LoginOtpResendStatus.NOT_FOUND, null, 0);
        }

        LocalDateTime now = LocalDateTime.now();
        if (token.getChallengeExpiresAt() == null || !token.getChallengeExpiresAt().isAfter(now)) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            return new LoginOtpResend(LoginOtpResendStatus.EXPIRED, null, 0);
        }
        if (token.getFailedAttempts() >= MAX_LOGIN_ATTEMPTS) {
            token.setUsed(true);
            otpTokenRepository.save(token);
            return new LoginOtpResend(LoginOtpResendStatus.LOCKED, null, 0);
        }
        if (token.getResendAvailableAt() != null && token.getResendAvailableAt().isAfter(now)) {
            long seconds = Math.max(1, Duration.between(now, token.getResendAvailableAt()).toSeconds() + 1);
            return new LoginOtpResend(LoginOtpResendStatus.COOLDOWN, null, seconds);
        }

        LocalDateTime windowStart = token.getGenerationWindowStartedAt();
        int count = token.getGenerationCount();
        if (windowStart == null || !windowStart.plus(GENERATION_WINDOW).isAfter(now)) {
            windowStart = now;
            count = 0;
        }
        if (count >= MAX_GENERATIONS_PER_WINDOW) {
            return new LoginOtpResend(LoginOtpResendStatus.RATE_LIMITED, null, 0);
        }

        String code = randomCode(6);
        token.setOtpCode(passwordEncoder.encode(code));
        token.setExpiresAt(min(now.plus(LOGIN_OTP_LIFETIME), token.getChallengeExpiresAt()));
        token.setGenerationWindowStartedAt(windowStart);
        token.setGenerationCount(count + 1);
        token.setResendAvailableAt(now.plus(RESEND_COOLDOWN));
        otpTokenRepository.save(token);
        return new LoginOtpResend(LoginOtpResendStatus.SENT, issueFor(token, code), 0);
    }

    @Override
    public void cancelLoginOtp(Long userId, Long organisationId, String challengeId) {
        otpTokenRepository.findChallengeForUpdate(
                challengeId, userId, organisationId, LOGIN_PURPOSE)
                .filter(token -> !Boolean.TRUE.equals(token.getUsed()))
                .ifPresent(token -> {
                    token.setUsed(true);
                    otpTokenRepository.save(token);
                });
    }

    private HRMSException rateLimited() {
        return new HRMSException("Please wait before requesting another verification code.",
                "OTP_RATE_LIMITED", HttpStatus.TOO_MANY_REQUESTS);
    }

    private LoginOtpIssue issueFor(OtpToken token, String code) {
        return new LoginOtpIssue(
                token.getChallengeId(),
                code,
                token.getExpiresAt(),
                token.getChallengeExpiresAt(),
                token.getResendAvailableAt());
    }

    private String randomCode(int digits) {
        int value = secureRandom.nextInt((int) Math.pow(10, digits));
        return String.format(java.util.Locale.ROOT, "%0" + digits + "d", value);
    }

    private boolean matchesCode(String candidate, String stored, boolean allowLegacyPlaintext) {
        if (candidate == null || stored == null) {
            return false;
        }
        if (stored.startsWith("$2")) {
            return passwordEncoder.matches(candidate, stored);
        }
        return allowLegacyPlaintext
                && MessageDigest.isEqual(candidate.getBytes(StandardCharsets.UTF_8),
                        stored.getBytes(StandardCharsets.UTF_8));
    }

    private LocalDateTime min(LocalDateTime left, LocalDateTime right) {
        return left.isBefore(right) ? left : right;
    }
}
