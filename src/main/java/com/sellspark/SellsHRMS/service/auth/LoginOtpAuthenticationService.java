package com.sellspark.SellsHRMS.service.auth;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.AuthService;
import com.sellspark.SellsHRMS.service.auth.OtpService.LoginOtpIssue;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LoginOtpAuthenticationService {

    private final UserRepository userRepository;
    private final OrganisationPolicyRepository organisationPolicyRepository;
    private final OrganisationEmailConfigRepository organisationEmailConfigRepository;
    private final OtpService otpService;
    private final MailSenderFactory mailSenderFactory;
    private final AuthService authService;

    public boolean isOtpRequired(UserPrincipal principal) {
        if (principal == null || principal.getOrganisationId() == null
                || "SUPER_ADMIN".equals(principal.getSystemRole())) {
            return false;
        }
        return organisationPolicyRepository.findByOrganisationId(principal.getOrganisationId())
                .map(OrganisationPolicy::getOtpLoginEnabled)
                .map(Boolean.TRUE::equals)
                .orElse(false);
    }

    public LoginOtpIssue initiate(UserPrincipal verifiedPrincipal) {
        User user = userRepository.findByIdWithDetails(verifiedPrincipal.getId()).orElse(null);
        if (!isActiveOrganisationUser(user, verifiedPrincipal.getOrganisationId())) {
            throw authenticationRestartRequired();
        }

        Long organisationId = user.getOrganisation().getId();
        if (!isPolicyEnabled(organisationId)) {
            return null;
        }

        LoginOtpIssue issue = otpService.issueLoginOtp(user.getId(), organisationId);
        try {
            DeliveryStatus deliveryStatus = mailSenderFactory.sendEmail(
                    createLoginOtpEmail(user, issue.code(), selectEmailType(organisationId)));
            if (deliveryStatus == DeliveryStatus.SENT) {
                return issue;
            }
        } catch (InvalidSMTPConfigException ex) {
            otpService.cancelLoginOtp(user.getId(), organisationId, issue.challengeId());
            throw deliveryFailed();
        }

        otpService.cancelLoginOtp(user.getId(), organisationId, issue.challengeId());
        throw deliveryFailed();
    }

    public boolean isPendingChallengeValid(PendingLoginChallenge challenge) {
        if (challenge == null || challenge.expiresAt() == null
                || !challenge.expiresAt().isAfter(LocalDateTime.now())) {
            return false;
        }
        User user = userRepository.findByIdWithDetails(challenge.userId()).orElse(null);
        return isActiveOrganisationUser(user, challenge.organisationId())
                && isPolicyEnabled(challenge.organisationId());
    }

    public OtpService.LoginOtpResend resend(PendingLoginChallenge challenge) {
        OtpService.LoginOtpResend resend = otpService.resendLoginOtp(
                challenge.userId(), challenge.organisationId(), challenge.challengeId());
        if (resend.status() != OtpService.LoginOtpResendStatus.SENT) {
            return resend;
        }

        User user = userRepository.findByIdWithDetails(challenge.userId()).orElse(null);
        if (!isActiveOrganisationUser(user, challenge.organisationId())
                || !isPolicyEnabled(challenge.organisationId())) {
            otpService.cancelLoginOtp(
                    challenge.userId(), challenge.organisationId(), challenge.challengeId());
            return new OtpService.LoginOtpResend(OtpService.LoginOtpResendStatus.EXPIRED, null, 0);
        }

        try {
            DeliveryStatus deliveryStatus = mailSenderFactory.sendEmail(
                    createLoginOtpEmail(user, resend.issue().code(),
                            selectEmailType(challenge.organisationId())));
            if (deliveryStatus == DeliveryStatus.SENT) {
                return resend;
            }
        } catch (InvalidSMTPConfigException ex) {
            otpService.cancelLoginOtp(
                    challenge.userId(), challenge.organisationId(), challenge.challengeId());
            throw deliveryFailed();
        }

        otpService.cancelLoginOtp(
                challenge.userId(), challenge.organisationId(), challenge.challengeId());
        throw deliveryFailed();
    }

    @Transactional
    public UserPrincipal completeAfterOtp(PendingLoginChallenge challenge, HttpServletRequest request) {
        User user = userRepository.findByIdForUpdate(challenge.userId()).orElse(null);
        if (!isActiveOrganisationUser(user, challenge.organisationId())) {
            return null;
        }

        OrganisationPolicy policy = organisationPolicyRepository
                .findByOrganisationIdForShare(challenge.organisationId())
                .orElse(null);
        if (policy == null || !Boolean.TRUE.equals(policy.getOtpLoginEnabled())) {
            return null;
        }
        return authService.authenticateVerifiedUser(user.getId(), request);
    }

    private EmailType selectEmailType(Long organisationId) {
        OrgEmailConfig activeConfig = organisationEmailConfigRepository
                .findByOrgIdAndIsActiveTrue(organisationId)
                .orElse(null);
        return hasUsableSmtpConfiguration(activeConfig)
                ? EmailType.TENANT
                : EmailType.SYSTEM;
    }

    private boolean hasUsableSmtpConfiguration(OrgEmailConfig config) {
        return config != null
                && Boolean.TRUE.equals(config.getIsActive())
                && StringUtils.hasText(config.getSmtpHost())
                && config.getSmtpPort() != null
                && config.getSmtpPort() > 0
                && StringUtils.hasText(config.getSmtpUsername())
                && StringUtils.hasText(config.getSmtpPassword())
                && StringUtils.hasText(config.getFromEmail());
    }

    private EmailRequestDTO createLoginOtpEmail(User user, String code, EmailType emailType) {
        String subject = "Your SellsHRMS login verification code";
        String body = "<html><body>"
                + "<p>Your login verification code is <strong>" + code + "</strong>.</p>"
                + "<p>This code expires in five minutes. Do not share it with anyone.</p>"
                + "<p>If you did not attempt to sign in, you can ignore this message.</p>"
                + "</body></html>";
        return EmailRequestDTO.builder()
                .orgId(user.getOrganisation().getId())
                .eventCode("LOGIN_OTP")
                .toEmail(user.getEmail())
                .subject(subject)
                .body(body)
                .emailType(emailType)
                .templateVariables(Map.of())
                .build();
    }

    private boolean isActiveOrganisationUser(User user, Long organisationId) {
        if (user == null || organisationId == null || !Boolean.TRUE.equals(user.getIsActive())
                || user.getOrganisation() == null
                || !organisationId.equals(user.getOrganisation().getId())
                || user.getSystemRole() == User.SystemRole.SUPER_ADMIN) {
            return false;
        }
        Organisation organisation = user.getOrganisation();
        return Boolean.TRUE.equals(organisation.getIsActive());
    }

    private boolean isPolicyEnabled(Long organisationId) {
        return organisationPolicyRepository.findByOrganisationId(organisationId)
                .map(OrganisationPolicy::getOtpLoginEnabled)
                .map(Boolean.TRUE::equals)
                .orElse(false);
    }

    private HRMSException authenticationRestartRequired() {
        return new HRMSException("Unable to complete login. Please start again.",
                "LOGIN_RESTART_REQUIRED", HttpStatus.UNAUTHORIZED);
    }

    private HRMSException deliveryFailed() {
        return new HRMSException("Unable to deliver the verification code. Please start login again.",
                "OTP_DELIVERY_FAILED", HttpStatus.SERVICE_UNAVAILABLE);
    }
}
