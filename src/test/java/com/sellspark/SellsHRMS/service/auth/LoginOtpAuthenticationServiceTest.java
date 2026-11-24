package com.sellspark.SellsHRMS.service.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.AuthService;

@ExtendWith(MockitoExtension.class)
class LoginOtpAuthenticationServiceTest {

    private static final Long USER_ID = 17L;
    private static final Long ORGANISATION_ID = 29L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private OrganisationPolicyRepository organisationPolicyRepository;
    @Mock
    private OrganisationEmailConfigRepository organisationEmailConfigRepository;
    @Mock
    private OtpService otpService;
    @Mock
    private MailSenderFactory mailSenderFactory;
    @Mock
    private AuthService authService;

    private LoginOtpAuthenticationService loginOtpAuthenticationService;
    private OtpService.LoginOtpIssue issue;

    @BeforeEach
    void setUp() {
        loginOtpAuthenticationService = new LoginOtpAuthenticationService(
                userRepository, organisationPolicyRepository, organisationEmailConfigRepository,
                otpService, mailSenderFactory, authService);
        issue = new OtpService.LoginOtpIssue(
                "challenge-id", "004219", LocalDateTime.now().plusMinutes(5),
                LocalDateTime.now().plusMinutes(10), LocalDateTime.now().plusSeconds(60));

        User user = User.builder()
                .id(USER_ID)
                .email("person@example.test")
                .isActive(true)
                .systemRole(User.SystemRole.EMPLOYEE)
                .organisation(Organisation.builder().id(ORGANISATION_ID).isActive(true).build())
                .build();
        when(userRepository.findByIdWithDetails(USER_ID)).thenReturn(Optional.of(user));
        when(organisationPolicyRepository.findByOrganisationId(ORGANISATION_ID))
                .thenReturn(Optional.of(OrganisationPolicy.builder()
                        .otpLoginEnabled(true)
                        .build()));
        when(otpService.issueLoginOtp(USER_ID, ORGANISATION_ID)).thenReturn(issue);
    }

    @Test
    void incompleteTenantSmtpUsesPlatformSender() {
        OrgEmailConfig incompleteConfig = OrgEmailConfig.builder()
                .orgId(ORGANISATION_ID)
                .isActive(true)
                .smtpHost(" ")
                .smtpPort(587)
                .smtpUsername("tenant-user")
                .smtpPassword("tenant-password")
                .fromEmail("noreply@example.test")
                .build();
        when(organisationEmailConfigRepository.findByOrgIdAndIsActiveTrue(ORGANISATION_ID))
                .thenReturn(Optional.of(incompleteConfig));
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.SENT);

        loginOtpAuthenticationService.initiate(principal());

        ArgumentCaptor<EmailRequestDTO> requestCaptor = ArgumentCaptor.forClass(EmailRequestDTO.class);
        verify(mailSenderFactory).sendEmail(requestCaptor.capture());
        assertEquals(EmailType.SYSTEM, requestCaptor.getValue().getEmailType());
        assertEquals("person@example.test", requestCaptor.getValue().getToEmail());
    }

    @Test
    void activeTenantSmtpFailureDoesNotFallBackToPlatform() {
        OrgEmailConfig tenantConfig = OrgEmailConfig.builder()
                .orgId(ORGANISATION_ID)
                .isActive(true)
                .smtpHost("smtp.example.test")
                .smtpPort(587)
                .smtpUsername("tenant-user")
                .smtpPassword("tenant-password")
                .fromEmail("noreply@example.test")
                .build();
        when(organisationEmailConfigRepository.findByOrgIdAndIsActiveTrue(ORGANISATION_ID))
                .thenReturn(Optional.of(tenantConfig));
        when(mailSenderFactory.sendEmail(any(EmailRequestDTO.class))).thenReturn(DeliveryStatus.FAILED);

        assertThrows(HRMSException.class,
                () -> loginOtpAuthenticationService.initiate(principal()));

        ArgumentCaptor<EmailRequestDTO> requestCaptor = ArgumentCaptor.forClass(EmailRequestDTO.class);
        verify(mailSenderFactory, times(1)).sendEmail(requestCaptor.capture());
        assertEquals(EmailType.TENANT, requestCaptor.getValue().getEmailType());
        verify(mailSenderFactory, never()).sendEmail(
                org.mockito.ArgumentMatchers.argThat(request -> request.getEmailType() == EmailType.SYSTEM));
        verify(otpService).cancelLoginOtp(USER_ID, ORGANISATION_ID, "challenge-id");
    }

    private UserPrincipal principal() {
        return UserPrincipal.builder()
                .id(USER_ID)
                .email("person@example.test")
                .systemRole("EMPLOYEE")
                .organisationId(ORGANISATION_ID)
                .active(true)
                .build();
    }
}
