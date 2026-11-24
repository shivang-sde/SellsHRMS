package com.sellspark.SellsHRMS.service.impl.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.auth.OtpToken;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.repository.auth.OtpTokenRepository;
import com.sellspark.SellsHRMS.service.auth.OtpService;

@ExtendWith(MockitoExtension.class)
class OtpServiceImplLoginTest {

    private static final Long USER_ID = 17L;
    private static final Long ORGANISATION_ID = 29L;
    private static final String CHALLENGE_ID = "cbd3cda5-8e17-4b46-9e80-2b4d73f334b2";

    @Mock
    private OtpTokenRepository otpTokenRepository;

    @Mock
    private UserRepository userRepository;

    private BCryptPasswordEncoder passwordEncoder;
    private OtpServiceImpl otpService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        otpService = new OtpServiceImpl(otpTokenRepository, userRepository, passwordEncoder);
    }

    @Test
    void issuesSixDigitOtpBoundToUserOrganisationAndLoginPurposeAsHash() {
        User user = User.builder()
                .id(USER_ID)
                .isActive(true)
                .systemRole(User.SystemRole.EMPLOYEE)
                .organisation(Organisation.builder().id(ORGANISATION_ID).isActive(true).build())
                .build();
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(otpTokenRepository.findLatestByUserAndPurposeForUpdate(USER_ID, ORGANISATION_ID, "LOGIN"))
                .thenReturn(List.of());
        when(otpTokenRepository.findUnusedLoginTokensForUpdate(USER_ID, ORGANISATION_ID, "LOGIN"))
                .thenReturn(List.of());
        when(otpTokenRepository.save(any(OtpToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OtpService.LoginOtpIssue issue = otpService.issueLoginOtp(USER_ID, ORGANISATION_ID);

        assertTrue(Pattern.matches("\\d{6}", issue.code()));
        assertTrue(issue.expiresAt().isAfter(LocalDateTime.now()));
        ArgumentCaptor<OtpToken> tokenCaptor = ArgumentCaptor.forClass(OtpToken.class);
        verify(otpTokenRepository).save(tokenCaptor.capture());
        OtpToken token = tokenCaptor.getValue();
        assertEquals(USER_ID, token.getUserId());
        assertEquals(ORGANISATION_ID, token.getOrganisationId());
        assertEquals("LOGIN", token.getPurpose());
        assertEquals(issue.challengeId(), token.getChallengeId());
        assertNotEquals(issue.code(), token.getOtpCode());
        assertTrue(passwordEncoder.matches(issue.code(), token.getOtpCode()));
    }

    @Test
    void verificationConsumesOtpAndRejectsReplay() {
        OtpToken token = loginToken(passwordEncoder.encode("004219"));
        when(otpTokenRepository.findChallengeForUpdate(CHALLENGE_ID, USER_ID, ORGANISATION_ID, "LOGIN"))
                .thenReturn(Optional.of(token));
        when(otpTokenRepository.save(any(OtpToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(OtpService.LoginOtpVerification.VERIFIED,
                otpService.verifyLoginOtp(USER_ID, ORGANISATION_ID, CHALLENGE_ID, "004219"));
        assertTrue(token.getUsed());
        assertEquals(OtpService.LoginOtpVerification.INVALID,
                otpService.verifyLoginOtp(USER_ID, ORGANISATION_ID, CHALLENGE_ID, "004219"));
    }

    @Test
    void locksChallengeAfterFiveInvalidAttempts() {
        OtpToken token = loginToken(passwordEncoder.encode("004219"));
        when(otpTokenRepository.findChallengeForUpdate(CHALLENGE_ID, USER_ID, ORGANISATION_ID, "LOGIN"))
                .thenReturn(Optional.of(token));
        when(otpTokenRepository.save(any(OtpToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        for (int attempt = 1; attempt < 5; attempt++) {
            assertEquals(OtpService.LoginOtpVerification.INVALID,
                    otpService.verifyLoginOtp(USER_ID, ORGANISATION_ID, CHALLENGE_ID, "000000"));
        }
        assertEquals(OtpService.LoginOtpVerification.LOCKED,
                otpService.verifyLoginOtp(USER_ID, ORGANISATION_ID, CHALLENGE_ID, "000000"));
        assertTrue(token.getUsed());
        assertEquals(5, token.getFailedAttempts());
        assertFalse(passwordEncoder.matches("000000", token.getOtpCode()));
    }

    private OtpToken loginToken(String hashedCode) {
        LocalDateTime now = LocalDateTime.now();
        return OtpToken.builder()
                .identifier("LOGIN:" + CHALLENGE_ID)
                .challengeId(CHALLENGE_ID)
                .userId(USER_ID)
                .organisationId(ORGANISATION_ID)
                .purpose("LOGIN")
                .otpCode(hashedCode)
                .createdAt(now)
                .expiresAt(now.plusMinutes(5))
                .challengeExpiresAt(now.plusMinutes(10))
                .failedAttempts(0)
                .used(false)
                .build();
    }
}
