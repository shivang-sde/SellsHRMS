package com.sellspark.SellsHRMS.dto.greetings;

public record EmployeeGreetingConfigUpdateRequest(
        String dateAccuracy,
        String verificationStatus,
        Boolean enabled) {
}
