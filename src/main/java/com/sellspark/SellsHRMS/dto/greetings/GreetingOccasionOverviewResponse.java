package com.sellspark.SellsHRMS.dto.greetings;

import java.util.List;

public record GreetingOccasionOverviewResponse(
        List<GreetingCatalogOccasionResponse> systemOccasions,
        List<GreetingOccasionResponse> organisationOccasions,
        int totalOccasions,
        int enabledOccasions,
        int customisedTemplates,
        int occasionsRequiringAttention,
        int upcomingOccasions) {
}
