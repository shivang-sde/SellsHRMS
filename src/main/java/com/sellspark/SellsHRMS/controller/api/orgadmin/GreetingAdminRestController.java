package com.sellspark.SellsHRMS.controller.api.orgadmin;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingCatalogOccasionResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingDeliveryCountsResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingCustomTemplateRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingDeliveryResolveRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingDeliverySummaryResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionEnabledRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionOverviewResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccasionUpdateRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccurrenceRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingOccurrenceResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateDefaultRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplatePreviewRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplatePreviewResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateSelectionResponse;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.exception.greetings.GreetingScheduleConflictException;
import com.sellspark.SellsHRMS.payload.ApiResponse;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.service.greetings.CreateGreetingOccasionCommand;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccurrenceService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/org-admin/greetings")
@PreAuthorize("hasAuthority('ORG_ADMIN')")
@RequiredArgsConstructor
public class GreetingAdminRestController {

    private final GreetingOccasionService occasionService;
    private final GreetingTemplateService templateService;
    private final GreetingOccurrenceService occurrenceService;
    private final GreetingDeliveryService deliveryService;
    private final GreetingOrganisationContextService contextService;
    private final GreetingDeliveryRepository deliveryRepository;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<GreetingOccasionOverviewResponse>> overview(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<GreetingOccasionResponse> organisationOccasions = occasionService
                .getOrganisationOccasions(principal)
                .stream()
                .map(occasion -> GreetingOccasionResponse.from(
                        occasion, templateService.getSelectionMode(principal, occasion.getId())))
                .toList();

        List<GreetingCatalogOccasionResponse> systemOccasions = occasionService.getSystemOccasions(principal)
                .stream()
                .map(catalog -> GreetingCatalogOccasionResponse.from(
                        catalog,
                        occasionService.isSystemOccasionAdded(principal, catalog.getId())))
                .toList();

        List<GreetingOccurrenceResponse> occurrences = occurrenceService.getOccurrences(principal).stream()
                .map(GreetingOccurrenceResponse::from)
                .toList();
        java.time.LocalDateTime now = java.time.LocalDateTime.now(java.time.ZoneOffset.UTC);
        int enabled = (int) organisationOccasions.stream().filter(GreetingOccasionResponse::enabled).count();
        int customised = (int) organisationOccasions.stream()
                .filter(o -> "CUSTOM".equals(o.templateMode()))
                .count();
        int upcoming = (int) occurrences.stream()
                .filter(o -> o.status() == com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus.PENDING
                        && o.scheduledAtUtc() != null
                        && o.scheduledAtUtc().isAfter(now))
                .count();
        int attention = (int) organisationOccasions.stream()
                .filter(o -> o.enabled() && !"CUSTOM".equals(o.templateMode())
                        && templateService.getSelectionView(principal, o.id()).defaultTemplateId() == null)
                .count();
        attention += (int) organisationOccasions.stream()
                .filter(o -> o.enabled() && !occasionService.hasActiveSmtpConfiguration(principal))
                .count();
        if (attention > organisationOccasions.size()) {
            attention = organisationOccasions.size();
        }
        return ResponseEntity.ok(ApiResponse.ok("Greeting occasions loaded", new GreetingOccasionOverviewResponse(
                systemOccasions,
                organisationOccasions,
                organisationOccasions.size(),
                enabled,
                customised,
                attention,
                upcoming)));
    }

