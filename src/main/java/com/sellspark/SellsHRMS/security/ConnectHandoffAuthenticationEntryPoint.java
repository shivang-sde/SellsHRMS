package com.sellspark.SellsHRMS.security;

import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffErrorCodes;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import java.io.IOException;

/**
 * Delegating {@link org.springframework.security.web.AuthenticationEntryPoint} for PO-13.
 *
 * <p>An unauthenticated request to exactly {@code POST /api/hrms/connect-handoff} must not redirect
 * to the HRMS login page; it returns the approved two-field 401 envelope with a normalised
 * correlation header. Every other path keeps the pre-existing form-login redirect behaviour.
 *
 * <p>This is a defence-in-depth fallback: {@link OrganisationAccessFilter} normally intercepts the
 * request first and writes the same envelope. Keeping both writers consistent avoids a contract
 * mismatch if the filter is ever bypassed.
 */
public class ConnectHandoffAuthenticationEntryPoint implements org.springframework.security.web.AuthenticationEntryPoint {

    private static final String HANDOFF_PATH = "/api/hrms/connect-handoff";

    private final org.springframework.security.web.AuthenticationEntryPoint delegate =
            new LoginUrlAuthenticationEntryPoint("/login");

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException, jakarta.servlet.ServletException {

        if ("POST".equalsIgnoreCase(request.getMethod()) && HANDOFF_PATH.equals(request.getRequestURI())) {
            String correlationId = HandoffCorrelationId.normalise(
                    request.getHeader(HandoffCorrelationId.HEADER));

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader(HandoffCorrelationId.HEADER, correlationId);
            response.getWriter().write(String.format(
                    "{\"error\":\"%s\",\"message\":\"Authentication is required for this service endpoint.\"}",
                    ConnectHandoffErrorCodes.INVALID_SERVICE_AUTHENTICATION));
            return;
        }

        delegate.commence(request, response, authException);
    }
}