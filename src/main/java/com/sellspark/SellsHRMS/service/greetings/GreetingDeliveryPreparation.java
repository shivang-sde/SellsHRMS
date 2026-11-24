package com.sellspark.SellsHRMS.service.greetings;

import java.util.List;

public record GreetingDeliveryPreparation(
        GreetingRecipientResolution recipients,
        int createdCount,
        int existingCount,
        int skippedCreatedCount,
        int skippedExistingCount,
        List<RenderedGreeting> renderedGreetings) {

    public record RenderedGreeting(Long employeeId, String subject, String htmlBody) {
    }
}
