package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GreetingOccurrenceRequest(
        @NotNull LocalDateTime scheduledLocalDateTime,
        @Size(max = 64) String timezone) {
}
