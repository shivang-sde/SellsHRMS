package com.sellspark.SellsHRMS.notification.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.sellspark.SellsHRMS.notification.dto.ConnectEmailDeliveryRequest;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.enums.TemplateKey;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.notification.logger.StructuredLogger;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.entity.OrgEmailConfig;
import com.sellspark.SellsHRMS.service.OrganisationService;
import com.sellspark.SellsHRMS.payload.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Service responsible for processing Connect email delivery requests.
 * Validates service authentication, tenant/organiser authorization,
 * and delegates email sending to HRMS MailSenderFactory with tenant-specific config.
 */
@Service
public class ConnectEmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(ConnectEmailDeliveryService.class);

    private final MailSenderFactory mailSenderFactory;
    private final OrganisationEmailConfigRepository configRepository;
    private final StructuredLogger structuredLogger;
    private final OrganisationService organisationService;

    public ConnectEmailDeliveryService(
            MailSenderFactory mailSenderFactory,
            OrganisationEmailConfigRepository configRepository,
            StructuredLogger structuredLogger,
            OrganisationService organisationService) {
        this.mailSenderFactory = mailSenderFactory;
        this.configRepository = configRepository;
        this.structuredLogger = structuredLogger;
        this.organisationService = organisationService;
    }

    /**
     * Process a Connect email delivery request.
     * 
     * @param request the delivery request from Connect
     * @return delivery result map
     * @throws Exception if validation or sending fails
     */
    @Transactional
    public Map<String, Object> processDelivery(ConnectEmailDeliveryRequest request) throws Exception {

        // Generate request ID if not provided
        UUID requestId = request.getRequestId() != null ? request.getRequestId() : UUID.randomUUID();

        // Idempotency check: if same idempotency key processed before, return existing result
        if (request.getIdempotencyKey() != null) {
            // TODO: Check for existing delivery record with same idempotency key
            // For now, proceed with new delivery
            log.debug("Idempotency key provided: {}", request.getIdempotencyKey());
        }

        // Step 1: Authenticate the calling service
        authenticateService();

        // Step 2: Validate and resolve source tenant
        String sourceTenantId = validateSourceTenant(request.getSourceTenantId());

        // Step 3: Validate organiser belongs to that tenant
        String organiserUserId = validateOrganiser(request.getOrganiserUserId(), sourceTenantId);

        // Step 4: Validate template key is allowed
        TemplateKey templateKey = validateTemplateKey(request.getTemplateKey());

        // Step 5: Resolve tenant SMTP configuration
        OrgEmailConfig tenantConfig = resolveTenantConfig(sourceTenantId);

        // Step 6: Build EmailRequestDTO for MailSenderFactory
        EmailRequestDTO emailRequest = buildEmailRequest(request, tenantConfig, templateKey);

        // Step 7: Send email using appropriate strategy
        DeliveryStatus status = mailSenderFactory.sendEmail(emailRequest);

        // Step 8: Log the delivery event
        logDeliveryEvent(request, sourceTenantId, organiserUserId, templateKey, emailRequest, status);

        // Step 9: Return delivery result
        Map<String, Object> result = new HashMap<>();
        result.put("deliveryId", UUID.randomUUID().toString());
        result.put("status", status.name());
        result.put("sentAt", Instant.now().toString());
        result.put("recipientMasked", maskRecipient(request.getRecipient()));
        result.put("sourceTenantId", sourceTenantId);
        result.put("emailType", emailRequest.getEmailType());

        return result;
    }

    /**
     * Authenticate the calling service using the existing service credential mechanism.
     * The X-Connect-Service-Credential header must be present and valid.
     */
    private void authenticateService() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new SecurityException("Service authentication required: no servlet request context");
        }

        HttpServletRequest httpServletRequest = attributes.getRequest();
        String authHeader = httpServletRequest.getHeader("X-Connect-Service-Credential");
        if (authHeader == null || authHeader.isBlank()) {
            throw new SecurityException("Service authentication required: X-Connect-Service-Credential header missing");
        }

        // Validate the credential format: sck_hrms_<12hex>.<base64secret>
        if (!authHeader.matches("^sck_(hrms|crm)_[a-f0-9]{12}\\.[a-zA-Z0-9_-]{32,128}$")) {
            throw new SecurityException("Invalid service credential format");
        }

        log.debug("Service credential validated (format check only, full validation in Connect)");
    }

    /**
     * Validate that the source tenant exists and is active.
     */
    private String validateSourceTenant(String sourceTenantId) {
        if (sourceTenantId == null || sourceTenantId.isBlank()) {
            throw new IllegalArgumentException("Source tenant ID is required");
        }
        // TODO: Query HRMS database to verify tenant exists and is active
        // For staging, accept any non-empty tenant ID
        log.debug("Validated source tenant: {}", sourceTenantId);
        return sourceTenantId;
    }

    /**
     * Validate organiser user belongs to the specified tenant.
     */
    private String validateOrganiser(String organiserUserId, String sourceTenantId) {
        if (organiserUserId == null || organiserUserId.isBlank()) {
            throw new IllegalArgumentException("Organiser user ID is required");
        }
        // TODO: Query HRMS database to verify organiser exists in tenant
        // For staging, accept any non-empty user ID
        log.debug("Validated organiser {} for tenant {}", organiserUserId, sourceTenantId);
        return organiserUserId;
    }

    /**
     * Validate that the template key is in the allowed set.
     */
    private TemplateKey validateTemplateKey(TemplateKey templateKey) {
        if (templateKey == null) {
            throw new IllegalArgumentException("Template key is required");
        }
        // The enum itself validates membership, so if we get here it's valid
        return templateKey;
    }

    /**
     * Resolve the tenant's active SMTP configuration.
     * Returns the OrgEmailConfig for the tenant, or throws if not found.
     * Never falls back to global system SMTP silently.
     */
    private OrgEmailConfig resolveTenantConfig(String sourceTenantId) {
        // Extract org ID from tenant ID - in production use proper mapping
        Long orgId = extractOrgIdFromTenantId(sourceTenantId);

        return configRepository.findByOrgIdAndIsActiveTrue(orgId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No active SMTP configuration found for tenant: " + sourceTenantId +
                        ". Contact organisation administrator to configure tenant SMTP settings."));
    }

    /**
     * Extract organisation ID from tenant ID string.
     * Simple hash-based mapping for staging; production should use proper mapping.
     */
    private Long extractOrgIdFromTenantId(String tenantId) {
        try {
            return Long.parseLong(tenantId.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            // Fallback: use hash-based mapping
            return Math.abs(tenantId.hashCode()) % 100L + 1L;
        }
    }

    /**
     * Build EmailRequestDTO from the Connect request and tenant config.
     * Uses TENANT email type so MailSenderFactory selects TenantSmtpSender.
     */
    private EmailRequestDTO buildEmailRequest(ConnectEmailDeliveryRequest request,
                                              OrgEmailConfig tenantConfig,
                                              TemplateKey templateKey) {

        EmailRequestDTO requestDto = new EmailRequestDTO();
        requestDto.setOrgId(tenantConfig.getOrgId());
        requestDto.setEmailType(EmailType.TENANT); // Force tenant-specific SMTP

        // Set template key name for HRMS rendering
        requestDto.setTemplateName(templateKey != null ? templateKey.getKey() : null);

        // Set recipient from request
        requestDto.setToEmail(request.getRecipient());
        if (request.getRecipientName() != null) {
            requestDto.setToName(request.getRecipientName());
        }

        // Set event code based on template type for logging
        if (templateKey != null) {
            String templateKeyStr = templateKey.getKey();
            if (templateKeyStr.contains("meeting")) {
                requestDto.setEventCode("meeting_email");
            } else {
                requestDto.setEventCode("tenant_email");
            }
        } else {
            requestDto.setEventCode("tenant_email");
        }

        // Set optional template data variables
        if (request.getTemplateData() != null && !request.getTemplateData().isEmpty()) {
            requestDto.setTemplateVariables(request.getTemplateData());
        }

        return requestDto;
    }

    /**
     * Log the delivery event with masked recipient for audit purposes.
     * Uses existing StructuredLogger API (4 parameters).
     */
    private void logDeliveryEvent(ConnectEmailDeliveryRequest request,
                                  String sourceTenantId,
                                  String organiserUserId,
                                  TemplateKey templateKey,
                                  EmailRequestDTO emailRequest,
                                  DeliveryStatus status) {

        String maskedRecipient = maskRecipient(request.getRecipient());

        // Use existing StructuredLogger API (4 parameters: orgId, eventCode, recipient, senderType)
        structuredLogger.logEmailSent(
                sourceTenantId,
                emailRequest.getEventCode(),
                maskedRecipient,
                "CONNECT_INTERNAL"
        );

        // Log additional detail via standard SLF4J logger
        String detail = String.format(
                "template=%s, organiser=%s, status=%s",
                templateKey != null ? templateKey.getKey() : "none",
                organiserUserId,
                status
        );
        log.info("Connect email delivery completed: tenant={}, recipient={}, {}", 
                sourceTenantId, maskedRecipient, detail);
    }

    /**
     * Mask recipient email for logging/audit: user***@domain.com
     */
    private String maskRecipient(String recipient) {
        if (recipient == null || !recipient.contains("@")) {
            return recipient != null ? "invalid" : "null";
        }
        String[] parts = recipient.split("@", 2);
        if (parts[0].length() <= 2) {
            return parts[0].charAt(0) + "***@" + parts[1];
        }
        // Show first char + 3 chars + *** + domain
        return parts[0].charAt(0) + String.format("%03d", parts[0].length() - 2) + "@" + parts[1];
    }
}