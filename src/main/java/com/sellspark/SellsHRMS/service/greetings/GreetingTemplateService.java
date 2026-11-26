package com.sellspark.SellsHRMS.service.greetings;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingTemplateService {

    private static final int MAX_SUBJECT_LENGTH = 500;
    private static final int MAX_HTML_LENGTH = 1_000_000;

    private final GreetingOrganisationContextService contextService;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingTemplateDefaultRepository defaultRepository;
    private final GreetingTemplateOverrideRepository overrideRepository;
    private final GreetingTemplateRenderer renderer;
    private final EmployeeRepository employeeRepository;

    @Transactional(readOnly = true)
    public List<GreetingTemplateDefault> getAvailableDefaults(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        return defaultRepository.findAllByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey());
    }

    @Transactional(readOnly = true)
    public GreetingTemplateOverride getSelection(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        return overrideRepository.findByOrganisation_IdAndOccasion_Id(context.organisation().getId(), occasionId)
                .orElseThrow(() -> new IllegalArgumentException("No organisation template selection exists"));
    }

    @Transactional
    public GreetingTemplateOverride selectDefault(UserPrincipal principal, Long occasionId, Long defaultTemplateId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        GreetingTemplateDefault selected = defaultRepository
                .findByIdAndOccasionKeyAndActiveTrue(defaultTemplateId, occasion.getOccasionKey())
                .orElseThrow(() -> new IllegalArgumentException("Active default template not found for this occasion"));

        GreetingTemplateOverride override = findOrCreate(context, occasion);
        override.setTemplateMode(GreetingTemplateMode.DEFAULT);
        override.setDefaultTemplate(selected);
        override.setUpdatedBy(context.user());
        return overrideRepository.save(override);
    }

    @Transactional
    public GreetingTemplateOverride saveCustom(UserPrincipal principal, Long occasionId, String subject,
            String htmlBody) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        validateCustomTemplate(subject, htmlBody);

        String normalizedSubject = subject.trim();
        renderer.validateSubject(normalizedSubject);
        String sanitizedHtml = renderer.sanitizeAndValidate(htmlBody);
        GreetingTemplateOverride override = findOrCreate(context, occasion);
        override.setTemplateMode(GreetingTemplateMode.CUSTOM);
        override.setCustomSubject(normalizedSubject);
        override.setCustomHtmlBody(sanitizedHtml);
        override.setUpdatedBy(context.user());
        return overrideRepository.save(override);
    }

    @Transactional(readOnly = true)
    public GreetingTemplateView getSelectionView(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        return resolveSelectionView(context.organisation().getId(), occasion);
    }

    @Transactional(readOnly = true)
    public GreetingTemplateView getSelectionView(Long organisationId, Long occasionId) {
        GreetingOccasion occasion = occasionRepository.findByIdAndOrganisation_Id(occasionId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
        return resolveSelectionView(organisationId, occasion);
    }

    private GreetingTemplateView resolveSelectionView(Long organisationId, GreetingOccasion occasion) {
        Long occasionId = occasion.getId();
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_Id(organisationId, occasionId)
                .orElse(null);

        String mode = override != null && override.getTemplateMode() == GreetingTemplateMode.CUSTOM
                ? "CUSTOM"
                : "DEFAULT";
        String subject;
        String htmlBody;
        Long selectedDefaultId = null;
        Integer selectedVersion = null;

        if ("CUSTOM".equals(mode)) {
            subject = override.getCustomSubject();
            htmlBody = override.getCustomHtmlBody();
        } else {
            Optional<GreetingTemplateDefault> selectedDefault = override != null && override.getDefaultTemplate() != null
                    ? defaultRepository.findByIdAndOccasionKey(
                            override.getDefaultTemplate().getId(), occasion.getOccasionKey())
                            .or(() -> defaultRepository
                                    .findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey()))
                    : defaultRepository.findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey());
            if (selectedDefault.isEmpty()) {
                return new GreetingTemplateView("NOT_SET", null, null, "", "",
                        override == null ? null : override.getCustomSubject(),
                        override == null ? null : override.getCustomHtmlBody());
            }
            GreetingTemplateDefault selected = selectedDefault.get();
            subject = selected.getSubject();
            htmlBody = selected.getHtmlBody();
            selectedDefaultId = selected.getId();
            selectedVersion = selected.getVersion();
        }

        return new GreetingTemplateView(mode, selectedDefaultId, selectedVersion, subject, htmlBody,
                override == null ? null : override.getCustomSubject(),
                override == null ? null : override.getCustomHtmlBody());
    }

    @Transactional(readOnly = true)
    public GreetingTemplateRenderer.RenderedGreeting preview(UserPrincipal principal, Long occasionId,
            String sampleEmployeeName, String draftSubject, String draftHtmlBody) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        GreetingTemplateView selection = getSelectionView(principal, occasionId);
        if ((draftSubject == null) != (draftHtmlBody == null)) {
            throw new IllegalArgumentException("Both draft subject and HTML body are required for preview");
        }
        Employee sampleEmployee = employeeRepository
                .findFirstByOrganisationIdAndDeletedFalseAndStatusOrderByIdAsc(
                        context.organisation().getId(), Employee.EmployeeStatus.ACTIVE)
                .orElse(null);
        String fallbackEmployeeName = sampleEmployee == null
                ? (sampleEmployeeName == null || sampleEmployeeName.isBlank() ? "Aarav Mehta" : sampleEmployeeName.trim())
                : null;
        Map<String, String> values = GreetingTemplateContext.forEmployee(
                sampleEmployee,
                context.organisation().getId(),
                context.organisation().getName(),
                context.organisation().getContactEmail(),
                context.organisation().getTimeZone(),
                occasion.getOccasionName(),
                fallbackEmployeeName);
        return renderer.render(
                draftSubject == null ? selection.subject() : draftSubject,
                draftHtmlBody == null ? selection.htmlBody() : draftHtmlBody,
                values);
    }

    private GreetingTemplateOverride findOrCreate(GreetingAdministratorContext context, GreetingOccasion occasion) {
        return overrideRepository
                .findByOrganisation_IdAndOccasion_Id(context.organisation().getId(), occasion.getId())
                .orElseGet(() -> GreetingTemplateOverride.builder()
                        .organisation(context.organisation())
                        .occasion(occasion)
                        .createdBy(context.user())
                        .build());
    }

    private GreetingOccasion getOccasion(GreetingAdministratorContext context, Long occasionId) {
        return occasionRepository.findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
    }

    @Transactional(readOnly = true)
    public String getSelectionMode(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        return overrideRepository.findByOrganisation_IdAndOccasion_Id(context.organisation().getId(), occasionId)
                .map(override -> override.getTemplateMode().name())
                .orElseGet(() -> defaultRepository
                        .findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey())
                        .isPresent() ? "DEFAULT" : "NOT_SET");
    }

    private static void validateCustomTemplate(String subject, String htmlBody) {
        if (subject == null || subject.isBlank() || subject.length() > MAX_SUBJECT_LENGTH) {
            throw new IllegalArgumentException("Custom subject must contain 1-500 characters");
        }
        if (htmlBody == null || htmlBody.isBlank() || htmlBody.length() > MAX_HTML_LENGTH) {
            throw new IllegalArgumentException("Custom HTML body must contain 1-1000000 characters");
        }
        if (subject.contains("[[") || subject.contains("]]") || subject.contains("${")) {
            throw new IllegalArgumentException("Template expressions are not supported");
        }
    }

    public record GreetingTemplateView(
            String mode,
            Long defaultTemplateId,
            Integer defaultTemplateVersion,
            String subject,
            String htmlBody,
            String savedCustomSubject,
            String savedCustomHtmlBody) {
    }
}
