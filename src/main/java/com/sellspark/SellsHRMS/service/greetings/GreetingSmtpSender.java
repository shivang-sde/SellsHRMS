package com.sellspark.SellsHRMS.service.greetings;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.sellspark.SellsHRMS.notification.dto.EmailAttachment;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.DeliveryStatus;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.factory.MailSenderFactory;
import com.sellspark.SellsHRMS.service.greetings.GreetingDeliveryService.DeliveryOutcome;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sends greeting deliveries exclusively through the organisation's tenant SMTP.
 * Never falls back to platform SMTP. Maps sender outcomes to delivery outcomes
 * used by the worker for state transitions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GreetingSmtpSender {

    private static final Pattern ASSET_IMAGE = Pattern.compile(
            "src\\s*=\\s*[\"']([^\"']*/api/org-admin/greetings/assets/(\\d+)/content)[\"']",
            Pattern.CASE_INSENSITIVE);

    private final MailSenderFactory mailSenderFactory;
    private final GreetingAssetService assetService;

    /**
     * Outcome of a single SMTP send attempt, including the failure code to persist.
     */
    public record SmtpSendResult(GreetingDeliveryService.DeliveryOutcome outcome, String failureCode) {
    }

    public SmtpSendResult send(Long orgId, String toEmail, String toName, String subject, String htmlBody,
            List<Long> attachmentAssetIds) {
        if (orgId == null) {
            return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "MISSING_ORGANISATION");
        }

        // Inline images: swap authenticated asset URLs for CID references so mail
        // clients can render them without a session. Missing assets abort the send.
        List<EmailAttachment> attachments = new ArrayList<>();
        Matcher matcher = ASSET_IMAGE.matcher(htmlBody);
        StringBuilder cidHtml = new StringBuilder();
        List<Long> inlineIds = new ArrayList<>();
        while (matcher.find()) {
            Long assetId = Long.valueOf(matcher.group(2));
            GreetingAssetService.AssetContent content = assetService.loadForSending(orgId, assetId);
            if (content == null) {
                return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "ASSET_MISSING");
            }
            String cid = "greeting-asset-" + assetId;
            matcher.appendReplacement(cidHtml, Matcher.quoteReplacement("src=\"cid:" + cid + "\""));
            attachments.add(new EmailAttachment(content.originalFilename(), content.contentType(),
                    content.bytes(), true, cid));
            inlineIds.add(assetId);
        }
        matcher.appendTail(cidHtml);

        if (attachmentAssetIds != null) {
            for (Long assetId : attachmentAssetIds) {
                if (assetId == null || inlineIds.contains(assetId)) {
                    continue;
                }
                GreetingAssetService.AssetContent content = assetService.loadForSending(orgId, assetId);
                if (content == null) {
                    return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "ASSET_MISSING");
                }
                attachments.add(new EmailAttachment(content.originalFilename(), content.contentType(),
                        content.bytes(), false, null));
            }
        }

        EmailRequestDTO request = EmailRequestDTO.builder()
                .orgId(orgId)
                .eventCode("EMPLOYEE_GREETING")
                .toEmail(toEmail)
                .toName(toName)
                .subject(subject)
                .body(cidHtml.toString())
                .emailType(EmailType.TENANT)
                .attachments(attachments)
                .build();

        try {
            DeliveryStatus status = mailSenderFactory.sendEmail(request);
            return switch (status) {
                case SENT -> new SmtpSendResult(DeliveryOutcome.SENT, null);
                case RATE_LIMITED -> new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "RATE_LIMITED");
                case FAILED -> new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "SMTP_TRANSPORT_FAILURE");
                case PENDING, RETRYING ->
                    new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "UNEXPECTED_SENDER_STATUS");
            };
        } catch (InvalidSMTPConfigException exception) {
            // Missing, inactive, or invalid organisation SMTP config. Definitely not sent.
            // Never fall back to platform SMTP.
            return new SmtpSendResult(DeliveryOutcome.DEFINITELY_NOT_SENT, "MISSING_SMTP_CONFIG");
        } catch (Exception exception) {
            // Any other sender failure: ambiguous outcome, manual review required.
            log.warn("Greeting SMTP send failed for org {} to {}: {}", orgId, mask(toEmail),
                    sanitize(exception.getMessage()));
            return new SmtpSendResult(DeliveryOutcome.AMBIGUOUS, "UNEXPECTED_SENDER_FAILURE");
        }
    }

    private static String mask(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        String[] parts = email.split("@", 2);
        if (parts[0].length() <= 2) {
            return email;
        }
        return parts[0].charAt(0) + "***@" + parts[1];
    }

    private static String sanitize(String message) {
        if (message == null) {
            return null;
        }
        return message.replaceAll("(password|secret|key)[\"']?\\s*[:=]\\s*[^,\\s]+", "$1=***");
    }
}
