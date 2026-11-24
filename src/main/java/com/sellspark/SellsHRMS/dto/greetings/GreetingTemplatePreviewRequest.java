package com.sellspark.SellsHRMS.dto.greetings;

import jakarta.validation.constraints.Size;

public record GreetingTemplatePreviewRequest(
        @Size(max = 160) String employeeName,
        @Size(min = 1, max = 500) String subject,
        @Size(min = 1, max = 1_000_000) String htmlBody) {
}
