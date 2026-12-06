package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GreetingTemplateOverrideRequest(
        @NotNull GreetingTemplateAudience audience,
        @NotNull GreetingTemplateMode templateMode,
        Long defaultTemplateId,
        @Size(max = 500) String customSubject,
        @Size(max = 1_000_000) String customHtmlBody) {
}
