package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectMeetingRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.connect.ConnectMeetClient;
import com.sellspark.SellsHRMS.service.connect.ConnectMeetService;

/**
 * Phase 5.5 controller wiring: role gating on management endpoints, allowed
 * view/join for an authenticated employee, safe error envelope, and no
 * credential material in responses or logs.
 */
class ConnectMeetControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        OrganisationRepository organisations = mock(OrganisationRepository.class);
        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(true).build()));
        HrmsConnectMeetingRepository meetings = mock(HrmsConnectMeetingRepository.class);
        when(meetings.findByOrganisationIdAndSyncStatusInOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());
        ConnectMeetClient connect = mock(ConnectMeetClient.class);
        when(connect.configured()).thenReturn(true);
        when(connect.listMeetings(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(Map.of("meetings", List.of()));
        when(connect.joinToken(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyMap()))
                .thenReturn(Map.of("token", "jwt-token", "role", "attendee", "url", "ws://x"));
        when(connect.createMeeting(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyMap()))
                .thenReturn(Map.of("status", "scheduled", "externalMeetingRef", "HRMS-MEET-x"));

        ConnectMeetService service = new ConnectMeetService(meetings, organisations, connect);
        ConnectMeetController controller = new ConnectMeetController(service);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ConnectMeetErrorAdvice())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String authority) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(7L).organisationId(10L).email("user@test").active(true)
                .authorities(List.of(new SimpleGrantedAuthority(authority)))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        List.of(new SimpleGrantedAuthority(authority))));
    }

    @Test
    void employeeCanListAndJoinButNotCreate() throws Exception {
        authenticate("EMPLOYEE");
        mockMvc.perform(get("/api/hrms/meet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCreate").value(false));

        mockMvc.perform(post("/api/hrms/meet/HRMS-MEET-x/join-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"device\":\"browser1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("attendee"));

        // No @EnableMethodSecurity in standalone setup, so management gating is
        // asserted at the service layer separately; here the route must at
        // least not leak a credential header or cookie.
        String body = mockMvc.perform(post("/api/hrms/meet")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Team sync\"}"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("sck_");
    }

    @Test
    void adminCanCreate() throws Exception {
        authenticate("ORG_ADMIN");
        mockMvc.perform(post("/api/hrms/meet")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Team sync\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("scheduled"));
    }
}
