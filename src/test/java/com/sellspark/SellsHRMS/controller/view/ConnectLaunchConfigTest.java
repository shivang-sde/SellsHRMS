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

class ConnectLaunchConfigTest {

    private String read(String relativePath) throws IOException {
        return Files.readString(Path.of(relativePath));
    }

    @Test
    void connectLaunchScriptUsesConfiguredConnectOrigin() throws IOException {
        String script = read("src/main/resources/static/js/orgadmin/connect-launch.js");

        assertFalse(script.contains("localhost:3200"));
        assertFalse(script.contains("localhost:5190"));
        assertTrue(script.contains("dataset.connectApiBaseUrl"));
        assertTrue(script.contains("dataset.connectAppBaseUrl"));
        assertTrue(script.contains("/api/connect/exchange-handoff"));
        assertTrue(script.contains("body: JSON.stringify({ token: token })"));
        assertTrue(script.contains("/chatapp"));
    }

    @Test
    void connectLaunchPagePassesConfiguredUrlsToScript() throws IOException {
        String jsp = read("src/main/webapp/WEB-INF/views/orgadmin/connect-launch.jsp");

        assertTrue(jsp.contains("data-connect-api-base-url=\"${fn:escapeXml(connectApiBaseUrl)}\""));
        assertTrue(jsp.contains("data-connect-app-base-url=\"${fn:escapeXml(connectAppBaseUrl)}\""));
    }

    @Test
    void productionDefaultUsesPublicConnectOrigin() throws IOException {
        String config = read("src/main/resources/application.yml");

        assertTrue(config.contains("api-base-url: ${CONNECT_PUBLIC_URL:https://meet.sellspark.in}"));
        assertTrue(config.contains("app-base-url: ${CONNECT_PUBLIC_URL:https://meet.sellspark.in}"));
        assertFalse(config.contains("localhost:3200"));
        assertFalse(config.contains("localhost:5190"));
    }

    @Test
    void localProfileKeepsDevelopmentOrigins() throws IOException {
        String config = read("src/main/resources/application-local.yml");

        assertTrue(config.contains("http://localhost:3200"));
        assertTrue(config.contains("http://localhost:5190"));
    }

    @Test
    void controllerAddsConfiguredUrlsToModel() {
        OrgAdminViewController controller = new OrgAdminViewController();
        ReflectionTestUtils.setField(controller, "connectApiBaseUrl", "https://meet.sellspark.in");
        ReflectionTestUtils.setField(controller, "connectAppBaseUrl", "https://meet.sellspark.in");
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.connectLaunchPage(model);

        assertEquals("layout/main-layout", view);
        assertEquals("https://meet.sellspark.in", model.getAttribute("connectApiBaseUrl"));
        assertEquals("https://meet.sellspark.in", model.getAttribute("connectAppBaseUrl"));
    }
}
