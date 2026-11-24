package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDate;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;

public record GreetingOccasionResponse(
        Long id,
        String occasionKey,
        String occasionName,
        String description,
        boolean systemProvided,
        boolean enabled,
        GreetingRecurrenceType recurrenceType,
        LocalDate fixedDate,
        Integer annualMonth,
        Integer annualDay,
        String timezone,
        String templateMode) {

    public static GreetingOccasionResponse from(GreetingOccasion occasion, String templateMode) {
        return new GreetingOccasionResponse(
                occasion.getId(),
                occasion.getOccasionKey(),
                occasion.getOccasionName(),
                occasion.getDescription(),
                occasion.getSystemCatalog() != null,
                Boolean.TRUE.equals(occasion.getEnabled()),
                occasion.getRecurrenceType(),
                occasion.getFixedDate(),
                occasion.getAnnualMonth(),
                occasion.getAnnualDay(),
                occasion.getTimezone(),
                templateMode);
    }
}
