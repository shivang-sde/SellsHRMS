package com.sellspark.SellsHRMS.dto.greetings;

public record GreetingBulkOccasionRow(
        Integer rowNumber,
        String occasionName,
        String occasionType,
        String dateSource,
        String date,
        String recurrence,
        String enabled,
        String status,
        String error,
        boolean valid) {
}
