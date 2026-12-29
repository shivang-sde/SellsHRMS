package com.sellspark.SellsHRMS.controller.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;

class MeetLaunchConfigTest {

    private String read(String relativePath) throws IOException {
        return Files.readString(Path.of(relativePath));
    }

    @Test
    void meetScriptLaunchesConnectMeetThroughHandoff() throws IOException {
        String script = read("src/main/resources/static/js/orgadmin/meet.js");

        assertFalse(script.contains("localhost:3200"));
        assertFalse(script.contains("localhost:5190"));
        assertTrue(script.contains("dataset.connectApiBaseUrl"));
        assertTrue(script.contains("dataset.connectAppBaseUrl"));
        assertTrue(script.contains("window.open('about:blank', '_blank')"));
        assertTrue(script.contains("/api/hrms/connect-handoff"));
        assertTrue(script.contains("/api/connect/exchange-handoff"));
        assertTrue(script.contains("body: JSON.stringify({ token: token })"));
        assertTrue(script.contains("CONNECT_APP_BASE + '/meet/' + encodeURIComponent(meetingCode)"));
        assertTrue(script.contains("newTab.location.href = meetingUrl"));
        assertFalse(script.contains("/org/meet/"));
        assertFalse(script.contains("?token"));
        assertFalse(script.contains("?handoffToken"));
        assertTrue(script.contains("data-meeting-code"));
        assertTrue(script.contains("Join unavailable"));
    }

    @Test
    void joinActionDoesNotCreateReplacementMeeting() throws IOException {
        String script = read("src/main/resources/static/js/orgadmin/meet.js");
        int start = script.indexOf("function joinMeeting");
        int end = script.indexOf("function isSelected");
        assertTrue(start >= 0 && end > start);
        String joinBlock = script.substring(start, end);

        assertFalse(joinBlock.contains("/api/hrms/meet"));
        assertTrue(joinBlock.contains("/api/hrms/connect-handoff"));
        assertTrue(joinBlock.contains("/api/connect/exchange-handoff"));
    }

    @Test
    void meetPagePassesConfiguredUrlsToScript() throws IOException {
        String jsp = read("src/main/webapp/WEB-INF/views/orgadmin/meet.jsp");

        assertTrue(jsp.contains("id=\"meetPage\""));
        assertTrue(jsp.contains("data-connect-api-base-url=\"${fn:escapeXml(connectApiBaseUrl)}\""));
        assertTrue(jsp.contains("data-connect-app-base-url=\"${fn:escapeXml(connectAppBaseUrl)}\""));
    }

    @Test
    void controllerAddsConfiguredUrlsToMeetModel() {
        OrgAdminViewController controller = new OrgAdminViewController();
        ReflectionTestUtils.setField(controller, "connectApiBaseUrl", "https://meet.sellspark.in");
        ReflectionTestUtils.setField(controller, "connectAppBaseUrl", "https://meet.sellspark.in");
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.meetLandingPage(model);

        assertEquals("layout/main-layout", view);
        assertEquals("orgadmin/meet", model.getAttribute("contentPage"));
        assertEquals("orgadmin/meet", model.getAttribute("pageScript"));
        assertEquals("https://meet.sellspark.in", model.getAttribute("connectApiBaseUrl"));
        assertEquals("https://meet.sellspark.in", model.getAttribute("connectAppBaseUrl"));
    }
}
