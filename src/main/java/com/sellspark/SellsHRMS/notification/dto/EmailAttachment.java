package com.sellspark.SellsHRMS.notification.dto;

/**
 * Additive, optional email part used by greeting deliveries for inline images (CID)
 * and downloadable attachments. Existing notification flows leave this null.
 */
public record EmailAttachment(
        String filename,
        String contentType,
        byte[] content,
        boolean inline,
        String contentId) {
}
