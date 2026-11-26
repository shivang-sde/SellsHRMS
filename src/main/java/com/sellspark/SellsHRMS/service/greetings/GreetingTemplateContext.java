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

    public static Map<String, String> forEmployee(Employee employee, Long organisationId,
            String organisationName, String organisationEmail, String timeZone, String occasionName,
            String previewEmployeeName) {
        String firstName = "";
        String lastName = "";
        String employeeCode = "";
        String employeeEmail = "";
        String departmentName = "";
        String designationName = "";
        String managerName = "";
        String joiningDate = "";
        String yearsOfService = "";

        if (employee != null) {
            requireSameOrganisation(employee.getOrganisation() == null
                            ? null
                            : employee.getOrganisation().getId(),
                    organisationId, "employee");
            firstName = clean(employee.getFirstName());
            lastName = clean(employee.getLastName());
            employeeCode = clean(employee.getEmployeeCode());
            employeeEmail = clean(employee.getEmail());

            Department department = employee.getDepartment();
            if (department != null) {
                requireSameOrganisation(department.getOrganisation() == null
                                ? null
                                : department.getOrganisation().getId(),
                        organisationId, "department");
                departmentName = clean(department.getName());
            }

            Designation designation = employee.getDesignation();
            if (designation != null) {
                requireSameOrganisation(designation.getOrganisation() == null
                                ? null
                                : designation.getOrganisation().getId(),
                        organisationId, "designation");
                designationName = clean(designation.getTitle());
            }

            Employee manager = employee.getReportingTo();
            if (manager != null) {
                requireSameOrganisation(manager.getOrganisation() == null
                                ? null
                                : manager.getOrganisation().getId(),
                        organisationId, "manager");
                managerName = fullName(manager);
            }

            LocalDate dateOfJoining = employee.getDateOfJoining();
            if (dateOfJoining != null) {
                joiningDate = dateOfJoining.toString();
                LocalDate today = LocalDate.now(zone(timeZone));
                if (!dateOfJoining.isAfter(today)) {
                    yearsOfService = Integer.toString(Period.between(dateOfJoining, today).getYears());
                }
            }
        }

        String employeeName = employee == null ? "" : fullName(employee);
        if (employeeName.isEmpty()) {
            employeeName = employeeCode;
        }
        if (employeeName.isEmpty()) {
            employeeName = clean(previewEmployeeName);
        }

        Map<String, String> values = new LinkedHashMap<>();
        values.put("employeeName", employeeName);
        values.put("firstName", firstName);
        values.put("lastName", lastName);
        values.put("employeeCode", employeeCode);
        values.put("employeeEmail", employeeEmail);
        values.put("departmentName", departmentName);
        values.put("designationName", designationName);
        values.put("managerName", managerName);
        values.put("joiningDate", joiningDate);
        values.put("yearsOfService", yearsOfService);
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
