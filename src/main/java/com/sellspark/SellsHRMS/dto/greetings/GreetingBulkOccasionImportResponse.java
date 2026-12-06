package com.sellspark.SellsHRMS.dto.greetings;

import java.util.List;

public record GreetingBulkOccasionImportResponse(
        int totalRows,
        int validRows,
        int invalidRows,
        int createdCount,
        int skippedCount,
        int failedCount,
        List<GreetingBulkOccasionRow> results,
        String errorReportUrl) {
}
