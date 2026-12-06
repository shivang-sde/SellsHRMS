package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideRequest;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingAssetRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateAttachmentRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer.RenderedGreeting;

@ExtendWith(MockitoExtension.class)
class GreetingTemplateServiceTest {

    @Mock
    private GreetingOrganisationContextService contextService;
    @Mock
    private GreetingOccasionRepository occasionRepository;
    @Mock
    private GreetingTemplateDefaultRepository defaultRepository;
    @Mock
    private GreetingTemplateOverrideRepository overrideRepository;
    @Mock
    private GreetingTemplateAttachmentRepository attachmentRepository;
    @Mock
    private GreetingAssetRepository assetRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private GreetingTemplateRenderer renderer;
    @InjectMocks
    private GreetingTemplateService service;

    @Test
    void switchingBackToDefaultPreservesPreviouslySavedCustomContent() {
        User user = User.builder().id(10L).build();
        Organisation organisation = Organisation.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("DIWALI")
                .build();
        GreetingTemplateDefault selected = GreetingTemplateDefault.builder()
                .id(40L)
                .occasionKey("DIWALI")
                .version(2)
                .active(true)
                .build();
        GreetingTemplateOverride existing = GreetingTemplateOverride.builder()
                .id(50L)
                .organisation(organisation)
                .occasion(occasion)
                .audience(GreetingTemplateAudience.PERSONAL)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Our custom subject")
                .customHtmlBody("<p>Saved custom content</p>")
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(defaultRepository.findByIdAndOccasionKeyAndActiveTrue(selected.getId(), occasion.getOccasionKey()))
                .thenReturn(Optional.of(selected));
        when(overrideRepository.findByOrganisation_IdAndOccasion_IdAndAudience(
                organisation.getId(), occasion.getId(), GreetingTemplateAudience.PERSONAL))
                .thenReturn(Optional.of(existing));
        when(overrideRepository.save(any(GreetingTemplateOverride.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.saveOverride(principal, occasion.getId(),
                new GreetingTemplateOverrideRequest(GreetingTemplateAudience.PERSONAL,
                        GreetingTemplateMode.DEFAULT, selected.getId(), null, null));

        assertEquals(GreetingTemplateMode.DEFAULT, result.templateMode());
        assertEquals(selected.getId(), result.defaultTemplateId());
        assertEquals("Our custom subject", result.savedCustomSubject());
        assertEquals("<p>Saved custom content</p>", result.savedCustomHtmlBody());
        verify(overrideRepository).save(existing);
    }

    @Test
    void previewRendersTheUnsavedDraftWithoutPersistingIt() {
        Organisation organisation = Organisation.builder()
                .id(20L)
                .name("Northwind")
                .contactEmail("hr@northwind.test")
                .timeZone("UTC")
                .build();
        User user = User.builder().id(10L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("DIWALI")
                .occasionName("Diwali")
                .build();
        GreetingTemplateDefault defaultTemplate = GreetingTemplateDefault.builder()
                .id(40L)
                .occasionKey("DIWALI")
                .version(1)
                .active(true)
                .subject("Default subject")
                .htmlBody("<p>Default content</p>")
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(overrideRepository.findByOrganisation_IdAndOccasion_IdAndAudience(
                organisation.getId(), occasion.getId(), GreetingTemplateAudience.PERSONAL))
                .thenReturn(Optional.empty());
        when(defaultRepository.findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey()))
                .thenReturn(Optional.of(defaultTemplate));
        when(employeeRepository.findFirstByOrganisationIdAndDeletedFalseAndStatusOrderByIdAsc(
                organisation.getId(), Employee.EmployeeStatus.ACTIVE))
                .thenReturn(Optional.of(Employee.builder()
                        .id(21L)
                        .organisation(organisation)
                        .employeeCode("N-21")
                        .firstName("Aarav")
                        .lastName("Mehta")
                        .email("aarav@northwind.test")
                        .status(Employee.EmployeeStatus.ACTIVE)
                        .build()));
        when(renderer.render(eq("Draft for {{employeeName}}"), eq("<p>Draft content</p>"), anyMap()))
                .thenReturn(new RenderedGreeting("Draft for Aarav", "<p>Draft content</p>"));

        RenderedGreeting preview = service.preview(
                principal,
                occasion.getId(),
                "Aarav",
                "Draft for {{employeeName}}",
                "<p>Draft content</p>");

        assertEquals("Draft for Aarav", preview.subject());
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<Map<String, String>> values = org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(renderer).render(eq("Draft for {{employeeName}}"), eq("<p>Draft content</p>"), values.capture());
        assertEquals("Aarav", values.getValue().get("firstName"));
        assertEquals("N-21", values.getValue().get("employeeCode"));
        assertEquals("aarav@northwind.test", values.getValue().get("employeeEmail"));
        assertEquals("hr@northwind.test", values.getValue().get("organisationEmail"));
        verify(overrideRepository, org.mockito.Mockito.never()).save(any(GreetingTemplateOverride.class));
    }

    @Test
    void loadingDefaultDesignReturnsItsHtmlWithoutRunningPreviewValidation() {
        Organisation organisation = Organisation.builder().id(20L).name("Northwind").build();
        User user = User.builder().id(10L).build();
        String html = "<p>Warm wishes from {{organisationName}}</p>";
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("CHRISTMAS")
                .occasionName("Christmas")
                .build();
        GreetingTemplateDefault defaultTemplate = GreetingTemplateDefault.builder()
                .id(40L)
                .occasionKey("CHRISTMAS")
                .version(1)
                .active(true)
                .subject("Warm wishes this Christmas")
                .htmlBody(html)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(overrideRepository.findByOrganisation_IdAndOccasion_IdAndAudience(
                organisation.getId(), occasion.getId(), GreetingTemplateAudience.PERSONAL))
                .thenReturn(Optional.empty());
        when(defaultRepository.findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey()))
                .thenReturn(Optional.of(defaultTemplate));

        GreetingTemplateService.GreetingTemplateView result = service.getSelectionView(principal, occasion.getId());

        assertEquals("DEFAULT", result.mode());
        assertEquals(defaultTemplate.getId(), result.defaultTemplateId());
        assertEquals(html, result.htmlBody());
        verifyNoInteractions(renderer);
    }

    @Test
    void loadingAvailableDefaultDesignsReturnsChristmasTemplate() {
        Organisation organisation = Organisation.builder().id(20L).build();
        User user = User.builder().id(10L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("CHRISTMAS")
                .occasionName("Christmas")
                .build();
        GreetingTemplateDefault christmas = GreetingTemplateDefault.builder()
                .id(40L)
                .occasionKey("CHRISTMAS")
                .version(1)
                .active(true)
                .subject("Warm wishes this Christmas")
                .htmlBody("<p>Wishing you a peaceful Christmas.</p>")
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(defaultRepository.findAllByOccasionKeyAndActiveTrueOrderByVersionDesc("CHRISTMAS"))
                .thenReturn(List.of(christmas));

        List<GreetingTemplateDefault> result = service.getAvailableDefaults(principal, occasion.getId());

        assertEquals(List.of(christmas), result);
        verifyNoInteractions(renderer);
    }

    @Test
    void loadingSavedCustomDesignReturnsItsHtmlWithoutRunningPreviewValidation() {
        Organisation organisation = Organisation.builder().id(20L).name("Northwind").build();
        User user = User.builder().id(10L).build();
        String html = "<p>Warm wishes from {{organisationName}}</p>";
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("CHRISTMAS")
                .occasionName("Christmas")
                .build();
        GreetingTemplateOverride custom = GreetingTemplateOverride.builder()
                .id(50L)
                .organisation(organisation)
                .occasion(occasion)
                .audience(GreetingTemplateAudience.PERSONAL)
                .templateMode(GreetingTemplateMode.CUSTOM)
                .customSubject("Our Christmas greeting")
                .customHtmlBody(html)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(overrideRepository.findByOrganisation_IdAndOccasion_IdAndAudience(
                organisation.getId(), occasion.getId(), GreetingTemplateAudience.PERSONAL))
                .thenReturn(Optional.of(custom));

        GreetingTemplateService.GreetingTemplateView result = service.getSelectionView(principal, occasion.getId());

        assertEquals("CUSTOM", result.mode());
        assertEquals(custom.getCustomSubject(), result.subject());
        assertEquals(html, result.htmlBody());
        verifyNoInteractions(renderer);
    }

    @Test
    void organisationOccasionWithoutDefaultCanStillBeCustomized() {
        Organisation organisation = Organisation.builder().id(20L).build();
        User user = User.builder().id(10L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .occasionKey("FOUNDERS_DAY")
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(overrideRepository.findByOrganisation_IdAndOccasion_IdAndAudience(
                organisation.getId(), occasion.getId(), GreetingTemplateAudience.PERSONAL))
                .thenReturn(Optional.empty());
        when(defaultRepository.findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey()))
                .thenReturn(Optional.empty());

        GreetingTemplateService.GreetingTemplateView selection = service.getSelectionView(principal, occasion.getId());

        assertEquals("NOT_SET", selection.mode());
        assertTrue(selection.subject().isEmpty());
        assertTrue(selection.htmlBody().isEmpty());
    }

}
