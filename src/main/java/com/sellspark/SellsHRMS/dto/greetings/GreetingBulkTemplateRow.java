package com.sellspark.SellsHRMS.dto.greetings;

public record GreetingBulkTemplateRow(
        Integer rowNumber,
        String occasionKey,
        String audience,
        String subject,
        String htmlFile,
        String status,
        String error) {
}
