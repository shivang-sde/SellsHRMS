package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.sellspark.SellsHRMS.entity.Department;
import com.sellspark.SellsHRMS.entity.Designation;
import com.sellspark.SellsHRMS.entity.Employee;

public final class GreetingTemplateContext {

    private GreetingTemplateContext() {
    }

    /**
     * Builds rendering values for a single recipient. The `employee` parameter is the
     * recipient of the email. For TEAM templates, pass the subject employee separately
     * via `subjectEmployee` so that `subjectEmployeeName` resolves correctly.
     */
    public static Map<String, String> forEmployee(Employee employee, Long organisationId,
            String organisationName, String organisationEmail, String timeZone, String occasionName,
            String previewEmployeeName) {
        return forEmployeeWithAudience(employee, organisationId, organisationName, organisationEmail,
                timeZone, occasionName, null, null, previewEmployeeName);
    }

    /**
     * Builds rendering values with subject/recipient distinction.
     *
     * @param employee           the recipient of this email
     * @param subjectEmployee    the employee the occasion is about (may be null for ORGANISATION)
     * @param recipientEmployee  for TEAM templates, the recipient (same as employee); may be null
     */
    public static Map<String, String> forEmployeeWithAudience(Employee employee, Long organisationId,
            String organisationName, String organisationEmail, String timeZone, String occasionName,
            Employee subjectEmployee, Employee recipientEmployee, String previewEmployeeName) {

        // Resolve recipient data (the person receiving this email)
        String recipientFirstName = "";
        String recipientLastName = "";
        String recipientCode = "";
        String recipientEmail = "";
        String recipientDepartment = "";
        String recipientDesignation = "";
        String recipientManager = "";
        String recipientJoiningDate = "";
        String recipientYearsOfService = "";

        if (employee != null) {
            requireSameOrganisation(employee.getOrganisation() == null
                            ? null : employee.getOrganisation().getId(),
                    organisationId, "recipient employee");
            recipientFirstName = clean(employee.getFirstName());
            recipientLastName = clean(employee.getLastName());
            recipientCode = clean(employee.getEmployeeCode());
            recipientEmail = clean(employee.getEmail());

            Department department = employee.getDepartment();
            if (department != null) {
                requireSameOrganisation(department.getOrganisation() == null
                                ? null : department.getOrganisation().getId(),
                        organisationId, "recipient department");
                recipientDepartment = clean(department.getName());
            }

            Designation designation = employee.getDesignation();
            if (designation != null) {
                requireSameOrganisation(designation.getOrganisation() == null
                                ? null : designation.getOrganisation().getId(),
                        organisationId, "recipient designation");
                recipientDesignation = clean(designation.getTitle());
            }

            Employee manager = employee.getReportingTo();
            if (manager != null) {
                requireSameOrganisation(manager.getOrganisation() == null
                                ? null : manager.getOrganisation().getId(),
                        organisationId, "recipient manager");
                recipientManager = fullName(manager);
            }

            LocalDate dateOfJoining = employee.getDateOfJoining();
            if (dateOfJoining != null) {
                recipientJoiningDate = dateOfJoining.toString();
                LocalDate today = LocalDate.now(zone(timeZone));
                if (!dateOfJoining.isAfter(today)) {
                    recipientYearsOfService = Integer.toString(Period.between(dateOfJoining, today).getYears());
                }
            }
        }

        String recipientName = employee == null ? "" : fullName(employee);
        if (recipientName.isEmpty()) {
            recipientName = recipientCode;
        }
        if (recipientName.isEmpty()) {
            recipientName = clean(previewEmployeeName);
        }

        // Resolve subject data (the employee celebrating the occasion)
        String subjectFirstName = "";
        String subjectLastName = "";
        String subjectCode = "";
        String subjectName = "";

        if (subjectEmployee != null) {
            requireSameOrganisation(subjectEmployee.getOrganisation() == null
                            ? null : subjectEmployee.getOrganisation().getId(),
                    organisationId, "subject employee");
            subjectFirstName = clean(subjectEmployee.getFirstName());
            subjectLastName = clean(subjectEmployee.getLastName());
            subjectCode = clean(subjectEmployee.getEmployeeCode());
        }
        subjectName = subjectEmployee == null ? "" : fullName(subjectEmployee);
        if (subjectName.isEmpty()) {
            subjectName = subjectCode;
        }

        Map<String, String> values = new LinkedHashMap<>();

        // Recipient-centric placeholders (used by both PERSONAL and TEAM templates)
        values.put("employeeName", recipientName);
        values.put("recipientEmployeeName", recipientName);
        values.put("firstName", recipientFirstName);
        values.put("lastName", recipientLastName);
        values.put("employeeCode", recipientCode);
        values.put("employeeEmail", recipientEmail);
        values.put("departmentName", recipientDepartment);
        values.put("designationName", recipientDesignation);
        values.put("managerName", recipientManager);
        values.put("joiningDate", recipientJoiningDate);
        values.put("yearsOfService", recipientYearsOfService);

        // Subject-centric placeholders (meaningful for TEAM templates)
        values.put("subjectEmployeeName", subjectName);
        values.put("subjectEmployeeFirstName", subjectFirstName);
        values.put("subjectEmployeeLastName", subjectLastName);
        values.put("subjectEmployeeCode", subjectCode);

        // Organisation and occasion
        values.put("organisationName", clean(organisationName));
        values.put("organisationEmail", clean(organisationEmail));
        values.put("occasionName", clean(occasionName));
        values.put("currentYear", Integer.toString(LocalDate.now(zone(timeZone)).getYear()));

        return Map.copyOf(values);
    }

    private static ZoneId zone(String timeZone) {
        return timeZone == null || timeZone.isBlank() ? ZoneOffset.UTC : ZoneId.of(timeZone);
    }

    private static String fullName(Employee employee) {
        String name = (clean(employee.getFirstName()) + " " + clean(employee.getLastName())).trim();
        return name.isEmpty() ? clean(employee.getEmployeeCode()) : name;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static void requireSameOrganisation(Long relatedOrganisationId, Long organisationId,
            String relationship) {
        if (!Objects.equals(relatedOrganisationId, organisationId)) {
            throw new IllegalArgumentException(
                    "Greeting recipient " + relationship + " does not belong to the occurrence organisation");
        }
    }
}
