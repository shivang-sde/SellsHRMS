package com.sellspark.SellsHRMS.controller.api.orgadmin;

import java.util.ArrayList;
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
import com.sellspark.SellsHRMS.dto.greetings.EmployeeGreetingConfigUpdateRequest;
import com.sellspark.SellsHRMS.dto.greetings.EmployeeGreetingOfficialDateRequest;
import com.sellspark.SellsHRMS.dto.greetings.EmployeeGreetingOverrideRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingAssetResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkOccasionImportResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkTemplateImportResponse;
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
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplatePreviewRequest;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplatePreviewResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateSelectionResponse;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.exception.greetings.GreetingScheduleConflictException;
import com.sellspark.SellsHRMS.payload.ApiResponse;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.service.greetings.CreateGreetingOccasionCommand;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingAssetService;
import com.sellspark.SellsHRMS.service.greetings.GreetingBulkOccasionImportService;
import com.sellspark.SellsHRMS.service.greetings.GreetingBulkTemplateImportService;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccurrenceService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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
    private final GreetingAssetService assetService;
    private final GreetingBulkOccasionImportService bulkOccasionImportService;
    private final GreetingBulkTemplateImportService bulkTemplateImportService;
    private final EmployeeGreetingOccasionService employeeGreetingOccasionService;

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
        templateService.saveOverride(principal, occasionId, new GreetingTemplateOverrideRequest(
                GreetingTemplateAudience.PERSONAL,
                com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode.DEFAULT,
                request.defaultTemplateId(), null, null));
        return ResponseEntity.ok(ApiResponse.ok("System greeting template selected",
                GreetingTemplateSelectionResponse.from(templateService.getSelectionView(principal, occasionId))));
    }

    @PutMapping("/occasions/{occasionId}/templates/custom")
    public ResponseEntity<ApiResponse<GreetingTemplateSelectionResponse>> saveCustomTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @Valid @RequestBody GreetingCustomTemplateRequest request) {
        templateService.saveOverride(principal, occasionId, new GreetingTemplateOverrideRequest(
                GreetingTemplateAudience.PERSONAL,
                com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode.CUSTOM,
                null, request.subject(), request.htmlBody()));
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

    /* ========================================================================
       Audience-specific template configuration
       ======================================================================== */

    @GetMapping("/occasions/{occasionId}/templates/audience/{audience}")
    public ResponseEntity<ApiResponse<GreetingTemplateOverrideResponse>> getAudienceTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @PathVariable GreetingTemplateAudience audience) {
        return ResponseEntity.ok(ApiResponse.ok("Audience template loaded",
                templateService.getOverride(principal, occasionId, audience)));
    }

    @GetMapping("/occasions/{occasionId}/templates/audiences")
    public ResponseEntity<ApiResponse<List<GreetingTemplateOverrideResponse>>> getAllAudienceTemplates(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId) {
        return ResponseEntity.ok(ApiResponse.ok("All audience templates loaded",
                templateService.getAllOverrides(principal, occasionId)));
    }

    @PutMapping("/occasions/{occasionId}/templates/audience/{audience}")
    public ResponseEntity<ApiResponse<GreetingTemplateOverrideResponse>> saveAudienceTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @PathVariable GreetingTemplateAudience audience,
            @Valid @RequestBody GreetingTemplateOverrideRequest request) {
        GreetingTemplateOverrideRequest normalized = new GreetingTemplateOverrideRequest(
                audience, request.templateMode(), request.defaultTemplateId(),
                request.customSubject(), request.customHtmlBody());
        return ResponseEntity.ok(ApiResponse.ok("Audience template saved",
                templateService.saveOverride(principal, occasionId, normalized)));
    }

    @DeleteMapping("/occasions/{occasionId}/templates/audience/{audience}")
    public ResponseEntity<ApiResponse<Void>> deleteAudienceTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @PathVariable GreetingTemplateAudience audience) {
        templateService.deleteOverride(principal, occasionId, audience);
        return ResponseEntity.ok(ApiResponse.ok("Audience template removed", null));
    }

    @PostMapping("/occasions/{occasionId}/templates/audience/{audience}/attachments/{assetId}")
    public ResponseEntity<ApiResponse<GreetingTemplateOverrideResponse>> addTemplateAttachment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @PathVariable GreetingTemplateAudience audience,
            @PathVariable Long assetId) {
        return ResponseEntity.ok(ApiResponse.ok("Attachment linked",
                templateService.addAttachment(principal, occasionId, audience, assetId)));
    }

    @DeleteMapping("/occasions/{occasionId}/templates/audience/{audience}/attachments/{assetId}")
    public ResponseEntity<ApiResponse<GreetingTemplateOverrideResponse>> removeTemplateAttachment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long occasionId,
            @PathVariable GreetingTemplateAudience audience,
            @PathVariable Long assetId) {
        return ResponseEntity.ok(ApiResponse.ok("Attachment unlinked",
                templateService.removeAttachment(principal, occasionId, audience, assetId)));
    }

    /* ========================================================================
       Employee-based occasions (birthday / work anniversary)
       ======================================================================== */

    @GetMapping("/employee-occasions")
    public ResponseEntity<ApiResponse<List<EmployeeGreetingOccasionService.ReviewRow>>> listEmployeeOccasions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String occasionKey,
            @RequestParam(required = false) String issue,
            @RequestParam(required = false) String verificationStatus) {
        return ResponseEntity.ok(ApiResponse.ok("Employee occasion review loaded",
                employeeGreetingOccasionService.list(principal, occasionKey, issue, verificationStatus)));
    }

    @PostMapping("/employee-occasions/configure")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.ConfigurationResult>> configureEmployeeOccasions(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok("Employee occasions configured",
                employeeGreetingOccasionService.configureAll(principal)));
    }

    @PostMapping("/employee-occasions/reconcile")
    public ResponseEntity<ApiResponse<Integer>> reconcileEmployeeOccasions(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok("Employee occasions reconciled",
                employeeGreetingOccasionService.reconcileAll(principal)));
    }

    @PatchMapping("/employee-occasions/{employeeId}/{occasionKey}")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.ReviewRow>> updateEmployeeOccasion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long employeeId,
            @PathVariable String occasionKey,
            @RequestBody EmployeeGreetingConfigUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Employee occasion updated",
                employeeGreetingOccasionService.updateConfig(principal, employeeId, occasionKey,
                        request.dateAccuracy(), request.verificationStatus(), request.enabled())));
    }

    @PutMapping("/employee-occasions/{employeeId}/{occasionKey}/official-date")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.ReviewRow>> updateEmployeeOccasionOfficialDate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long employeeId,
            @PathVariable String occasionKey,
            @RequestBody EmployeeGreetingOfficialDateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Official employee date updated",
                employeeGreetingOccasionService.updateOfficialDate(principal, employeeId, occasionKey,
                        request.date())));
    }

    @PutMapping("/employee-occasions/{employeeId}/{occasionKey}/override")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.ReviewRow>> setEmployeeOccasionOverride(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long employeeId,
            @PathVariable String occasionKey,
            @RequestBody EmployeeGreetingOverrideRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Celebration-date override saved",
                employeeGreetingOccasionService.setOverride(principal, employeeId, occasionKey,
                        request.date(), request.reason())));
    }

    @DeleteMapping("/employee-occasions/{employeeId}/{occasionKey}/override")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.ReviewRow>> removeEmployeeOccasionOverride(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long employeeId,
            @PathVariable String occasionKey) {
        return ResponseEntity.ok(ApiResponse.ok("Celebration-date override removed",
                employeeGreetingOccasionService.removeOverride(principal, employeeId, occasionKey)));
    }

    @PostMapping("/employee-occasions/bulk/preview")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.BulkResult>> previewEmployeeOccasionBulk(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "paste", required = false) String paste) {
        try {
            return ResponseEntity.ok(ApiResponse.ok("Bulk correction preview generated",
                    employeeGreetingOccasionService.previewBulk(principal, readEmployeeOccasionRows(file, paste))));
        } catch (Exception exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Preview failed: " + exception.getMessage()));
        }
    }

    @PostMapping("/employee-occasions/bulk/confirm")
    public ResponseEntity<ApiResponse<EmployeeGreetingOccasionService.BulkResult>> confirmEmployeeOccasionBulk(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "paste", required = false) String paste) {
        try {
            return ResponseEntity.ok(ApiResponse.ok("Bulk correction completed",
                    employeeGreetingOccasionService.confirmBulk(principal, readEmployeeOccasionRows(file, paste))));
        } catch (Exception exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Bulk correction failed: " + exception.getMessage()));
        }
    }

    @GetMapping("/employee-occasions/bulk/template")
    public ResponseEntity<org.springframework.core.io.Resource> downloadEmployeeOccasionTemplate(
            @AuthenticationPrincipal UserPrincipal principal) {
        String csvContent = "employeeCode,occasionKey,date,applyTo,dateAccuracy,verificationStatus,reason\n"
                + "EMP001,EMPLOYEE_BIRTHDAY,1994-08-21,OFFICIAL,FULL_DATE,VERIFIED,\n"
                + "EMP001,WORK_ANNIVERSARY,2021-04-12,CELEBRATION,FULL_DATE,,Joined mid-year\n";
        org.springframework.core.io.ByteArrayResource resource =
                new org.springframework.core.io.ByteArrayResource(csvContent.getBytes());
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=employee-occasion-corrections-template.csv")
                .body(resource);
    }

    private List<String[]> readEmployeeOccasionRows(MultipartFile file, String paste) throws java.io.IOException {
        List<String[]> rows;
        if (file != null && !file.isEmpty()) {
            String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
            if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) {
                rows = readWorkbook(file.getInputStream());
            } else if (filename.endsWith(".csv")) {
                rows = parseCsv(file.getInputStream());
            } else {
                throw new IllegalArgumentException("Upload a CSV or XLSX file");
            }
        } else if (paste != null && !paste.isBlank()) {
            rows = parseCsv(new java.io.ByteArrayInputStream(
                    paste.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } else {
            throw new IllegalArgumentException("Upload a CSV/XLSX file or paste rows");
        }
        if (!rows.isEmpty() && String.join(" ", rows.get(0)).toLowerCase()
                .replace(" ", "").contains("employeecode")) {
            rows = rows.subList(1, rows.size());
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No data rows were found");
        }
        return rows;
    }

    /* ========================================================================
       Bulk occasion import
       ======================================================================== */

    @PostMapping("/bulk/occasions/preview")
    public ResponseEntity<ApiResponse<GreetingBulkOccasionImportResponse>> previewOccasionImport(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "paste", required = false) String paste) {
        try {
            List<String[]> rows = readOccasionRows(file, paste);
            return ResponseEntity.ok(ApiResponse.ok("Occasion import preview generated",
                    bulkOccasionImportService.preview(principal, rows)));
        } catch (Exception exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Preview failed: " + exception.getMessage()));
        }
    }

    @PostMapping("/bulk/occasions/confirm")
    public ResponseEntity<ApiResponse<GreetingBulkOccasionImportResponse>> confirmOccasionImport(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "paste", required = false) String paste) {
        try {
            List<String[]> rows = readOccasionRows(file, paste);
            return ResponseEntity.ok(ApiResponse.ok("Bulk occasion import completed",
                    bulkOccasionImportService.confirm(principal, rows)));
        } catch (Exception exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Import failed: " + exception.getMessage()));
        }
    }

    private List<String[]> readOccasionRows(MultipartFile file, String paste) throws java.io.IOException {
        List<String[]> rows;
        if (file != null && !file.isEmpty()) {
            String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
            if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) {
                rows = readWorkbook(file.getInputStream());
            } else if (filename.endsWith(".csv")) {
                rows = parseCsv(file.getInputStream());
            } else {
                throw new IllegalArgumentException("Upload a CSV or XLSX file");
            }
        } else if (paste != null && !paste.isBlank()) {
            rows = parseCsv(new java.io.ByteArrayInputStream(
                    paste.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } else {
            throw new IllegalArgumentException("Upload a CSV/XLSX file or paste rows");
        }
        if (!rows.isEmpty() && String.valueOf(rows.get(0)[0]).toLowerCase().contains("occasionname")) {
            rows = rows.subList(1, rows.size());
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No data rows were found");
        }
        return rows;
    }

    private List<String[]> readWorkbook(java.io.InputStream inputStream) throws java.io.IOException {
        List<String[]> rows = new ArrayList<>();
        try (var workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(inputStream)) {
            var sheet = workbook.getSheetAt(0);
            var formatter = new org.apache.poi.ss.usermodel.DataFormatter();
            for (var row : sheet) {
                List<String> cells = new ArrayList<>();
                int last = Math.max(row.getLastCellNum(), 7);
                for (int i = 0; i < last; i++) {
                    var cell = row.getCell(i);
                    cells.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                if (cells.stream().anyMatch(cell -> !cell.isBlank())) {
                    rows.add(cells.toArray(new String[0]));
                }
            }
        }
        return rows;
    }

    @GetMapping("/bulk/occasions/template")
    public ResponseEntity<org.springframework.core.io.Resource> downloadImportTemplate(
            @AuthenticationPrincipal UserPrincipal principal) {
        String csvContent = "occasionName,occasionType,dateSource,date,recurrence,enabled\n"
                + "Diwali,FESTIVAL,FIXED_DATE,11-08,ANNUAL_DATE,Yes\n"
                + "Employee Birthday,BIRTHDAY,EMPLOYEE_DATE_OF_BIRTH,01-01,ANNUAL_DATE,Yes\n"
                + "Work Anniversary,ANNIVERSARY,EMPLOYEE_JOINING_DATE,,VARIABLE_ANNUAL_DATE,Yes\n";
        org.springframework.core.io.ByteArrayResource resource =
                new org.springframework.core.io.ByteArrayResource(csvContent.getBytes());
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=greeting-occasion-import-template.csv")
                .body(resource);
    }

    /* ========================================================================
       Bulk template import
       ======================================================================== */

    @PostMapping("/bulk/templates/preview")
    public ResponseEntity<ApiResponse<GreetingBulkTemplateImportResponse>> previewTemplateImport(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long occasionId,
            @RequestParam GreetingTemplateAudience audience,
            @RequestParam String subject,
            @RequestParam(value = "htmlFile", required = false) MultipartFile htmlFile,
            @RequestParam(value = "zipFile", required = false) MultipartFile zipFile,
            @RequestParam(value = "paste", required = false) String paste) {
        return ResponseEntity.ok(ApiResponse.ok("Template import preview generated",
                bulkTemplateImportService.previewSingle(principal, occasionId, audience, subject,
                        htmlFile, zipFile, paste)));
    }

    @PostMapping("/bulk/templates/import")
    public ResponseEntity<ApiResponse<GreetingBulkTemplateImportResponse>> importTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long occasionId,
            @RequestParam GreetingTemplateAudience audience,
            @RequestParam String subject,
            @RequestParam(defaultValue = "false") boolean replace,
            @RequestParam(value = "htmlFile", required = false) MultipartFile htmlFile,
            @RequestParam(value = "zipFile", required = false) MultipartFile zipFile,
            @RequestParam(value = "paste", required = false) String paste) {
        return ResponseEntity.ok(ApiResponse.ok("Template import completed",
                bulkTemplateImportService.importSingle(principal, occasionId, audience, subject,
                        htmlFile, zipFile, paste, replace, false)));
    }

    @PostMapping("/bulk/templates/mapping/preview")
    public ResponseEntity<ApiResponse<GreetingBulkTemplateImportResponse>> previewTemplateMapping(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("mappingFile") MultipartFile mappingFile,
            @RequestParam(value = "zipFile", required = false) MultipartFile zipFile) {
        return ResponseEntity.ok(ApiResponse.ok("Template mapping preview generated",
                bulkTemplateImportService.importMapping(principal, mappingFile, zipFile, false, true)));
    }

    @PostMapping("/bulk/templates/mapping/import")
    public ResponseEntity<ApiResponse<GreetingBulkTemplateImportResponse>> importTemplateMapping(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("mappingFile") MultipartFile mappingFile,
            @RequestParam(value = "zipFile", required = false) MultipartFile zipFile,
            @RequestParam(defaultValue = "false") boolean replace) {
        return ResponseEntity.ok(ApiResponse.ok("Template mapping import completed",
                bulkTemplateImportService.importMapping(principal, mappingFile, zipFile, replace, false)));
    }

    @GetMapping("/bulk/templates/mapping/template")
    public ResponseEntity<org.springframework.core.io.Resource> downloadTemplateMappingTemplate(
            @AuthenticationPrincipal UserPrincipal principal) {
        String csvContent = "occasionKey,audience,subject,htmlFile\n"
                + "DIWALI,ORGANISATION,Happy Diwali from {{organisationName}},diwali.html\n"
                + "EMPLOYEE_BIRTHDAY,TEAM,Happy birthday {{subjectEmployeeName}},birthday.html\n";
        org.springframework.core.io.ByteArrayResource resource =
                new org.springframework.core.io.ByteArrayResource(csvContent.getBytes());
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=greeting-template-mapping-template.csv")
                .body(resource);
    }

    /* ========================================================================
       Asset management
       ======================================================================== */

    @GetMapping("/assets")
    public ResponseEntity<ApiResponse<List<com.sellspark.SellsHRMS.dto.greetings.GreetingAssetResponse>>> listAssets(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "INLINE_IMAGE") String type) {
        GreetingAsset.GreetingAssetType assetType;
        try {
            assetType = GreetingAsset.GreetingAssetType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Invalid asset type: " + type));
        }
        return ResponseEntity.ok(ApiResponse.ok("Assets loaded",
                assetService.listAssets(principal, assetType)));
    }

    @PostMapping("/assets")
    public ResponseEntity<ApiResponse<com.sellspark.SellsHRMS.dto.greetings.GreetingAssetResponse>> uploadAsset(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "INLINE_IMAGE") String type,
            @RequestParam(required = false) Long occasionId) {
        GreetingAsset.GreetingAssetType assetType;
        try {
            assetType = GreetingAsset.GreetingAssetType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.fail("Invalid asset type: " + type));
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Asset uploaded",
                        assetService.uploadAsset(principal, file, assetType, occasionId)));
    }

    @DeleteMapping("/assets/{assetId}")
    public ResponseEntity<ApiResponse<Void>> deleteAsset(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long assetId) {
        assetService.deleteAsset(principal, assetId);
        return ResponseEntity.ok(ApiResponse.ok("Asset deleted", null));
    }

    @GetMapping("/assets/{assetId}/content")
    public ResponseEntity<byte[]> getAssetContent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long assetId) {
        GreetingAssetService.AssetContent content = assetService.getAssetContent(principal, assetId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.contentType()))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.inline()
                                .filename(content.originalFilename()).build().toString())
                .body(content.bytes());
    }

    private List<String[]> parseCsv(java.io.InputStream inputStream) {
        List<String[]> rows = new ArrayList<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(inputStream, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split(",", -1);
                for (int i = 0; i < fields.length; i++) {
                    fields[i] = fields[i].trim();
                    if (fields[i].startsWith("\"") && fields[i].endsWith("\"")) {
                        fields[i] = fields[i].substring(1, fields[i].length() - 1);
                    }
                }
                rows.add(fields);
            }
        } catch (java.io.IOException exception) {
            throw new IllegalArgumentException("Could not read CSV file", exception);
        }
        return rows;
    }

    /* ========================================================================
       Exception handlers
       ======================================================================== */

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
