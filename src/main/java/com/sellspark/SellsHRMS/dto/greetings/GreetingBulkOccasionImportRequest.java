package com.sellspark.SellsHRMS.dto.greetings;

import java.util.List;

public record GreetingBulkOccasionImportRequest(
        List<String[]> rows,
        boolean dryRun) {
}
