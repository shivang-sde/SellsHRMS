package com.sellspark.SellsHRMS.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Server-side client configuration for the Connect Meet service API (Phase 5.5).
 *
 * <p>Relaxed binding: {@code CONNECT_MEET_ENABLED},
 * {@code CONNECT_MEET_BASE_URL}, {@code CONNECT_MEET_CREDENTIAL},
 * {@code CONNECT_MEET_CONNECT_TIMEOUT_MS}, {@code CONNECT_MEET_READ_TIMEOUT_MS}.
 * The credential is read from the environment only and is never exposed to the
 * browser or written to a log.
 */
@ConfigurationProperties(prefix = "connect.meet")
public class ConnectMeetProperties {

    private boolean enabled;
    private String baseUrl = "https://meet.sellspark.in";
    private String credential;
    private long connectTimeoutMs = 5000;
    private long readTimeoutMs = 15000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getCredential() {
        return credential;
    }

    public void setCredential(String credential) {
        this.credential = credential;
    }

    public long getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(long connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public long getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(long readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public boolean configured() {
        return enabled && baseUrl != null && !baseUrl.isBlank()
                && credential != null && !credential.isBlank();
    }
}
