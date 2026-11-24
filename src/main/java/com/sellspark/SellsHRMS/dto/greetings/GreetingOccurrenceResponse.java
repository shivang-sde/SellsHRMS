package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDateTime;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;

public record GreetingOccurrenceResponse(
        Long id,
        Long occasionId,
        String occasionName,
        Integer occurrenceYear,
        LocalDateTime scheduledLocalDateTime,
        String timezone,
        LocalDateTime scheduledAtUtc,
        GreetingOccurrenceStatus status) {

    public static GreetingOccurrenceResponse from(GreetingOccurrence occurrence) {
        return new GreetingOccurrenceResponse(
                occurrence.getId(),
                occurrence.getOccasion().getId(),
                occurrence.getOccasion().getOccasionName(),
                occurrence.getOccurrenceYear(),
                occurrence.getScheduledLocalDateTime(),
                occurrence.getTimezone(),
                occurrence.getScheduledAtUtc(),
                occurrence.getStatus());
    }
}
