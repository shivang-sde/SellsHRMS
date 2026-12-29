package com.sellspark.SellsHRMS.service.connect;

import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.config.ConnectMeetProperties;

@Component
public class ConnectDesktopClient {

    private static final Logger log = LoggerFactory.getLogger(ConnectDesktopClient.class);

    public static class ConnectDesktopException extends RuntimeException {
        private final String code;
        private final int status;

        public ConnectDesktopException(String code, int status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String getCode() { return code; }
        public int getStatus() { return status; }
    }

    private final ConnectMeetProperties properties;
    private final ObjectMapper objectMapper;
    private RestClient restClient;

    public ConnectDesktopClient(ConnectMeetProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean configured() {
        return properties.configured();
    }

    private RestClient client() {
        if (restClient == null) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofMillis(Math.max(100, properties.getConnectTimeoutMs())));
            factory.setReadTimeout(Duration.ofMillis(Math.max(100, properties.getReadTimeoutMs())));
            restClient = RestClient.builder()
                    .baseUrl(properties.getBaseUrl().replaceAll("/+$", ""))
                    .requestFactory(factory)
                    .defaultHeader("X-Connect-Service-Credential", properties.getCredential())
                    .build();
        }
        return restClient;
    }

    private Map<String, Object> exchange(String method, String path, Map<String, Object> body, String sourceTenantId) {
        try {
            RestClient.RequestHeadersSpec<?> spec = switch (method) {
                case "GET" -> client().get().uri(path);
                case "POST" -> client().post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body);
                default -> throw new IllegalStateException("unsupported method");
            };
            org.springframework.web.client.RestClient.RequestHeadersSpec<?> s = spec;
            if (sourceTenantId != null && !sourceTenantId.isBlank()) {
                s = s.header("X-Connect-Source-Tenant", sourceTenantId.trim());
            }
            String json = s.retrieve().body(String.class);
            if (json == null || json.isBlank()) return Map.of();
            Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            Object data = parsed.get("data");
            if (data instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) map;
                return typed;
            }
            return parsed;
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            String code = parseCode(ex.getResponseBodyAsString());
            log.warn("connect-desktop call failed method={} status={} code={}", method, status.value(), code);
            throw new ConnectDesktopException(code, status.value());
        } catch (ConnectDesktopException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("connect-desktop call unavailable method={} errorType={}", method, ex.getClass().getSimpleName());
            throw new ConnectDesktopException("CONNECT_UNAVAILABLE", 503);
        }
    }

    private String parseCode(String body) {
        if (body == null || body.isBlank()) return "CONNECT_ERROR";
        try {
            Map<String, Object> parsed = objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {});
            Object code = parsed.get("code");
            if (code != null && !String.valueOf(code).isBlank()) return String.valueOf(code);
        } catch (Exception ignored) {}
        return "CONNECT_ERROR";
    }

    public Map<String, Object> verifyAttempt(String attemptId, String state, String source) {
        return exchange("POST", "/api/connect/desktop/verify-attempt",
                Map.of("attemptId", attemptId, "state", state, "source", source), null);
    }

    public Map<String, Object> complete(String attemptId, String state, String userCode, String handoffToken) {
        return exchange("POST", "/api/connect/desktop/complete",
                Map.of("attemptId", attemptId, "state", state, "userCode", userCode, "handoffToken", handoffToken), null);
    }
}
