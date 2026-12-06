package com.sellspark.SellsHRMS.service.greetings;

import java.util.Set;

public final class GreetingTemplateContract {

    public static final String PLACEHOLDER_SYNTAX = "{{placeholderName}}";
    public static final Set<String> SUPPORTED_PLACEHOLDERS = Set.of(
            "employeeName",
            "recipientEmployeeName",
            "firstName",
            "lastName",
            "employeeCode",
            "employeeEmail",
            "departmentName",
            "designationName",
            "managerName",
            "joiningDate",
            "yearsOfService",
            "subjectEmployeeName",
            "subjectEmployeeFirstName",
            "subjectEmployeeLastName",
            "subjectEmployeeCode",
            "occasionName",
            "organisationName",
            "organisationEmail",
            "currentYear");

    private GreetingTemplateContract() {
    }
}
