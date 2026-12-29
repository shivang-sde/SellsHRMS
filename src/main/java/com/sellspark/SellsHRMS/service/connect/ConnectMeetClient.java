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

/**
 * Thin server-side client for the Connect service meeting API (Phase 5.5).
 * The service credential travels only in the request header from HRMS to
 * Connect; it is never returned to the browser and never logged. Errors are
 * mapped to a safe, code-only form: Connect's own error codes are preserved
 * (they contain no secrets), but response bodies are never echoed.
 */
@Component
public class ConnectMeetClient {

    private static final Logger log = LoggerFactory.getLogger(ConnectMeetClient.class);

    /** A Connect call failure carrying only a safe code and HTTP status. */
    public static class ConnectMeetException extends RuntimeException {
        private final String code;
        private final int status;

        public ConnectMeetException(String code, int status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String getCode() {
            return code;
        }

        public int getStatus() {
            return status;
        }
    }

    private final ConnectMeetProperties properties;
    private final ObjectMapper objectMapper;
    private RestClient restClient;

    public ConnectMeetClient(ConnectMeetProperties properties, ObjectMapper objectMapper) {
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

    public Map<String, Object> createMeeting(String sourceTenantId, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", "/api/service/v1/meetings", body);
    }

    public Map<String, Object> searchEmployees(String sourceTenantId, String query) {
        String path = "/api/service/v1/remote/eligible";
        if (query != null && !query.isBlank()) {
            path += "?query=" + java.net.URLEncoder.encode(query.trim(), java.nio.charset.StandardCharsets.UTF_8);
        }
        return exchange(sourceTenantId, "GET", path, null);
    }

    public Map<String, Object> inviteParticipant(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", "/api/service/v1/meetings/{ref}/invitations", body, ref);
    }

    public Map<String, Object> getMeeting(String sourceTenantId, String ref) {
        return exchange(sourceTenantId, "GET", "/api/service/v1/meetings/{ref}", null, ref);
    }

    public Map<String, Object> listMeetings(String sourceTenantId, String sourceUserId, String status) {
        StringBuilder path = new StringBuilder("/api/service/v1/meetings?sourceUserId={sourceUserId}");
        if (status != null && !status.isBlank()) {
            path.append("&status={status}");
            return exchange(sourceTenantId, "GET", path.toString(), null, sourceUserId, status);
        }
        return exchange(sourceTenantId, "GET", path.toString(), null, sourceUserId);
    }

    public Map<String, Object> cancelMeeting(String sourceTenantId, String ref, String sourceUserId) {
        return exchange(sourceTenantId, "POST", "/api/service/v1/meetings/{ref}/cancel", Map.of("sourceUserId", sourceUserId), ref);
    }

    public Map<String, Object> endMeeting(String sourceTenantId, String ref, String sourceUserId) {
        return exchange(sourceTenantId, "POST", "/api/service/v1/meetings/{ref}/end", Map.of("sourceUserId", sourceUserId), ref);
    }

    public Map<String, Object> joinToken(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", "/api/service/v1/meetings/{ref}/join-token", body, ref);
    }

    private Map<String, Object> exchange(String sourceTenantId, String method, String path, Map<String, Object> body, Object... vars) {
        String tenant = sourceTenantId == null ? "" : sourceTenantId.trim();
        if (tenant.isEmpty()) {
            throw new ConnectMeetException("SOURCE_TENANT_REQUIRED", 500);
        }
        try {
            RestClient.RequestHeadersSpec<?> spec = switch (method) {
                case "GET" -> client().get().uri(path, vars);
                case "POST" -> client().post().uri(path, vars).contentType(MediaType.APPLICATION_JSON).body(body);
                default -> throw new IllegalStateException("unsupported method");
            };
            String json = spec.header("X-Connect-Source-Tenant", tenant).retrieve().body(String.class);
            if (json == null || json.isBlank()) {
                return Map.of();
            }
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
            log.warn("connect-meet call failed method={} status={} code={}", method, status.value(), code);
            throw new ConnectMeetException(code, status.value());
        } catch (ConnectMeetException ex) {
            throw ex;
        } catch (Exception ex) {
            // Transport failures (timeout, connection refused) collapse to one
            // safe code; the cause is not logged because it may quote the URL
            // or headers.
            log.warn("connect-meet call unavailable method={} errorType={}", method, ex.getClass().getSimpleName());
            throw new ConnectMeetException("CONNECT_UNAVAILABLE", 503);
        }
    }

    private String parseCode(String body) {
        if (body == null || body.isBlank()) {
            return "CONNECT_ERROR";
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {});
            Object code = parsed.get("code");
            if (code != null && !String.valueOf(code).isBlank()) {
                return String.valueOf(code);
            }
        } catch (Exception ignored) {
            // fall through to the generic code
        }
        return "CONNECT_ERROR";
    }
}
