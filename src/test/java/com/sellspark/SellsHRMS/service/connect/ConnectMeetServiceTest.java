package com.sellspark.SellsHRMS.service.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsConnectMeeting;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectMeetingRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * Phase 5.5 HRMS Meet service rules: eligibility, role policy, durable create,
 * and safe error mapping. Connect is replaced by a mock client; these are unit
 * tests, not end-to-end tests.
 */
class ConnectMeetServiceTest {

    private HrmsConnectMeetingRepository meetings;
    private OrganisationRepository organisations;
    private ConnectMeetClient connect;
    private ConnectMeetService service;

    @BeforeEach
    void setUp() {
        meetings = mock(HrmsConnectMeetingRepository.class);
        organisations = mock(OrganisationRepository.class);
        connect = mock(ConnectMeetClient.class);
        service = new ConnectMeetService(meetings, organisations, connect);
        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(true).build()));
        when(connect.configured()).thenReturn(true);
        when(meetings.findByOrganisationIdAndSyncStatusInOrderByCreatedAtDesc(eq(10L), any()))
                .thenReturn(List.of());
    }

    private UserPrincipal admin() {
        return UserPrincipal.builder().id(7L).organisationId(10L).email("admin@test")
                .active(true).authorities(Set.of(new SimpleGrantedAuthority("ORG_ADMIN"))).build();
    }

    private UserPrincipal employee() {
        return UserPrincipal.builder().id(8L).organisationId(10L).email("emp@test")
                .active(true).authorities(Set.of(new SimpleGrantedAuthority("EMPLOYEE"))).build();
    }

    @Test
    void employeeCannotCreate() {
        assertThatThrownBy(() -> service.create(employee(), Map.of("title", "Team sync")))
                .isInstanceOf(ConnectMeetService.MeetException.class)
                .satisfies(e -> {
                    var ex = (ConnectMeetService.MeetException) e;
                    assertThat(ex.getCode()).isEqualTo("forbidden");
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                });
        verify(connect, never()).createMeeting(anyMap());
    }

    @Test
    void inactivePrincipalIsRejected() {
        UserPrincipal inactive = UserPrincipal.builder().id(7L).organisationId(10L)
                .active(false).authorities(Set.of(new SimpleGrantedAuthority("ORG_ADMIN"))).build();
        assertThatThrownBy(() -> service.list(inactive, null))
                .isInstanceOfSatisfying(ConnectMeetService.MeetException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo("principal_ineligible"));
    }

    @Test
    void suspendedOrganisationIsRejected() {
        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(false).build()));
        assertThatThrownBy(() -> service.list(admin(), null))
                .isInstanceOfSatisfying(ConnectMeetService.MeetException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo("principal_ineligible"));
        verify(connect, never()).listMeetings(anyString(), any());
    }

    @Test
    void createPersistsPendingThenSyncsAndReturnsRemoteMeeting() {
        when(connect.createMeeting(anyMap())).thenReturn(Map.of(
                "externalMeetingRef", "HRMS-MEET-x", "status", "scheduled",
                "connectMeetingId", "m-1", "meetingCode", "abc-def", "version", 1));
        Map<String, Object> out = service.create(admin(), Map.of("title", "Team sync"));
        assertThat(out.get("status")).isEqualTo("scheduled");
        assertThat(out.get("localSyncStatus")).isEqualTo("SYNCED");
        verify(meetings, org.mockito.Mockito.atLeastOnce()).save(any(HrmsConnectMeeting.class));
    }

    @Test
    void createFailureIsNotFalseSuccess() {
        when(connect.createMeeting(anyMap())).thenThrow(
                new ConnectMeetClient.ConnectMeetException("SOURCE_USER_UNMAPPED", 403));
        assertThatThrownBy(() -> service.create(admin(), Map.of("title", "Team sync")))
                .isInstanceOfSatisfying(ConnectMeetService.MeetException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo("SOURCE_USER_UNMAPPED"));
    }

    @Test
    void unconfiguredConnectFailsClosed() {
        when(connect.configured()).thenReturn(false);
        assertThatThrownBy(() -> service.list(admin(), null))
                .isInstanceOfSatisfying(ConnectMeetService.MeetException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo("connect_unavailable"));
    }

    @Test
    void joinTokenUsesAuthenticatedIdentityOnly() {
        when(connect.joinToken(eq("HRMS-MEET-x"), anyMap())).thenReturn(Map.of("token", "jwt", "role", "host"));
        Map<String, Object> out = service.joinToken(admin(), "HRMS-MEET-x", "browser1");
        assertThat(out.get("role")).isEqualTo("host");
    }

    @Test
    void invalidTitleIsRejected() {
        assertThatThrownBy(() -> service.create(admin(), Map.of("title", "x")))
                .isInstanceOfSatisfying(ConnectMeetService.MeetException.class, ex ->
                        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
