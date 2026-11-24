package com.sellspark.SellsHRMS.service.greetings;

import java.util.Set;

public final class GreetingTemplateContract {

    public static final String PLACEHOLDER_SYNTAX = "{{placeholderName}}";
    public static final Set<String> SUPPORTED_PLACEHOLDERS = Set.of(
            "employeeName",
            "occasionName",
            "organisationName",
            "currentYear");

    private GreetingTemplateContract() {
    }
}
