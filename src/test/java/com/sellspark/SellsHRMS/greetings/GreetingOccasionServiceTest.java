package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionUpdateRequest;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;

@ExtendWith(MockitoExtension.class)
class GreetingOccasionServiceTest {

    @Mock
    private GreetingOrganisationContextService contextService;
    @Mock
    private GreetingOccasionCatalogRepository catalogRepository;
    @Mock
    private GreetingOccasionRepository occasionRepository;
    @Mock
    private OrganisationEmailConfigRepository emailConfigRepository;
    @Mock
    private EmployeeGreetingOccasionService employeeGreetingOccasionService;
    @InjectMocks
    private GreetingOccasionService service;

    @Test
    void enablesAndDisablesOnlyAnOccasionOwnedByTheAuthenticatedOrganisation() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(false)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(occasionRepository.save(any(GreetingOccasion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(emailConfigRepository.findByOrgIdAndIsActiveTrue(organisation.getId()))
                .thenReturn(Optional.of(OrgEmailConfig.builder()
                        .orgId(organisation.getId())
                        .isActive(true)
                        .smtpHost("smtp.example.test")
                        .smtpPort(587)
                        .smtpUsername("mailer")
                        .smtpPassword("configured")
                        .fromEmail("greetings@example.test")
                        .build()));

        assertTrue(service.setEnabled(principal, 30L, true).getEnabled());
        assertFalse(service.setEnabled(principal, 30L, false).getEnabled());
        verify(occasionRepository, times(2)).findByIdAndOrganisation_Id(30L, organisation.getId());
    }

    @Test
    void doesNotChangeAnOccasionFromAnotherOrganisation() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.empty());

        assertThrows(GreetingNotFoundException.class, () -> service.setEnabled(principal, 30L, true));
        verify(occasionRepository, never()).save(any(GreetingOccasion.class));
    }

    @Test
    void enablingRequiresAnActiveConfiguredOrganisationSmtp() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(false)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(emailConfigRepository.findByOrgIdAndIsActiveTrue(organisation.getId())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.setEnabled(principal, 30L, true));
        verify(occasionRepository, never()).save(any(GreetingOccasion.class));
    }

    @Test
    void disablingRemainsAvailableWhenSmtpIsUnavailable() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(true)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(occasionRepository.save(any(GreetingOccasion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertFalse(service.setEnabled(principal, 30L, false).getEnabled());
        verify(emailConfigRepository, never()).findByOrgIdAndIsActiveTrue(organisation.getId());
    }

    @Test
    void enabledSmtpAllowsEnabling() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(false)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(emailConfigRepository.findByOrgIdAndIsActiveTrue(organisation.getId()))
                .thenReturn(Optional.of(OrgEmailConfig.builder()
                        .orgId(organisation.getId())
                        .isActive(true)
                        .smtpHost("smtp.example.test")
                        .smtpPort(587)
                        .smtpUsername("mailer")
                        .smtpPassword("configured")
                        .fromEmail("greetings@example.test")
                        .build()));
        when(occasionRepository.save(any(GreetingOccasion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertTrue(service.setEnabled(principal, 30L, true).getEnabled());
    }

    @Test
    void systemOccasionNameAndDescriptionCannotBeChanged() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .systemCatalog(GreetingOccasionCatalog.builder().id(40L).build())
                .occasionName("Diwali")
                .description("Festival of lights")
                .enabled(false)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));

        assertThrows(IllegalArgumentException.class, () -> service.update(principal, occasion.getId(),
                new GreetingOccasionUpdateRequest(
                        "Renamed",
                        "Changed description",
                        GreetingRecurrenceType.VARIABLE_ANNUAL_DATE,
                        null,
                        null,
                        null,
                        "UTC",
                        null)));
        verify(occasionRepository, never()).save(any(GreetingOccasion.class));
    }
}