    @GetMapping("/smtp-status")
    public ResponseEntity<ApiResponse<Boolean>> getSmtpReadiness(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok("Organisation SMTP readiness loaded",
                occasionService.hasActiveSmtpConfiguration(principal)));
    }

    @GetMapping("/occasions/{occasionId}")
    public ResponseEntity<ApiResponse<GreetingOccasionResponse>> getOccasion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId) {
        var occasion = occasionService.get(principal, occasionId);
        return ResponseEntity.ok(ApiResponse.ok("Greeting occasion loaded",
                GreetingOccasionResponse.from(occasion, templateService.getSelectionMode(principal, occasionId))));
    }

    @PostMapping("/occasions")
    public ResponseEntity<ApiResponse<GreetingOccasionResponse>> createOccasion(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody GreetingOccasionRequest request) {
        var occasion = occasionService.create(principal, new CreateGreetingOccasionCommand(
                request.systemCatalogId(),
                request.occasionKey(),
                request.occasionName(),
                request.description(),
                request.recurrenceType(),
                request.fixedDate(),
                request.annualMonth(),
                request.annualDay(),
                request.timezone()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Greeting occasion created",
                GreetingOccasionResponse.from(occasion, templateService.getSelectionMode(principal, occasion.getId()))));
    }

    @PutMapping("/occasions/{occasionId}")
    public ResponseEntity<ApiResponse<GreetingOccasionResponse>> updateOccasion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingOccasionUpdateRequest request) {
        var occasion = occasionService.update(principal, occasionId, request);
        return ResponseEntity.ok(ApiResponse.ok("Greeting occasion updated",
                GreetingOccasionResponse.from(occasion, templateService.getSelectionMode(principal, occasionId))));
    }

    @PatchMapping("/occasions/{occasionId}/enabled")
    public ResponseEntity<ApiResponse<GreetingOccasionResponse>> setEnabled(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingOccasionEnabledRequest request) {
        var occasion = occasionService.setEnabled(principal, occasionId, request.enabled());
        return ResponseEntity.ok(ApiResponse.ok("Greeting occasion status updated",
                GreetingOccasionResponse.from(occasion, templateService.getSelectionMode(principal, occasionId))));
    }

    @GetMapping("/occasions/{occasionId}/templates/defaults")
    public ResponseEntity<ApiResponse<List<GreetingTemplateResponse>>> getDefaultTemplates(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId) {
        return ResponseEntity.ok(ApiResponse.ok("Default greeting templates loaded",
                templateService.getAvailableDefaults(principal, occasionId).stream()
                        .map(GreetingTemplateResponse::from)
                        .toList()));
    }

    @GetMapping("/occasions/{occasionId}/templates/selection")
    public ResponseEntity<ApiResponse<GreetingTemplateSelectionResponse>> getTemplateSelection(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId) {
        return ResponseEntity.ok(ApiResponse.ok("Greeting template selection loaded",
                GreetingTemplateSelectionResponse.from(templateService.getSelectionView(principal, occasionId))));
    }

    @PutMapping("/occasions/{occasionId}/templates/default")
    public ResponseEntity<ApiResponse<GreetingTemplateSelectionResponse>> selectDefaultTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingTemplateDefaultRequest request) {
        templateService.selectDefault(principal, occasionId, request.defaultTemplateId());
        return ResponseEntity.ok(ApiResponse.ok("System greeting template selected",
                GreetingTemplateSelectionResponse.from(templateService.getSelectionView(principal, occasionId))));
    }

    @PutMapping("/occasions/{occasionId}/templates/custom")
    public ResponseEntity<ApiResponse<GreetingTemplateSelectionResponse>> saveCustomTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingCustomTemplateRequest request) {
        templateService.saveCustom(principal, occasionId, request.subject(), request.htmlBody());
        return ResponseEntity.ok(ApiResponse.ok("Custom greeting template saved",
                GreetingTemplateSelectionResponse.from(templateService.getSelectionView(principal, occasionId))));
    }

    @PostMapping("/occasions/{occasionId}/templates/preview")
    public ResponseEntity<ApiResponse<GreetingTemplatePreviewResponse>> previewTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody(required = false) GreetingTemplatePreviewRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Greeting preview rendered",
                GreetingTemplatePreviewResponse.from(templateService.preview(
                        principal, occasionId, request == null ? null : request.employeeName(),
                        request == null ? null : request.subject(),
                        request == null ? null : request.htmlBody()))));
    }

    @GetMapping("/occurrences")
    public ResponseEntity<ApiResponse<List<GreetingOccurrenceResponse>>> getOccurrences(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok("Greeting occurrences loaded",
                occurrenceService.getOccurrences(principal).stream()
                        .map(GreetingOccurrenceResponse::from)
                        .toList()));
    }

    @GetMapping("/occasions/{occasionId}/occurrences")
    public ResponseEntity<ApiResponse<GreetingOccurrenceResponse>> getExistingOccurrence(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @org.springframework.web.bind.annotation.RequestParam Integer year) {
        return ResponseEntity.ok(ApiResponse.ok("Greeting occurrence loaded",
                GreetingOccurrenceResponse.from(occurrenceService.getExisting(principal, occasionId, year))));
    }

    @PostMapping("/occasions/{occasionId}/occurrences")
    public ResponseEntity<ApiResponse<GreetingOccurrenceResponse>> scheduleOccurrence(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingOccurrenceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Greeting occurrence saved",
                GreetingOccurrenceResponse.from(occurrenceService.schedule(
                        principal, occasionId, request.scheduledLocalDateTime(), request.timezone()))));
    }

    @GetMapping("/deliveries/{occasionId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<GreetingDeliverySummaryResponse>>> listDeliveries(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        List<GreetingDeliverySummaryResponse> deliveries = deliveryRepository
                .findByOrganisationAndOccurrenceWithEmployee(context.organisation().getId(), occasionId)
                .stream()
                .map(GreetingAdminRestController::deliverySummary)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok("Greeting deliveries loaded", deliveries));
    }

    @GetMapping("/deliveries/counts")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<GreetingDeliveryCountsResponse>> deliveryCounts(
            @AuthenticationPrincipal UserPrincipal principal) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        int[] counts = new int[GreetingDeliveryStatus.values().length];
        for (Object[] row : deliveryRepository.countByOrganisationIdGroupByStatus(
                context.organisation().getId())) {
            GreetingDeliveryStatus status = (GreetingDeliveryStatus) row[0];
            Number count = (Number) row[1];
            counts[status.ordinal()] = count.intValue();
        }
        return ResponseEntity.ok(ApiResponse.ok("Greeting delivery counts loaded",
                GreetingDeliveryCountsResponse.from(counts)));
    }

    @PostMapping("/deliveries/{deliveryId}/resolve")
    public ResponseEntity<ApiResponse<GreetingDeliverySummaryResponse>> resolveDelivery(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long deliveryId,
            @Valid @RequestBody GreetingDeliveryResolveRequest request) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        String resolvedBy = principal.getEmail() == null ? principal.getId().toString()
                : principal.getEmail();
        GreetingDelivery delivery = deliveryService.resolveDelivery(
                context.organisation().getId(), deliveryId,
                request.targetStatus(), request.failureCode(), resolvedBy, request.reason());
        return ResponseEntity.ok(ApiResponse.ok("Greeting delivery resolved", deliverySummary(delivery)));
    }

    private static GreetingDeliverySummaryResponse deliverySummary(GreetingDelivery delivery) {
        String firstName = delivery.getEmployee().getFirstName() == null ? ""
                : delivery.getEmployee().getFirstName();
        String lastName = delivery.getEmployee().getLastName() == null ? ""
                : delivery.getEmployee().getLastName();
        String name = (firstName + " " + lastName).trim();
        return GreetingDeliverySummaryResponse.from(delivery, name);
    }

    @ExceptionHandler(GreetingNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(GreetingNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(exception.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(ApiResponse.fail(exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConflict(DataIntegrityViolationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.fail("The greeting configuration conflicts with an existing record"));
    }

    @ExceptionHandler(GreetingScheduleConflictException.class)
    public ResponseEntity<ApiResponse<Void>> handleScheduleConflict(GreetingScheduleConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(exception.getMessage()));
    }
}
