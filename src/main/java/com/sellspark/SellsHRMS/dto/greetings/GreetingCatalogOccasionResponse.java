package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDate;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;

public record GreetingCatalogOccasionResponse(
        Long id,
        String occasionKey,
        String occasionName,
        String description,
        GreetingRecurrenceType recurrenceType,
        LocalDate fixedDate,
        Integer annualMonth,
        Integer annualDay,
        boolean addedToOrganisation) {

    public static GreetingCatalogOccasionResponse from(
            GreetingOccasionCatalog catalog, boolean addedToOrganisation) {
        return new GreetingCatalogOccasionResponse(
                catalog.getId(),
                catalog.getOccasionKey(),
                catalog.getOccasionName(),
                catalog.getDescription(),
                catalog.getDefaultRecurrenceType(),
                catalog.getDefaultFixedDate(),
                catalog.getDefaultAnnualMonth(),
                catalog.getDefaultAnnualDay(),
                addedToOrganisation);
    }
}
