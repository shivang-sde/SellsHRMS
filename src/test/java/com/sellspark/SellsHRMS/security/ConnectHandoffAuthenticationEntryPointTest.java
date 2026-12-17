package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;

class ConnectHandoffAuthenticationEntryPointTest {

    private final ConnectHandoffAuthenticationEntryPoint entryPoint = new ConnectHandoffAuthenticationEntryPoint();

    @Test
    void handoffEndpointReturnsFourZeroOneEnvelopeWithCorrelationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/hrms/connect-handoff");
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response, new BadCredentialsException("no auth"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(UUID.fromString(response.getHeader(HandoffCorrelationId.HEADER))).isNotNull();

        JsonNode body = new ObjectMapper().readTree(response.getContentAsString());
        assertThat(body.get("error").asText()).isEqualTo("invalid_service_authentication");
        assertThat(body.has("errorCode")).isFalse();
    }

    @Test
    void handoffEndpointHonoursACanonicalCorrelationId() throws Exception {
        String canonical = UUID.randomUUID().toString();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/hrms/connect-handoff");
        request.addHeader(HandoffCorrelationId.HEADER, canonical);
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response, new BadCredentialsException("no auth"));

        assertThat(response.getHeader(HandoffCorrelationId.HEADER)).isEqualTo(canonical);
    }

    @Test
    void otherPathDelegatesToTheDefaultLoginRedirect() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/dashboard");
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response, new BadCredentialsException("no auth"));

        // Default LoginUrlAuthenticationEntryPoint sends a 302 to /login for browser paths.
        assertThat(response.getStatus()).isIn(302, 303);
        assertThat(response.getRedirectedUrl()).contains("/login");
    }
}