package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;
import com.sellspark.SellsHRMS.service.HrmsDirectoryReadCredentialService;

import jakarta.servlet.FilterChain;

class HrmsDirectoryReadCredentialAuthenticationFilterTest {

    private HrmsDirectoryReadCredentialService service;
    private HrmsDirectoryReadCredentialAuthenticationFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        service = mock(HrmsDirectoryReadCredentialService.class);
        filter = new HrmsDirectoryReadCredentialAuthenticationFilter(service);
        chain = mock(FilterChain.class);
        SecurityContextHolder.clearContext();
    }

    @Test
    void missingCredentialWithNoSessionFailsClosed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/hrms/directory-snapshot");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void invalidCredentialIsRejected() throws Exception {
        when(service.validate("bad", "directory:read")).thenReturn(Optional.empty());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/hrms/directory-snapshot");
        request.addHeader("X-HRMS-Directory-Key", "bad");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void validCredentialAuthenticatesRequest() throws Exception {
        HrmsDirectoryReadCredential credential = new HrmsDirectoryReadCredential();
        credential.setId(5L);
        credential.setOrganisationId(10L);
        credential.setKeyPrefix("prefix");
        credential.setScope("directory:read");
        credential.setIsActive(true);
        when(service.validate("good", "directory:read")).thenReturn(Optional.of(credential));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/hrms/directory-snapshot");
        request.addHeader("X-HRMS-Directory-Key", "good");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isInstanceOf(
                com.sellspark.SellsHRMS.config.UserPrincipal.class);
    }

    @Test
    void unrelatedEndpointDoesNotUseServiceCredential() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/leave/requests");
        request.addHeader("X-HRMS-Directory-Key", "good");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}