package com.sellspark.SellsHRMS.monitoring.service;

import com.sellspark.SellsHRMS.monitoring.dto.HttpCheckResult;
import com.sellspark.SellsHRMS.monitoring.entity.MonitorUrl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class HttpClientService {

    /**
     * Create a new RestClient instance per request to allow different timeouts per
     * URL
     */
    private RestClient createRestClient(MonitorUrl url) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(url.getTimeout()).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(url.getTimeout()).toMillis());

        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public HttpCheckResult checkUrl(MonitorUrl url) {
        long startTime = System.currentTimeMillis();

        try {
            RestClient restClient = createRestClient(url);
            ClientHttpResponse response = makeRequest(restClient, url);

            long responseTime = System.currentTimeMillis() - startTime;
            int statusCodeValue = response.getStatusCode().value();

            // FIXED: Match Node.js logic - 2xx AND 3xx are considered UP
            // Node.js original: response.status >= 200 && response.status < 400
            boolean isUp = statusCodeValue >= 200 && statusCodeValue < 400;

            // Consume and close response body to release resources
            if (response.getBody() != null) {
                response.getBody().close();
            }

            return HttpCheckResult.success(
                    statusCodeValue,
                    (int) responseTime,
                    isUp);

        } catch (Exception e) {
    long responseTime = System.currentTimeMillis() - startTime;
    String errorMessage = classifyError(e, url);
    log.error("HTTP check failed for URL: {} — {} (root: {})",
            url.getUrl(), errorMessage, rootCauseName(e), e);

    return HttpCheckResult.failure(null, (int) responseTime, false, errorMessage);
}
    }

    /**
     * Make the actual HTTP request with the specified URL
     */
    private ClientHttpResponse makeRequest(RestClient restClient, MonitorUrl url) {
        String targetUrl = url.getUrl();

        // Ensure URL has protocol
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            targetUrl = "https://" + targetUrl;
            log.debug("Added https:// prefix to URL: {}", targetUrl);
        }

        switch (url.getMethod()) {
            case GET:
                return restClient.get()
                        .uri(targetUrl)
                        .exchange((req, res) -> res);
            case POST:
                return restClient.post()
                        .uri(targetUrl)
                        .exchange((req, res) -> res);
            case HEAD:
                return restClient.head()
                        .uri(targetUrl)
                        .exchange((req, res) -> res);
            default:
                return restClient.get()
                        .uri(targetUrl)
                        .exchange((req, res) -> res);
        }
    }


    private String classifyError(Throwable e, MonitorUrl url) {
    Throwable root = e;
    while (root.getCause() != null && root.getCause() != root) {
        root = root.getCause();
    }
    String rootName = root.getClass().getSimpleName();
    String msg = root.getMessage() == null ? "" : root.getMessage().toLowerCase(Locale.ROOT);

    // TCP connect timeout: SYN sent, no SYN-ACK — almost always a firewall drop / IP block
    if (rootName.contains("ConnectTimeout")
            || msg.contains("connect timed out")
            || (rootName.contains("SocketTimeout") && msg.contains("connect"))) {
        return "TCP connect timeout after " + url.getTimeout()
                + "s (destination unreachable or IP blocked)";
    }
    // Read timeout: TCP connected, but server never sent a response
    if (rootName.contains("SocketTimeout") && !msg.contains("connect")) {
        return "Read timeout after " + url.getTimeout()
                + "s (connected, no response — backend slow or hung)";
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
        // keep the original SSL message — it's genuinely informative
        return "TLS handshake failed: " + (root.getMessage() == null ? rootName : root.getMessage());
    }
    if (rootName.contains("SocketException")
            && (msg.contains("reset") || msg.contains("broken pipe"))) {
        return "Connection reset by peer";
    }
    if (rootName.contains("ProtocolException") || msg.contains("invalid http")) {
        return "Invalid HTTP response: " + (root.getMessage() == null ? rootName : root.getMessage());
    }
    // fallback — include exception class so future errors are diagnosable
    return (root.getMessage() == null ? rootName : root.getMessage())
            + " [" + rootName + "]";
}

private String rootCauseName(Throwable t) {
    Throwable r = t;
    while (r.getCause() != null && r.getCause() != r) r = r.getCause();
    return r.getClass().getSimpleName();
}
}