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
import com.sellspark.SellsHRMS.config.ConnectRemoteProperties;

/**
 * Thin server-side client for the Connect Remote Desk service API (Phase 5.6).
 * The service credential travels only in the request header from HRMS to
 * Connect; it is never returned to the browser and never logged. Errors map
 * to a safe code only; response bodies are never echoed.
 */
@Component
public class ConnectRemoteClient {

    private static final Logger log = LoggerFactory.getLogger(ConnectRemoteClient.class);
    private static final String BASE = "/api/service/v1/remote/sessions";

    public static class ConnectRemoteException extends RuntimeException {
        private final String code;
        private final int status;

        public ConnectRemoteException(String code, int status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String getCode() { return code; }
        public int getStatus() { return status; }
    }

    private final ConnectRemoteProperties properties;
    private final ObjectMapper objectMapper;
    private RestClient restClient;

    public ConnectRemoteClient(ConnectRemoteProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean configured() { return properties.configured(); }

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

    public Map<String, Object> eligible(String sourceTenantId) {
        return exchange(sourceTenantId, "GET", "/api/service/v1/remote/eligible", null);
    }

    public Map<String, Object> create(String sourceTenantId, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE, body);
    }

    public Map<String, Object> get(String sourceTenantId, String ref) {
        return exchange(sourceTenantId, "GET", BASE + "/{ref}", null, ref);
    }

    public Map<String, Object> listMine(String sourceTenantId, String sourceUserId) {
        return exchange(sourceTenantId, "GET", BASE + "?sourceUserId={sourceUserId}", null, sourceUserId);
    }

    public Map<String, Object> viewToken(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/view-token", body, ref);
    }

    public Map<String, Object> presenterToken(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/presenter-token", body, ref);
    }

    public Map<String, Object> consentView(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/consent/view", body, ref);
    }

    public Map<String, Object> requestControl(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/control-request", body, ref);
    }

    public Map<String, Object> consentControl(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/consent/control", body, ref);
    }

    public Map<String, Object> controlToken(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/control-token", body, ref);
    }

    public Map<String, Object> withdraw(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/withdraw-consent", body, ref);
    }

    public Map<String, Object> deviceDisconnected(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/device-disconnected", body, ref);
    }

    public Map<String, Object> end(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/end", body, ref);
    }

    public Map<String, Object> terminate(String sourceTenantId, String ref, Map<String, Object> body) {
        return exchange(sourceTenantId, "POST", BASE + "/{ref}/terminate", body, ref);
    }

    public Map<String, Object> audit(String sourceTenantId, String ref, String sourceUserId) {
        return exchange(sourceTenantId, "GET", BASE + "/{ref}/audit?sourceUserId={sourceUserId}", null, ref, sourceUserId);
    }

    private Map<String, Object> exchange(String sourceTenantId, String method, String path, Map<String, Object> body, Object... vars) {
        String tenant = sourceTenantId == null ? "" : sourceTenantId.trim();
        if (tenant.isEmpty()) {
            throw new ConnectRemoteException("SOURCE_TENANT_REQUIRED", 500);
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
            log.warn("connect-remote call failed method={} status={} code={}", method, status.value(), code);
            throw new ConnectRemoteException(code, status.value());
        } catch (ConnectRemoteException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("connect-remote call unavailable method={} errorType={}", method, ex.getClass().getSimpleName());
            throw new ConnectRemoteException("CONNECT_UNAVAILABLE", 503);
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
