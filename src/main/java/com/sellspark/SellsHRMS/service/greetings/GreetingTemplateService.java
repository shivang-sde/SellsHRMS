package com.sellspark.SellsHRMS.service.greetings;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideResponse;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAttachment;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingAssetRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateAttachmentRepository;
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
    private final GreetingTemplateAttachmentRepository attachmentRepository;
    private final GreetingAssetRepository assetRepository;
    private final GreetingTemplateRenderer renderer;
    private final EmployeeRepository employeeRepository;

    @Transactional(readOnly = true)
    public List<GreetingTemplateDefault> getAvailableDefaults(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        return defaultRepository.findAllByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey());
    }

    @Transactional(readOnly = true)
    public List<GreetingTemplateOverrideResponse> getAllOverrides(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        return overrideRepository.findByOrganisation_IdAndOccasion_Id(context.organisation().getId(), occasionId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public GreetingTemplateOverrideResponse getOverride(UserPrincipal principal, Long occasionId,
            GreetingTemplateAudience audience) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasionId, audience)
                .orElseThrow(() -> new GreetingNotFoundException(
                        "No template override found for audience: " + audience));
        return toResponse(override);
    }

    @Transactional
    public GreetingTemplateOverrideResponse saveOverride(UserPrincipal principal, Long occasionId,
            GreetingTemplateOverrideRequest request) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);

        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasionId, request.audience())
                .orElseGet(() -> GreetingTemplateOverride.builder()
                        .organisation(context.organisation())
                        .occasion(occasion)
                        .audience(request.audience())
                        .createdBy(context.user())
                        .build());

        override.setTemplateMode(request.templateMode());
        override.setAudience(request.audience());
        override.setUpdatedBy(context.user());

        if (GreetingTemplateMode.DEFAULT.equals(request.templateMode())) {
            override.setDefaultTemplate(null);
            if (request.defaultTemplateId() != null) {
                GreetingTemplateDefault selected = defaultRepository
                        .findByIdAndOccasionKeyAndActiveTrue(request.defaultTemplateId(), occasion.getOccasionKey())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Active default template not found for this occasion"));
                override.setDefaultTemplate(selected);
            }
        } else {
            validateCustomTemplate(request.customSubject(), request.customHtmlBody());
            String normalizedSubject = request.customSubject().trim();
            renderer.validateSubject(normalizedSubject);
            String sanitizedHtml = renderer.sanitizeAndValidate(request.customHtmlBody());
            override.setDefaultTemplate(null);
            override.setCustomSubject(normalizedSubject);
            override.setCustomHtmlBody(sanitizedHtml);
        }

        return toResponse(overrideRepository.save(override));
    }

    @Transactional
    public void deleteOverride(UserPrincipal principal, Long occasionId, GreetingTemplateAudience audience) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasionId, audience)
                .orElseThrow(() -> new GreetingNotFoundException(
                        "No template override found for audience: " + audience));
        overrideRepository.delete(override);
    }

    @Transactional(readOnly = true)
    public GreetingTemplateView getSelectionView(UserPrincipal principal, Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = getOccasion(context, occasionId);
        return resolveSelectionView(context.organisation().getId(), occasion, GreetingTemplateAudience.PERSONAL);
    }

    @Transactional(readOnly = true)
    public GreetingTemplateView getSelectionView(Long organisationId, Long occasionId) {
        GreetingOccasion occasion = occasionRepository.findByIdAndOrganisation_Id(occasionId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
        return resolveSelectionView(organisationId, occasion, GreetingTemplateAudience.PERSONAL);
    }

    @Transactional(readOnly = true)
    public GreetingTemplateView getSelectionViewForAudience(Long organisationId, Long occasionId,
            GreetingTemplateAudience audience) {
        GreetingOccasion occasion = occasionRepository.findByIdAndOrganisation_Id(occasionId, organisationId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found"));
        return resolveSelectionView(organisationId, occasion, audience);
    }

    private GreetingTemplateView resolveSelectionView(Long organisationId, GreetingOccasion occasion,
            GreetingTemplateAudience audience) {
        Long occasionId = occasion.getId();
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(organisationId, occasionId, audience)
                .or(() -> overrideRepository
                        .findByOrganisation_IdAndOccasion_IdAndAudienceIsNull(organisationId, occasionId))
                .orElse(null);

        String mode;
        String subject;
        String htmlBody;
        Long selectedDefaultId = null;
        Integer selectedVersion = null;

        if (override != null && override.getTemplateMode() == GreetingTemplateMode.CUSTOM) {
            mode = "CUSTOM";
            subject = override.getCustomSubject();
            htmlBody = override.getCustomHtmlBody();
        } else {
            Optional<GreetingTemplateDefault> selectedDefault = override != null
                    && override.getDefaultTemplate() != null
                            ? defaultRepository.findByIdAndOccasionKey(
                                    override.getDefaultTemplate().getId(), occasion.getOccasionKey())
                            : Optional.empty();
            selectedDefault = selectedDefault.or(() -> defaultRepository
                    .findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey()));
            mode = selectedDefault.isPresent() || override != null ? "DEFAULT" : "NOT_SET";
            subject = selectedDefault.map(GreetingTemplateDefault::getSubject).orElse("");
            htmlBody = selectedDefault.map(GreetingTemplateDefault::getHtmlBody).orElse("");
            selectedDefaultId = selectedDefault.map(GreetingTemplateDefault::getId).orElse(null);
            selectedVersion = selectedDefault.map(GreetingTemplateDefault::getVersion).orElse(null);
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

    private GreetingTemplateOverride findOrCreate(GreetingAdministratorContext context, GreetingOccasion occasion,
            GreetingTemplateAudience audience) {
        return overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasion.getId(), audience)
                .orElseGet(() -> GreetingTemplateOverride.builder()
                        .organisation(context.organisation())
                        .occasion(occasion)
                        .audience(audience)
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
        boolean hasAny = !overrideRepository
                .findByOrganisation_IdAndOccasion_Id(context.organisation().getId(), occasionId)
                .isEmpty();
        if (!hasAny) {
            return defaultRepository
                    .findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(occasion.getOccasionKey())
                    .isPresent() ? "DEFAULT" : "NOT_SET";
        }
        return hasAny ? "CUSTOM" : "NOT_SET";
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

    private GreetingTemplateOverrideResponse toResponse(GreetingTemplateOverride override) {
        String subject = null;
        String htmlBody = null;
        Long defaultTemplateId = null;
        Integer defaultTemplateVersion = null;

        if (GreetingTemplateMode.CUSTOM.equals(override.getTemplateMode())) {
            subject = override.getCustomSubject();
            htmlBody = override.getCustomHtmlBody();
        } else if (override.getDefaultTemplate() != null) {
            defaultTemplateId = override.getDefaultTemplate().getId();
            defaultTemplateVersion = override.getDefaultTemplate().getVersion();
            subject = override.getDefaultTemplate().getSubject();
            htmlBody = override.getDefaultTemplate().getHtmlBody();
        }

        List<Long> attachmentIds = attachmentRepository
                .findByOrganisation_IdAndTemplateOverride_IdOrderByDisplayOrderAscIdAsc(
                        override.getOrganisation().getId(), override.getId())
                .stream()
                .map(attachment -> attachment.getAsset().getId())
                .toList();

        return new GreetingTemplateOverrideResponse(
                override.getId(),
                override.getAudience(),
                override.getTemplateMode(),
                defaultTemplateId,
                defaultTemplateVersion,
                subject,
                htmlBody,
                override.getCustomSubject(),
                override.getCustomHtmlBody(),
                attachmentIds);
    }

    @Transactional
    public GreetingTemplateOverrideResponse addAttachment(UserPrincipal principal, Long occasionId,
            GreetingTemplateAudience audience, Long assetId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasionId, audience)
                .orElseThrow(() -> new GreetingNotFoundException(
                        "Save the template before adding attachments"));
        GreetingAsset asset = assetRepository.findById(assetId)
                .filter(item -> item.getOrganisation().getId().equals(context.organisation().getId()))
                .orElseThrow(() -> new GreetingNotFoundException("Greeting asset not found"));
        if (asset.getAssetType() != GreetingAsset.GreetingAssetType.ATTACHMENT) {
            throw new IllegalArgumentException("Only downloadable assets can be added as attachments");
        }
        if (!attachmentRepository.existsByTemplateOverride_IdAndAsset_Id(override.getId(), assetId)) {
            attachmentRepository.save(GreetingTemplateAttachment.builder()
                    .organisation(context.organisation())
                    .templateOverride(override)
                    .asset(asset)
                    .displayOrder(0)
                    .build());
        }
        return toResponse(override);
    }

    @Transactional
    public GreetingTemplateOverrideResponse removeAttachment(UserPrincipal principal, Long occasionId,
            GreetingTemplateAudience audience, Long assetId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        getOccasion(context, occasionId);
        GreetingTemplateOverride override = overrideRepository
                .findByOrganisation_IdAndOccasion_IdAndAudience(
                        context.organisation().getId(), occasionId, audience)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting template not found"));
        attachmentRepository.findByOrganisation_IdAndTemplateOverride_IdOrderByDisplayOrderAscIdAsc(
                        context.organisation().getId(), override.getId())
                .stream()
                .filter(attachment -> attachment.getAsset().getId().equals(assetId))
                .findFirst()
                .ifPresent(attachmentRepository::delete);
        return toResponse(override);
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
