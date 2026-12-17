package com.sellspark.SellsHRMS.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;
import com.sellspark.SellsHRMS.service.HrmsDirectoryReadCredentialService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class HrmsDirectoryReadCredentialAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-HRMS-Directory-Key";
    public static final String DIRECTORY_SNAPSHOT_PATH = "/api/hrms/directory-snapshot";

    private final HrmsDirectoryReadCredentialService credentialService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !DIRECTORY_SNAPSHOT_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String rawKey = request.getHeader(HEADER_NAME);
        if (rawKey == null || rawKey.isBlank()) {
            // No service credential supplied. Preserve ordinary session authentication when present;
            // otherwise fail closed with the service authentication envelope.
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"invalid_service_authentication\",\"message\":\"Authentication is required for this service endpoint.\"}");
            return;
        }

        var validated = credentialService.validate(rawKey, HrmsDirectoryReadCredential.SCOPE_DIRECTORY_READ);
        if (validated.isEmpty()) {
            log.warn("HRMS directory-read authentication failed: invalid or revoked credential");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"invalid_service_authentication\",\"message\":\"Invalid or revoked directory-read credential.\"}");
            return;
        }

        HrmsDirectoryReadCredential credential = validated.get();
        UserPrincipal principal = UserPrincipal.builder()
                .id(credential.getId())
                .email("hrms-directory-service:" + credential.getKeyPrefix())
                .systemRole("SERVICE")
                .organisationId(credential.getOrganisationId())
                .active(true)
                .authorities(List.of(
                        new SimpleGrantedAuthority("directory:read"),
                        new SimpleGrantedAuthority("HRMS_DIRECTORY_READ"),
                        new SimpleGrantedAuthority("SERVICE_DIRECTORY_READ")))
                .permissions(java.util.Set.of("directory:read"))
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }
}