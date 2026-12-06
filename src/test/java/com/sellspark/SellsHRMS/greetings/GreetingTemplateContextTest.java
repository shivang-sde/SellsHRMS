package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sellspark.SellsHRMS.entity.Department;
import com.sellspark.SellsHRMS.entity.Designation;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateContext;

class GreetingTemplateContextTest {

    @Test
    void createsEmployeeSpecificContextFromTenantScopedProfileFields() {
        Organisation organisation = Organisation.builder()
                .id(10L)
                .name("Northwind")
                .contactEmail("hr@northwind.test")
                .timeZone("Asia/Kolkata")
                .build();
        Department department = Department.builder()
                .name("Engineering")
                .organisation(organisation)
                .build();
        Designation designation = Designation.builder()
                .title("Developer")
                .organisation(organisation)
                .build();
        Employee manager = Employee.builder()
                .organisation(organisation)
                .firstName("Riya")
                .lastName("Kapoor")
                .build();
        LocalDate joiningDate = LocalDate.now(ZoneId.of("Asia/Kolkata")).minusYears(4).minusMonths(2);
        Employee employee = Employee.builder()
                .organisation(organisation)
                .department(department)
                .designation(designation)
                .reportingTo(manager)
                .employeeCode("N-21")
                .firstName("Aarav")
                .lastName("Mehta")
                .email("aarav@northwind.test")
                .dateOfJoining(joiningDate)
                .build();

        Map<String, String> context = GreetingTemplateContext.forEmployee(
                employee, 10L, "Northwind", "hr@northwind.test", "Asia/Kolkata", "Diwali", null);

        assertEquals("Aarav Mehta", context.get("employeeName"));
        assertEquals("Aarav Mehta", context.get("recipientEmployeeName"));
        assertEquals("Aarav", context.get("firstName"));
        assertEquals("Mehta", context.get("lastName"));
        assertEquals("N-21", context.get("employeeCode"));
        assertEquals("aarav@northwind.test", context.get("employeeEmail"));
        assertEquals("Engineering", context.get("departmentName"));
        assertEquals("Developer", context.get("designationName"));
        assertEquals("Riya Kapoor", context.get("managerName"));
        assertEquals(joiningDate.toString(), context.get("joiningDate"));
        assertEquals(Integer.toString(Period.between(joiningDate, LocalDate.now(ZoneId.of("Asia/Kolkata"))).getYears()),
                context.get("yearsOfService"));
        assertEquals("Northwind", context.get("organisationName"));
        assertEquals("hr@northwind.test", context.get("organisationEmail"));
        assertEquals("Diwali", context.get("occasionName"));
        assertEquals(Integer.toString(LocalDate.now(ZoneId.of("Asia/Kolkata")).getYear()),
                context.get("currentYear"));
    }

    @Test
    void rejectsRelatedEmployeeDataFromAnotherOrganisation() {
        Employee employee = Employee.builder()
                .organisation(Organisation.builder().id(10L).build())
                .department(Department.builder()
                        .name("Other tenant department")
                        .organisation(Organisation.builder().id(11L).build())
                        .build())
                .build();

        assertThrows(IllegalArgumentException.class, () -> GreetingTemplateContext.forEmployee(
                employee, 10L, "Northwind", "", "UTC", "Diwali", null));
    }

    @Test
    void previewWithoutAnActiveEmployeeUsesOnlyTheExplicitFallbackName() {
        Map<String, String> context = GreetingTemplateContext.forEmployee(
                null, 10L, "Northwind", "hr@northwind.test", "UTC", "Diwali", "Sample Person");

        assertEquals("Sample Person", context.get("employeeName"));
        assertEquals("", context.get("employeeEmail"));
        assertEquals("", context.get("departmentName"));
        assertEquals("Northwind", context.get("organisationName"));
    }
}
