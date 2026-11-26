package com.sellspark.SellsHRMS.service.greetings;

import java.util.Set;

public final class GreetingTemplateContract {

    public static final String PLACEHOLDER_SYNTAX = "{{placeholderName}}";
    public static final Set<String> SUPPORTED_PLACEHOLDERS = Set.of(
            "employeeName",
            "firstName",
            "lastName",
            "employeeCode",
            "employeeEmail",
            "departmentName",
            "designationName",
            "managerName",
            "joiningDate",
            "yearsOfService",
            "occasionName",
            "organisationName",
            "organisationEmail",
            "currentYear");

    private GreetingTemplateContract() {
    }
}
