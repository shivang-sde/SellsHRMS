package com.sellspark.SellsHRMS.dto.greetings;

import java.util.List;

public record GreetingBulkTemplateImportResponse(
        int totalRows,
        int createdCount,
        int skippedCount,
        int failedCount,
        boolean replacementRequired,
        String htmlPreview,
        List<GreetingBulkTemplateRow> results) {
}
