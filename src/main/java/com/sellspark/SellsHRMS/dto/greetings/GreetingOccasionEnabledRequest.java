package com.sellspark.SellsHRMS.dto.greetings;

import jakarta.validation.constraints.NotNull;

public record GreetingOccasionEnabledRequest(@NotNull Boolean enabled) {
}
