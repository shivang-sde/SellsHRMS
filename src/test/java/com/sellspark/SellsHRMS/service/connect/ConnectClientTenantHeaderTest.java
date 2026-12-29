package com.sellspark.SellsHRMS.service.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.config.ConnectMeetProperties;
import com.sellspark.SellsHRMS.config.ConnectRemoteProperties;
import com.sun.net.httpserver.HttpServer;

/**
 * Phase 1 client contract: every Connect service request carries the trusted
 * X-Connect-Source-Tenant header from the caller, plus the unchanged
 * X-Connect-Service-Credential header. A blank tenant is refused before any
 * network call is made.
 */
class ConnectClientTenantHeaderTest {

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> tenantHeader = new AtomicReference<>();
    private final AtomicReference<String> credentialHeader = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            tenantHeader.set(exchange.getRequestHeaders().getFirst("X-Connect-Source-Tenant"));
            credentialHeader.set(exchange.getRequestHeaders().getFirst("X-Connect-Service-Credential"));
            byte[] body = "{\"success\":true,\"data\":{\"ok\":true}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private ConnectMeetClient meetClient() {
        ConnectMeetProperties p = new ConnectMeetProperties();
        p.setEnabled(true);
        p.setBaseUrl(baseUrl);
        p.setCredential("sck_hrms_meet.credential-unchanged");
        return new ConnectMeetClient(p, new ObjectMapper());
    }

    private ConnectRemoteClient remoteClient() {
        ConnectRemoteProperties p = new ConnectRemoteProperties();
        p.setEnabled(true);
        p.setBaseUrl(baseUrl);
        p.setCredential("sck_hrms_remote.credential-unchanged");
        return new ConnectRemoteClient(p, new ObjectMapper());
    }

    @Test
    void meetClientSendsTenantAndCredentialHeaders() {
        meetClient().listMeetings("42", "7", null);

        assertThat(calls.get()).isEqualTo(1);
        assertThat(tenantHeader.get()).isEqualTo("42");
        assertThat(credentialHeader.get()).isEqualTo("sck_hrms_meet.credential-unchanged");
    }

    @Test
    void meetClientRefusesBlankTenantBeforeSending() {
        assertThatThrownBy(() -> meetClient().joinToken("  ", "HRMS-MEET-x", java.util.Map.of()))
                .isInstanceOfSatisfying(ConnectMeetClient.ConnectMeetException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("SOURCE_TENANT_REQUIRED");
                    assertThat(ex.getStatus()).isEqualTo(500);
                });
        assertThat(calls.get()).isZero();
    }

    @Test
    void remoteClientSendsTenantAndCredentialHeaders() {
        remoteClient().eligible("43");

        assertThat(calls.get()).isEqualTo(1);
        assertThat(tenantHeader.get()).isEqualTo("43");
        assertThat(credentialHeader.get()).isEqualTo("sck_hrms_remote.credential-unchanged");
    }

    @Test
    void remoteClientRefusesBlankTenantBeforeSending() {
        assertThatThrownBy(() -> remoteClient().listMine(null, "7"))
                .isInstanceOfSatisfying(ConnectRemoteClient.ConnectRemoteException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("SOURCE_TENANT_REQUIRED");
                    assertThat(ex.getStatus()).isEqualTo(500);
                });
        assertThat(calls.get()).isZero();
    }
}
