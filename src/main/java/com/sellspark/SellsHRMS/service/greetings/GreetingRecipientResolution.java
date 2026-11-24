package com.sellspark.SellsHRMS.service.greetings;

import java.util.List;

public record GreetingRecipientResolution(
        Long occurrenceId,
        Long organisationId,
        int eligibleCount,
        int validCount,
        int missingEmailCount,
        int invalidEmailCount,
        List<Recipient> recipients,
        List<SkippedRecipient> skipped) {

    public record Recipient(Long employeeId, String employeeName, String email) {
    }

    public record SkippedRecipient(Long employeeId, String employeeName, SkipReason reason) {
    }

    public enum SkipReason {
        MISSING_EMAIL,
        INVALID_EMAIL
    }
}
