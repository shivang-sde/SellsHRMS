package com.sellspark.SellsHRMS.controller.view;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class SidebarNavigationConfigTest {

    private String read(String relativePath) throws IOException {
        return Files.readString(Path.of(relativePath));
    }

    private String roleBlock(String sidebar, String label, String nextLabel) {
        int start = sidebar.indexOf(label);
        assertTrue(start >= 0, "missing role block " + label);
        int end = sidebar.indexOf(nextLabel, start);
        assertTrue(end > start, "missing next role block " + nextLabel);
        return sidebar.substring(start, end);
    }

    @Test
    void sidebarHasNoRemoteDeskEntries() throws IOException {
        String sidebar = read("src/main/webapp/WEB-INF/views/layout/sidebar.jsp");

        assertFalse(sidebar.contains("Remote Desk"));
        assertFalse(sidebar.contains("/org/remote"));
    }

    @Test
    void orgAdminSidebarKeepsConnectMeetAndNavigation() throws IOException {
        String sidebar = read("src/main/webapp/WEB-INF/views/layout/sidebar.jsp");
        String orgAdmin = roleBlock(sidebar,
                "<!-- ================= ORG ADMIN ================= -->",
                "<!-- ================= EMPLOYEE ================= -->");

        assertFalse(orgAdmin.contains("Remote Desk"));
        assertFalse(orgAdmin.contains("/org/remote"));
        assertTrue(orgAdmin.contains("/org/connect-launch"));
        assertTrue(orgAdmin.contains("/org/meet"));
        assertTrue(orgAdmin.contains("/org/dashboard"));
        assertTrue(orgAdmin.contains("/org/employees"));
        assertTrue(orgAdmin.contains("/payroll/payruns"));
    }

    @Test
    void employeeSidebarKeepsConnectMeetAndNavigation() throws IOException {
        String sidebar = read("src/main/webapp/WEB-INF/views/layout/sidebar.jsp");
        String employee = roleBlock(sidebar,
                "<!-- ================= EMPLOYEE ================= -->",
                "</nav>");

        assertFalse(employee.contains("Remote Desk"));
        assertFalse(employee.contains("/org/remote"));
        assertTrue(employee.contains("/org/connect-launch"));
        assertTrue(employee.contains("/org/meet"));
        assertTrue(employee.contains("/employee/dashboard"));
        assertTrue(employee.contains("/employee/attendance"));
        assertTrue(employee.contains("/employee/leave"));
    }

    @Test
    void remoteDeskRoutesViewsAndApisRemain() throws IOException {
        String controller = read(
                "src/main/java/com/sellspark/SellsHRMS/controller/view/OrgAdminViewController.java");
        String api = read(
                "src/main/java/com/sellspark/SellsHRMS/controller/api/connect/ConnectRemoteController.java");

        assertTrue(controller.contains("@GetMapping(\"/remote\")"));
        assertTrue(controller.contains("@GetMapping(\"/remote/{ref}\")"));
        assertTrue(controller.contains("@GetMapping(\"/remote/{ref}/consent\")"));
        assertTrue(api.contains("@RequestMapping(\"/api/hrms/remote\")"));
        assertTrue(api.contains("@PostMapping(\"/sessions\")"));
        assertTrue(api.contains("@GetMapping(\"/sessions\")"));
        assertTrue(api.contains("/sessions/{ref}/consent"));
        assertTrue(Files.exists(Path.of("src/main/webapp/WEB-INF/views/orgadmin/remote-desk.jsp")));
        assertTrue(Files.exists(Path.of("src/main/webapp/WEB-INF/views/orgadmin/remote-session.jsp")));
        assertTrue(Files.exists(Path.of("src/main/webapp/WEB-INF/views/orgadmin/remote-consent.jsp")));
    }
}
