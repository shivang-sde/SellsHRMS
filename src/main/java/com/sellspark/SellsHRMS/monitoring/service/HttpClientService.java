package com.sellspark.SellsHRMS.monitoring.service;

import com.sellspark.SellsHRMS.monitoring.dto.HttpCheckResult;
import com.sellspark.SellsHRMS.monitoring.entity.MonitorUrl;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.util.Timeout;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class HttpClientService {

    private static final int DEFAULT_TIMEOUT_SECONDS = 10;

    private final ConcurrentHashMap<Integer, RestClient> clients = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, RestClient> relaxedClients = new ConcurrentHashMap<>();

    private final List<CloseableHttpClient> closeableClients = new ArrayList<>();
    private final List<PoolingHttpClientConnectionManager> connectionManagers = new ArrayList<>();

    public HttpClientService() {
    }

    private int normalizeTimeout(Integer timeout) {
        if (timeout == null || timeout <= 0) {
            return DEFAULT_TIMEOUT_SECONDS;
        }
        return timeout;
    }

    private MonitorUrl.RequestMethod normalizeMethod(MonitorUrl url) {
        if (url.getMethod() == null) {
            return MonitorUrl.RequestMethod.GET;
        }
        return url.getMethod();
    }

    private RestClient createRestClient(int timeoutSeconds, boolean relaxed) {
        org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory sslSocketFactory = null;
        if (relaxed) {
            try {
                javax.net.ssl.SSLContext sslContext = SSLContexts.custom()
                        .loadTrustMaterial(null, (chain, authType) -> true)
                        .build();
                sslSocketFactory = new org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory(
                        sslContext, NoopHostnameVerifier.INSTANCE);
            } catch (Exception e) {
                log.error("Failed to build relaxed SSL context", e);
            }
        }

        org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder cmb =
                org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder.create()
                        .setMaxConnTotal(20)
                        .setMaxConnPerRoute(5);
        if (sslSocketFactory != null) {
            cmb.setSSLSocketFactory(sslSocketFactory);
        }
        PoolingHttpClientConnectionManager cm = cmb.build();
        connectionManagers.add(cm);

        Timeout t = Timeout.ofSeconds(timeoutSeconds);
        org.apache.hc.client5.http.config.RequestConfig requestConfig = org.apache.hc.client5.http.config.RequestConfig.custom()
                .setConnectTimeout(t)
                .setConnectionRequestTimeout(t)
                .setResponseTimeout(t)
                .build();

        org.apache.hc.client5.http.impl.classic.HttpClientBuilder builder = HttpClients.custom()
                .setConnectionManager(cm)
                .setDefaultRequestConfig(requestConfig)
                .disableAutomaticRetries();

        CloseableHttpClient httpClient = builder.build();
        closeableClients.add(httpClient);

        HttpComponentsClientHttpRequestFactory factory = new HttpComponentsClientHttpRequestFactory(httpClient);
        return RestClient.builder().requestFactory(factory).build();
    }

    private MonitorUrl.TlsPolicy policy(MonitorUrl url) {
        return url.getTlsPolicy() == null ? MonitorUrl.TlsPolicy.ENFORCE : url.getTlsPolicy();
    }

    private RestClient getClient(MonitorUrl url) {
        int timeout = normalizeTimeout(url.getTimeout());
        boolean relaxed = policy(url) == MonitorUrl.TlsPolicy.IGNORE;
        Map<Integer, RestClient> cache = relaxed ? relaxedClients : clients;
        return cache.computeIfAbsent(timeout, t -> createRestClient(t, relaxed));
    }

    public HttpCheckResult checkUrl(MonitorUrl url) {
        long startTime = System.currentTimeMillis();

        // Guard method null
        MonitorUrl.RequestMethod method = normalizeMethod(url);

        try {
            RestClient restClient = getClient(url);
            HttpResponse httpResponse = executeRequest(restClient, url, method);

            long responseTime = System.currentTimeMillis() - startTime;
            int statusCodeValue = httpResponse.statusCode();

            boolean isUp = statusCodeValue >= 200 && statusCodeValue < 400;

            String error = null;
            if (!isUp && httpResponse.body() != null && !httpResponse.body().isBlank()) {
                error = "HTTP " + statusCodeValue + " \u2014 " + httpResponse.body();
            }

            return HttpCheckResult.builder()
                    .statusCode(statusCodeValue)
                    .responseTime((int) responseTime)
                    .isUp(isUp)
                    .error(error)
                    .build();

        } catch (Exception e) {
            long responseTime = System.currentTimeMillis() - startTime;

            // WARN policy: accepted expired cert
            if (policy(url) == MonitorUrl.TlsPolicy.WARN && isTlsCertFailure(e)) {
                String notAfter = extractNotAfter(e);
                String warnMsg = "WARN: certificate expired (NotAfter " + notAfter + ") \u2014 accepted by policy";
                return HttpCheckResult.failure(null, (int) responseTime, true, warnMsg);
            }

            String errorMessage = classifyError(e, url);
            log.error("HTTP check failed for URL: {} \u2014 {} (root: {})", url.getUrl(), errorMessage, rootCauseName(e), e);

            return HttpCheckResult.failure(null, (int) responseTime, false, errorMessage);
        }
    }

    private HttpResponse executeRequest(RestClient restClient, MonitorUrl url, MonitorUrl.RequestMethod method) {
        String targetUrl = url.getUrl();

        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            targetUrl = "https://" + targetUrl;
            log.debug("Added https:// prefix to URL: {}", targetUrl);
        }

        final String finalUrl = targetUrl;

        if (method == MonitorUrl.RequestMethod.POST) {
            return restClient.post().uri(finalUrl).exchange((req, res) -> {
                int code = res.getStatusCode().value();
                String body = readBody(res);
                if (body != null && body.length() > 300) {
                    body = body.substring(0, 300);
                }
                return new HttpResponse(code, body);
            });
        }
        if (method == MonitorUrl.RequestMethod.HEAD) {
            return restClient.head().uri(finalUrl).exchange((req, res) -> {
                int code = res.getStatusCode().value();
                String body = readBody(res);
                if (body != null && body.length() > 300) {
                    body = body.substring(0, 300);
                }
                return new HttpResponse(code, body);
            });
        }
        return restClient.get().uri(finalUrl).exchange((req, res) -> {
            int code = res.getStatusCode().value();
            String body = readBody(res);
            if (body != null && body.length() > 300) {
                body = body.substring(0, 300);
            }
            return new HttpResponse(code, body);
        });
    }

    private String readBody(org.springframework.http.client.ClientHttpResponse res) {
        try (InputStream is = res.getBody()) {
            if (is == null) {
                return null;
            }
            byte[] bytes = is.readAllBytes();
            return new String(bytes, StandardCharsets.UTF_8).trim();
        } catch (Exception ex) {
            return null;
        }
    }

    private record HttpResponse(int statusCode, String body) {
    }

    public String classifyError(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String rootName = root.getClass().getSimpleName();
        String msg = root.getMessage() == null ? "" : root.getMessage().toLowerCase(Locale.ROOT);

        // TCP connect timeout
        if (rootName.contains("ConnectTimeout")
                || msg.contains("connect timed out")
                || (rootName.contains("SocketTimeout") && msg.contains("connect"))) {
            return "TCP connect timeout after configured s (destination unreachable or IP blocked)";
        }
        // Read timeout
        if (rootName.contains("SocketTimeout") && !msg.contains("connect")) {
            return "Read timeout after configured s (connected, no response \u2014 backend slow or hung)";
        }
        if (rootName.contains("ConnectException") || msg.contains("connection refused")) {
            return "Connection refused (port closed or host firewall REJECT)";
        }
        if (rootName.contains("UnknownHost")
                || msg.contains("name or service not known")
                || msg.contains("nodename nor servname")) {
            return "DNS lookup failed - Unknown host";
        }
        if (rootName.contains("SSLHandshake")
                || rootName.contains("SSLException")
                || msg.contains("certificate")
                || msg.contains("pkix")) {
            // keep original SSL message
            String base = (root.getMessage() == null ? rootName : root.getMessage());
            if (rootName.toLowerCase(Locale.ROOT).contains("certificateexpired") || msg.contains("notafter")) {
                return "TLS handshake failed: " + base; // contains NotAfter if present
            }
            return "TLS handshake failed: " + base;
        }
        if (rootName.contains("SocketException")
                && (msg.contains("reset") || msg.contains("broken pipe"))) {
            return "Connection reset by peer";
        }
        if (rootName.contains("ProtocolException") || msg.contains("invalid http")) {
            return "Invalid HTTP response: " + (root.getMessage() == null ? rootName : root.getMessage());
        }
        return (root.getMessage() == null ? rootName : root.getMessage())
                + " [" + rootName + "]";
    }

    // Overload with url for timeout-aware messages
    public String classifyError(Throwable e, MonitorUrl url) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String rootName = root.getClass().getSimpleName();
        String msg = root.getMessage() == null ? "" : root.getMessage().toLowerCase(Locale.ROOT);
        int timeout = normalizeTimeout(url == null ? null : url.getTimeout());

        if (rootName.contains("ConnectTimeout")
                || msg.contains("connect timed out")
                || (rootName.contains("SocketTimeout") && msg.contains("connect"))) {
            return "TCP connect timeout after " + timeout
                    + "s (destination unreachable or IP blocked)";
        }
        if (rootName.contains("SocketTimeout") && !msg.contains("connect")) {
            return "Read timeout after " + timeout
                    + "s (connected, no response \u2014 backend slow or hung)";
        }
        if (rootName.contains("ConnectException") || msg.contains("connection refused")) {
            return "Connection refused (port closed or host firewall REJECT)";
        }
        if (rootName.contains("UnknownHost")
                || msg.contains("name or service not known")
                || msg.contains("nodename nor servname")) {
            return "DNS lookup failed - Unknown host";
        }
        if (rootName.contains("SSLHandshake")
                || rootName.contains("SSLException")
                || msg.contains("certificate")
                || msg.contains("pkix")) {
            return "TLS handshake failed: " + (root.getMessage() == null ? rootName : root.getMessage());
        }
        if (rootName.contains("SocketException")
                && (msg.contains("reset") || msg.contains("broken pipe"))) {
            return "Connection reset by peer";
        }
        if (rootName.contains("ProtocolException") || msg.contains("invalid http")) {
            return "Invalid HTTP response: " + (root.getMessage() == null ? rootName : root.getMessage());
        }
        return (root.getMessage() == null ? rootName : root.getMessage())
                + " [" + rootName + "]";
    }

    private boolean isTlsCertFailure(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String rootName = root.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        String msg = root.getMessage() == null ? "" : root.getMessage().toLowerCase(Locale.ROOT);
        return rootName.contains("certificateexpired")
                || rootName.contains("certpathvalidatorexception")
                || rootName.contains("pkix")
                || msg.contains("pkix")
                || (msg.contains("certificate") && msg.contains("expired"));
    }

    private String extractNotAfter(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        if (message == null) {
            return "unknown";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)notafter[:\\s]+([^)\\r\\n]+)")
                .matcher(message);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "unknown";
    }

    private String rootCauseName(Throwable t) {
        Throwable r = t;
        while (r.getCause() != null && r.getCause() != r) r = r.getCause();
        return r.getClass().getSimpleName();
    }

    @PreDestroy
    public void destroy() {
        for (CloseableHttpClient c : closeableClients) {
            try {
                c.close();
            } catch (Exception ignored) {
            }
        }
        for (PoolingHttpClientConnectionManager m : connectionManagers) {
            try {
                m.close();
            } catch (Exception ignored) {
            }
        }
    }
}
