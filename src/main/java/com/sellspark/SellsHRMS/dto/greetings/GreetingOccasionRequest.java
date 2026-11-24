package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDate;

import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GreetingOccasionRequest(
        Long systemCatalogId,
        String occasionKey,
        @Size(max = 120) String occasionName,
        @Size(max = 500) String description,
        @NotNull GreetingRecurrenceType recurrenceType,
        LocalDate fixedDate,
        Integer annualMonth,
        Integer annualDay,
        @Size(max = 64) String timezone) {
}
