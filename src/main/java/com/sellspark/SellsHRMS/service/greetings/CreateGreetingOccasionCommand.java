package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalDate;

import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;

public record CreateGreetingOccasionCommand(
        Long systemCatalogId,
        String occasionKey,
        String occasionName,
        String description,
        GreetingRecurrenceType recurrenceType,
        LocalDate fixedDate,
        Integer annualMonth,
        Integer annualDay,
        String timezone) {
}
