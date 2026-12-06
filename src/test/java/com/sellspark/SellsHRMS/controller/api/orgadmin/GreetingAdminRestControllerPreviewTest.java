package com.sellspark.SellsHRMS.controller.api.orgadmin;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingAssetRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateAttachmentRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccurrenceService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;

@ExtendWith(MockitoExtension.class)
class GreetingAdminRestControllerPreviewTest {

    @Mock
    private GreetingOccasionService occasionService;
    @Mock
    private GreetingOccurrenceService occurrenceService;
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
    private GreetingDeliveryService deliveryService;
    @Mock
    private GreetingDeliveryRepository deliveryRepository;
    @Mock
    private EmployeeRepository employeeRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Organisation organisation = Organisation.builder()
                .id(10L)
                .name("Sellspark")
                .contactEmail("hr@sellspark.test")
                .timeZone("UTC")
                .build();
        User user = User.builder().id(7L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(2L)
                .organisation(organisation)
                .occasionKey("CHRISTMAS")
                .occasionName("Christmas")
                .build();
        GreetingTemplateDefault defaultTemplate = GreetingTemplateDefault.builder()
                .id(3L)
                .occasionKey("CHRISTMAS")
                .version(1)
                .active(true)
                .subject("Default subject")
                .htmlBody("<p>Default greeting</p>")
                .build();
        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .organisationId(organisation.getId())
                .systemRole("ORG_ADMIN")
                .active(true)
                .build();

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(2L, 10L)).thenReturn(Optional.of(occasion));
        when(defaultRepository.findTopByOccasionKeyAndActiveTrueOrderByVersionDesc("CHRISTMAS"))
                .thenReturn(Optional.of(defaultTemplate));
        when(employeeRepository.findFirstByOrganisationIdAndDeletedFalseAndStatusOrderByIdAsc(
                10L, Employee.EmployeeStatus.ACTIVE))
                .thenReturn(Optional.of(Employee.builder()
                        .id(15L)
                        .organisation(organisation)
                        .employeeCode("E-15")
                        .firstName("Aarav")
                        .lastName("Mehta")
                        .email("aarav@sellspark.test")
                        .status(Employee.EmployeeStatus.ACTIVE)
                        .build()));

        GreetingTemplateService templateService = new GreetingTemplateService(
                contextService,
                occasionRepository,
                defaultRepository,
                overrideRepository,
                attachmentRepository,
                assetRepository,
                new GreetingTemplateRenderer(),
                employeeRepository);
        GreetingAdminRestController controller = new GreetingAdminRestController(
                occasionService, templateService, occurrenceService, deliveryService,
                contextService, deliveryRepository, null, null, null, null);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, List.of(new SimpleGrantedAuthority("ORG_ADMIN"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void exactPreviewRequestReturnsRenderedOrganisationPlaceholder() throws Exception {
        String request = """
                {
                  "employeeName": "Aarav Mehta",
                  "subject": "Warm wishes for {{firstName}} this Christmas.",
                  "htmlBody": "<p>Dear {{employeeName}} ({{employeeCode}}), {{employeeEmail}}. Regards, {{organisationEmail}} at {{organisationName}}.</p>"
                }
                """;

        mockMvc.perform(post("/api/org-admin/greetings/occasions/2/templates/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.subject").value("Warm wishes for Aarav this Christmas."))
                .andExpect(jsonPath("$.data.htmlBody").value(
                        org.hamcrest.Matchers.containsString("Aarav Mehta (E-15), aarav@sellspark.test")))
                .andExpect(jsonPath("$.data.htmlBody").value(
                        org.hamcrest.Matchers.containsString("hr@sellspark.test at Sellspark")))
                .andExpect(jsonPath("$.data.htmlBody").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("{{organisationName}}"))));
    }
}
