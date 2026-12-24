package com.sellspark.SellsHRMS.notification.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.enums.TemplateKey;
import lombok.*;

/**
 * Request DTO for HRMS internal Connect email delivery API.
 * Used by Connect to request email delivery through HRMS tenant-aware SMTP.
 * All SMTP credentials remain in HRMS; Connect never sees passwords.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConnectEmailDeliveryRequest {

    /** Unique request identifier for correlation and idempotency */
    private UUID requestId;

    /** Source system: "HRMS" or "CRM" */
    private String sourceSystem;

    /** Source tenant ID (e.g., org-1, org-2) */
    private String sourceTenantId;

    /** Organiser user ID in the source tenant */
    private String organiserUserId;

    /** Idempotency key to prevent duplicate deliveries */
    private String idempotencyKey;

    /** Email template key (controlled set, not unrestricted) */
    private TemplateKey templateKey;

    /** Recipient email address */
    private String recipient;

    /** Recipient name for template rendering */
    private String recipientName;

    /** Template data variables for rendering */
    private Map<String, Object> templateData;

    /** Request creation timestamp */
    private Instant createdAt;

    /** Additional metadata */
    private Map<String, Object> metadata;}
