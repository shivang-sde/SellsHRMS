package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationPolicyDTO;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.validator.OrganisationPolicyValidator;

@ExtendWith(MockitoExtension.class)
class OrganisationPolicyOtpLoginServiceTest {

    @Mock
    private OrganisationPolicyValidator validator;
    @Mock
    private OrganisationPolicyRepository policyRepository;
    @Mock
    private OrganisationRepository organisationRepository;
    @Mock
    private OrganisationEmailConfigRepository emailConfigRepository;

    private OrganisationPolicyServiceImpl service;
    private Organisation organisation;
    private OrganisationPolicy policy;

    @BeforeEach
    void setUp() {
        service = new OrganisationPolicyServiceImpl(
                validator, policyRepository, organisationRepository, emailConfigRepository);
        organisation = Organisation.builder().id(1L).name("Organisation A").build();
        policy = OrganisationPolicy.builder()
                .id(10L)
                .organisation(organisation)
                .carryForwardEnabled(true)
                .encashmentEnabled(false)
                .otpLoginEnabled(false)
                .build();
    }

    @Test
    void newPolicyDefaultsOtpLoginToFalse() {
        when(organisationRepository.findById(1L)).thenReturn(Optional.of(organisation));
        when(policyRepository.findByOrganisationId(1L)).thenReturn(Optional.empty());
        when(policyRepository.save(any(OrganisationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrganisationPolicyDTO result = service.getOtpLoginPolicy(adminPrincipal(1L));

        assertFalse(result.getOtpLoginEnabled());
    }

    @Test
    void organisationAdminCanEnableAndDisableOtpLogin() {
        when(emailConfigRepository.findById(1L))
                .thenReturn(Optional.of(OrgEmailConfig.builder().orgId(1L).isActive(true).build()));
        when(policyRepository.findByOrganisationId(1L)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(OrganisationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrganisationPolicyDTO enabled = service.updateOtpLoginEnabled(adminPrincipal(1L), true);
        assertTrue(enabled.getOtpLoginEnabled());
        assertTrue(policy.getCarryForwardEnabled());

        OrganisationPolicyDTO disabled = service.updateOtpLoginEnabled(adminPrincipal(1L), false);
        assertFalse(disabled.getOtpLoginEnabled());
        assertTrue(policy.getCarryForwardEnabled());
    }

    @Test
    void cannotEnableOtpLoginWithoutSmtpConfiguration() {
        when(emailConfigRepository.findById(1L)).thenReturn(Optional.empty());

        HRMSException exception = assertThrows(HRMSException.class,
                () -> service.updateOtpLoginEnabled(adminPrincipal(1L), true));

        assertEquals("OTP_LOGIN_SMTP_REQUIRED", exception.getErrorCode());
        verify(policyRepository, never()).save(any(OrganisationPolicy.class));
    }

    @Test
    void cannotEnableOtpLoginWithInactiveSmtpConfiguration() {
        when(emailConfigRepository.findById(1L))
                .thenReturn(Optional.of(OrgEmailConfig.builder().orgId(1L).isActive(false).build()));

        HRMSException exception = assertThrows(HRMSException.class,
                () -> service.updateOtpLoginEnabled(adminPrincipal(1L), true));

        assertEquals("OTP_LOGIN_SMTP_REQUIRED", exception.getErrorCode());
        verify(policyRepository, never()).save(any(OrganisationPolicy.class));
    }

    @Test
    void canDisableOtpLoginWithoutSmtpConfiguration() {
        when(emailConfigRepository.findById(1L)).thenReturn(Optional.empty());
        when(policyRepository.findByOrganisationId(1L)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(OrganisationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        policy.setOtpLoginEnabled(true);

        OrganisationPolicyDTO result = service.updateOtpLoginEnabled(adminPrincipal(1L), false);

        assertFalse(result.getOtpLoginEnabled());
        verify(emailConfigRepository, never()).findById(1L);
    }

    @Test
    void employeeCannotModifyOtpLogin() {
        UserPrincipal employee = UserPrincipal.builder()
                .id(3L)
                .systemRole("EMPLOYEE")
                .organisationId(1L)
                .build();

        assertThrows(AccessDeniedException.class,
                () -> service.updateOtpLoginEnabled(employee, true));
    }

    @Test
    void browserSuppliedOrganisationIdCannotOverrideAuthenticatedOrganisation() {
        when(emailConfigRepository.findById(1L))
                .thenReturn(Optional.of(OrgEmailConfig.builder().orgId(1L).isActive(true).build()));
        when(policyRepository.findByOrganisationId(1L)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(OrganisationPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrganisationPolicyDTO dto = new OrganisationPolicyDTO();
        dto.setOrganisationId(2L);
        dto.setOtpLoginEnabled(true);

        OrganisationPolicyDTO result = service.updateOtpLoginEnabled(adminPrincipal(1L),
                dto.getOtpLoginEnabled());

        assertEquals(1L, policy.getOrganisation().getId());
        assertTrue(result.getOtpLoginEnabled());
    }

    @Test
    void superadminMustUseExplicitOrganisationPolicyOperation() {
        assertThrows(AccessDeniedException.class,
                () -> service.updateOtpLoginEnabled(
                        UserPrincipal.builder().id(99L).systemRole("SUPER_ADMIN").organisationId(1L).build(),
                        true));
    }

    private UserPrincipal adminPrincipal(Long organisationId) {
        return UserPrincipal.builder()
                .id(2L)
                .systemRole("ORG_ADMIN")
                .organisationId(organisationId)
                .build();
    }
}
