package com.sellspark.SellsHRMS.dashboard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class DashboardStaticSafetyTest {

    private String read(String relativePath) throws IOException {
        return Files.readString(Path.of(relativePath));
    }

    @Test
    void dashboardScriptUsesSessionEndpointAndSafeDomRendering() throws IOException {
        String script = read("src/main/resources/static/js/dashboard-sections.js");

        assertTrue(script.contains("/api/dashboard/me"));
        assertFalse(script.contains("/api/dashboard/org/"));
        assertFalse(script.contains("reminders/upcoming"));
        assertFalse(script.contains("innerHTML"));
        assertFalse(script.contains("${"));
    }

    @Test
    void dashboardFragmentDoesNotLoadJqueryTwice() throws IOException {
        String fragment = read("src/main/webapp/WEB-INF/views/organisation/dashboard-sections.jsp");

        assertFalse(fragment.contains("code.jquery.com"));
        assertTrue(fragment.contains("/js/dashboard-sections.js"));
    }

    @Test
    void employeeDashboardDoesNotLoadDeadPageScript() throws IOException {
        String controller = read(
                "src/main/java/com/sellspark/SellsHRMS/controller/view/EmployeeViewController.java");

        assertFalse(controller.contains("employee/employee-dashboard"));
    }

    @Test
    void employeeDashboardEscapesSessionName() throws IOException {
        String jsp = read("src/main/webapp/WEB-INF/views/employee/dashboard.jsp");

        assertTrue(jsp.contains("fn:escapeXml(sessionScope.USER_NAME)"));
    }

    @Test
    void employeeDashboardUsesSelfScopedCompositionAndSafeDom() throws IOException {
        String script = read("src/main/resources/static/js/employee/employee-dashboard.js");

        assertTrue(script.contains("/api/dashboard/me"));
        assertFalse(script.contains("/api/dashboard/org/"));
        assertFalse(script.contains("EMPLOYEE_ID"));
        assertFalse(script.contains("employeeId"));
        assertFalse(script.contains("innerHTML"));
        assertFalse(script.contains("${"));
    }

    @Test
    void employeeDashboardLoadsOneControllerAndReusesEmployeeRoutes() throws IOException {
        String jsp = read("src/main/webapp/WEB-INF/views/employee/dashboard.jsp");
        String hero = read("src/main/webapp/WEB-INF/views/employee/punch-in-out-section.jsp");
        String script = read("src/main/resources/static/js/employee/employee-dashboard.js");

        assertTrue(jsp.contains("/js/employee/employee-dashboard.js"));
        assertTrue(jsp.contains("punch-in-out-section.jsp"));
        assertTrue(hero.contains("/js/employee/punch-in-out-section.js"));
        assertFalse(jsp.contains("organisation/dashboard-sections.jsp"));
        assertFalse(jsp.contains("dashboard-sections.js"));
        assertFalse(jsp.contains("/org/"));
        assertTrue(jsp.contains("/employee/attendance"));
        assertTrue(jsp.contains("/employee/leave"));
        assertTrue(jsp.contains("/employee/salaries"));
        assertTrue(jsp.contains("/work/tasks"));
        assertTrue(jsp.contains("/employee/announcements"));
        assertTrue(jsp.contains("/employee/events"));
        assertTrue(jsp.contains("/employee/profile"));
        assertTrue(script.contains("/api/dashboard/me"));
    }

    @Test
    void attendanceUsesOneSelfScopedStateControllerAndNoBrowserIdentity() throws IOException {
        String script = read("src/main/resources/static/js/employee/punch-in-out-section.js");
        String attendancePage = read("src/main/java/com/sellspark/SellsHRMS/controller/view/EmployeeAttendanceViewController.java");

        assertTrue(script.contains("/api/attendance/my/state"));
        assertTrue(script.contains("/api/attendance/my/history"));
        assertFalse(script.contains("/api/attendance/today/${employeeId}"));
        assertFalse(script.contains("EMPLOYEE_ID"));
        assertFalse(script.contains("punchId"));
        assertTrue(script.contains("/api/attendance/punch-in"));
        assertTrue(script.contains("/api/attendance/punch-out"));
        assertFalse(attendancePage.contains("pageScript"));
    }
}
