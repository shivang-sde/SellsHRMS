package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectRemoteSessionRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.connect.ConnectRemoteClient;
import com.sellspark.SellsHRMS.service.connect.ConnectRemoteConsentSigner;
import com.sellspark.SellsHRMS.service.connect.ConnectRemoteService;

/**
 * Phase 5.6 controller wiring: authenticated principal only, safe error
 * envelope from the advice, and no credential or assertion material in
 * responses. Permission denial detail is asserted in the service test;
 * standalone MockMvc has no method security, so endpoints here prove wiring
 * and envelope shape only.
 */
class ConnectRemoteControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        OrganisationRepository organisations = mock(OrganisationRepository.class);
        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(true).build()));
        HrmsConnectRemoteSessionRepository sessions = mock(HrmsConnectRemoteSessionRepository.class);
        when(sessions.findByExternalRef(anyString())).thenReturn(Optional.empty());

        ConnectRemoteClient connect = mock(ConnectRemoteClient.class);
        when(connect.configured()).thenReturn(true);
        when(connect.eligible(anyString())).thenReturn(Map.of("employees", java.util.List.of(), "total", 0));
        when(connect.listMine(anyString(), anyString())).thenReturn(Map.of("sessions", java.util.List.of()));
        when(connect.create(anyString(), anyMap())).thenReturn(Map.of(
                "externalRemoteRef", "HRMS-REMOTE-x", "status", "PENDING_EMPLOYEE_CONSENT",
                "requesterSourceUserId", "7", "employeeSourceUserId", "8",
                "deviceId", "laptop-1", "connectMeetingId", "m-1"));
        when(connect.get(anyString(), anyString())).thenReturn(Map.of(
                "externalRemoteRef", "HRMS-REMOTE-x", "status", "VIEW_ACTIVE",
                "sourceTenantId", "org-1",
                "requesterSourceUserId", "7", "employeeSourceUserId", "8",
                "deviceId", "laptop-1", "viewStatus", "ACTIVE", "controlStatus", "NONE"));
        when(connect.viewToken(anyString(), anyString(), anyMap()))
                .thenReturn(Map.of("token", "jwt-view", "role", "viewer", "mode", "view"));
        when(connect.terminate(anyString(), anyString(), anyMap()))
                .thenReturn(Map.of("session", Map.of("status", "TERMINATED"), "alreadyTerminated", false));

        ConnectRemoteConsentSigner signer = mock(ConnectRemoteConsentSigner.class);
        when(signer.sign(any(UserPrincipal.class), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("assertion-value");
        when(connect.consentView(anyString(), anyString(), anyMap()))
                .thenReturn(Map.of("session", Map.of("status", "VIEW_ACTIVE")));

        @SuppressWarnings("unchecked")
        ObjectProvider<ConnectRemoteConsentSigner> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(signer);

        ConnectRemoteService service = new ConnectRemoteService(sessions, organisations, connect, provider);
        ConnectRemoteController controller = new ConnectRemoteController(service);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ConnectRemoteErrorAdvice())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(long id, Set<String> permissions) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(id).organisationId(10L).email("user" + id + "@test").active(true)
                .permissions(permissions).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, java.util.List.of()));
    }

    @Test
    void viewerCanCreateListAndReadOwnSession() throws Exception {
        authenticate(7L, Set.of("remote.view"));
        mockMvc.perform(post("/api/hrms/remote/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeSourceUserId\":\"8\",\"deviceId\":\"laptop-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_EMPLOYEE_CONSENT"));

        mockMvc.perform(get("/api/hrms/remote/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canView").value(true))
                .andExpect(jsonPath("$.canControl").value(false));

        mockMvc.perform(get("/api/hrms/remote/sessions/HRMS-REMOTE-x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewStatus").value("ACTIVE"));
    }

    @Test
    void employeeConsentFlowsThroughControllerWithoutLeakingAssertion() throws Exception {
        authenticate(8L, Set.of());
        String body = mockMvc.perform(post("/api/hrms/remote/sessions/HRMS-REMOTE-x/consent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"access\":\"view\",\"decision\":\"accept\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("assertion-value");
        assertThat(body).doesNotContain("sck_");
    }

    @Test
    void requesterConsentAttemptIsForbiddenEnvelope() throws Exception {
        authenticate(7L, Set.of("remote.view"));
        mockMvc.perform(post("/api/hrms/remote/sessions/HRMS-REMOTE-x/consent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"access\":\"view\",\"decision\":\"accept\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void noCredentialMaterialInResponses() throws Exception {
        authenticate(7L, Set.of("remote.view"));
        String body = mockMvc.perform(post("/api/hrms/remote/sessions/HRMS-REMOTE-x/view-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"device\":\"hrms-web\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("sck_");
        assertThat(body).doesNotContain("X-Connect-Service-Credential");
    }
}
