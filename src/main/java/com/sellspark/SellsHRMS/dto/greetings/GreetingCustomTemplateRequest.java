package com.sellspark.SellsHRMS.dto.greetings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GreetingCustomTemplateRequest(
        @NotBlank @Size(max = 500) String subject,
        @NotBlank @Size(max = 1_000_000) String htmlBody) {
}
