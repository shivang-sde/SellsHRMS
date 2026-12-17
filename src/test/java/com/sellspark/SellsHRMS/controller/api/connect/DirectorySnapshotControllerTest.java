package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.connect.DirectorySnapshotResponse;
import com.sellspark.SellsHRMS.service.DirectorySnapshotService;

class DirectorySnapshotControllerTest {

    private static final long USER_ID = 7L;
    private static final long ORG_ID = 10L;

    private MockMvc mockMvc;
    private DirectorySnapshotService service;

    @BeforeEach
    void setUp() {
        service = mock(DirectorySnapshotService.class);
        DirectorySnapshotController controller = new DirectorySnapshotController(service);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        authenticate(true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsSnapshotForAuthenticatedAdmin() throws Exception {
        when(service.snapshot(ORG_ID, null, null)).thenReturn(
                new DirectorySnapshotResponse("HRMS", String.valueOf(ORG_ID), java.time.Instant.now(),
                        null, false, 100, List.of()));

        mockMvc.perform(get("/api/hrms/directory-snapshot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceSystem").value("HRMS"))
                .andExpect(jsonPath("$.sourceTenantId").value(String.valueOf(ORG_ID)));
    }

    @Test
    void serviceCredentialReadsOnlyItsOwnOrganisation() throws Exception {
        SecurityContextHolder.clearContext();
        authenticateService(ORG_ID);
        when(service.snapshot(ORG_ID, null, null)).thenReturn(
                new DirectorySnapshotResponse("HRMS", String.valueOf(ORG_ID), java.time.Instant.now(),
                        null, false, 100, List.of()));

        mockMvc.perform(get("/api/hrms/directory-snapshot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceTenantId").value(String.valueOf(ORG_ID)));

        verify(service).snapshot(ORG_ID, null, null);
    }

    @Test
    void invalidCursorReturns400() throws Exception {
        when(service.snapshot(ORG_ID, "bad", null)).thenThrow(new IllegalArgumentException("invalid cursor"));

        mockMvc.perform(get("/api/hrms/directory-snapshot").param("cursor", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_pagination_cursor"));
    }

    @Test
    void unauthenticatedPrincipalReturns403() throws Exception {
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/hrms/directory-snapshot"))
                .andExpect(status().isForbidden());
    }

    private static void authenticate(boolean active) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(USER_ID)
                .organisationId(ORG_ID)
                .systemRole("ORG_ADMIN")
                .email("admin@sellspark.test")
                .active(active)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        List.of(new SimpleGrantedAuthority("ORG_ADMIN"))));
    }

    private static void authenticateService(long organisationId) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(99L)
                .organisationId(organisationId)
                .systemRole("SERVICE")
                .email("hrms-directory-service:test")
                .active(true)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        List.of(new SimpleGrantedAuthority("directory:read"))));
    }
}
