package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDate;

public record EmployeeGreetingOverrideRequest(
        LocalDate date,
        String reason) {
}
