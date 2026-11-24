package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationPolicyDTO;
import com.sellspark.SellsHRMS.service.OrganisationAdminService;
import com.sellspark.SellsHRMS.service.OrganisationPolicyService;
import com.sellspark.SellsHRMS.service.OrganisationService;

class OrganisationPolicyMethodSecurityTest {

    private AnnotationConfigApplicationContext context;
    private OrganisationRestController controller;
    private OrganisationPolicyService policyService;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(MethodSecurityTestConfiguration.class);
        controller = context.getBean(OrganisationRestController.class);
        policyService = context.getBean(OrganisationPolicyService.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void unauthenticatedAndEmployeeCannotCallOtpPolicyEndpoints() {
        UserPrincipal employee = principal("EMPLOYEE", 1L);
        OrganisationPolicyDTO request = new OrganisationPolicyDTO();
        request.setOtpLoginEnabled(true);

        assertThrows(AccessDeniedException.class,
                () -> controller.getOtpLoginPolicy(null));

        authenticate(employee, "EMPLOYEE");
        assertThrows(AccessDeniedException.class,
                () -> controller.updateOtpLoginPolicy(employee, request));
    }

    @Test
    void organisationAdminCanUpdateOwnPolicyButCannotTargetAnotherOrganisation() {
        UserPrincipal admin = principal("ORG_ADMIN", 1L);
        OrganisationPolicyDTO request = new OrganisationPolicyDTO();
        request.setOrganisationId(2L);
        request.setOtpLoginEnabled(true);
        OrganisationPolicyDTO saved = new OrganisationPolicyDTO();
        saved.setOrganisationId(1L);
        saved.setOtpLoginEnabled(true);
        when(policyService.updateOtpLoginEnabled(admin, true)).thenReturn(saved);

        authenticate(admin, "ORG_ADMIN");
        OrganisationPolicyDTO response = controller.updateOtpLoginPolicy(admin, request).getBody();

        assertEquals(1L, response.getOrganisationId());
        verify(policyService).updateOtpLoginEnabled(admin, true);
        assertThrows(AccessDeniedException.class,
                () -> controller.updateOrganisationPolicy(2L, 20L, request, admin));
    }

    @Test
    void genericPolicyEndpointValidatesSmtpBeforeEnablingOtp() {
        UserPrincipal admin = principal("ORG_ADMIN", 1L);
        OrganisationPolicyDTO request = new OrganisationPolicyDTO();
        request.setOtpLoginEnabled(true);
        when(policyService.getPolicyForOrg(1L)).thenReturn(Optional.empty());

        authenticate(admin, "ORG_ADMIN");
        controller.createOrganisationPolicy(1L, request, admin);

        verify(policyService).validateOtpLoginSmtpConfiguration(admin);
        verify(policyService).createOrUpdatePolicy(1L, request);
    }

    @Test
    void superadminUsesExplicitOrganisationRouteAndCannotUsePrincipalOnlyOtpRoute() {
        UserPrincipal superadmin = principal("SUPER_ADMIN", 1L);
        when(policyService.getOrganisationPolicyByOrgId(2L)).thenReturn(new OrganisationPolicyDTO());

        authenticate(superadmin, "SUPER_ADMIN");
        controller.getOrganisationPolicy(2L, superadmin);
        verify(policyService).getOrganisationPolicyByOrgId(2L);

        assertThrows(AccessDeniedException.class,
                () -> controller.getOtpLoginPolicy(superadmin));
    }

    private void authenticate(UserPrincipal principal, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority(authority))));
    }

    private UserPrincipal principal(String role, Long organisationId) {
        return UserPrincipal.builder()
                .id(10L)
                .systemRole(role)
                .organisationId(organisationId)
                .build();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityTestConfiguration {

        @Bean
        OrganisationService organisationService() {
            return mock(OrganisationService.class);
        }

        @Bean
        OrganisationPolicyService organisationPolicyService() {
            return mock(OrganisationPolicyService.class);
        }

        @Bean
        OrganisationAdminService organisationAdminService() {
            return mock(OrganisationAdminService.class);
        }

        @Bean
        OrganisationRestController organisationRestController(
                OrganisationService organisationService,
                OrganisationPolicyService organisationPolicyService,
                OrganisationAdminService organisationAdminService) {
            return new OrganisationRestController(
                    organisationService, organisationPolicyService, organisationAdminService);
        }
    }
}
