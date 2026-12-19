package com.sellspark.SellsHRMS.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Server-side client configuration for the Connect Remote Desk service API
 * (Phase 5.6). Mirrors {@link ConnectMeetProperties}; the credential is read
 * from the environment only and is never exposed to the browser.
 * Relaxed binding: {@code CONNECT_REMOTE_ENABLED}, {@code CONNECT_REMOTE_BASE_URL},
 * {@code CONNECT_REMOTE_CREDENTIAL}, timeouts.
 */
@ConfigurationProperties(prefix = "connect.remote")
public class ConnectRemoteProperties {

    private boolean enabled;
    private String baseUrl = "https://meet.sellspark.in";
    private String credential;
    private long connectTimeoutMs = 5000;
    private long readTimeoutMs = 15000;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getCredential() { return credential; }
    public void setCredential(String credential) { this.credential = credential; }
    public long getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(long connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }
    public long getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(long readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }

    public boolean configured() {
        return enabled && baseUrl != null && !baseUrl.isBlank()
                && credential != null && !credential.isBlank();
    }
}
