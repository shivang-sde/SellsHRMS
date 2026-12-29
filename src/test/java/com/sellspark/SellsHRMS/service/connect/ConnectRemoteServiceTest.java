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

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsConnectRemoteSession;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectRemoteSessionRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * Phase 5.6 HRMS Remote service rules: eligibility, separate view/control
 * permissions, consent signing only for the session employee, fail-closed
 * signer absence, termination gating, and safe error mapping. Connect is a
 * mock client; these are unit tests, not end-to-end tests.
 */
class ConnectRemoteServiceTest {

    private HrmsConnectRemoteSessionRepository sessions;
    private OrganisationRepository organisations;
    private ConnectRemoteClient connect;
    private ConnectRemoteConsentSigner signer;
    private ConnectRemoteService service;

    @BeforeEach
    void setUp() {
        sessions = mock(HrmsConnectRemoteSessionRepository.class);
        organisations = mock(OrganisationRepository.class);
        connect = mock(ConnectRemoteClient.class);
        signer = mock(ConnectRemoteConsentSigner.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<ConnectRemoteConsentSigner> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(signer);
        service = new ConnectRemoteService(sessions, organisations, connect, provider);
        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(true).build()));
        when(connect.configured()).thenReturn(true);
        when(sessions.findByExternalRef(anyString())).thenReturn(Optional.empty());
    }

    private UserPrincipal viewer() {
        return UserPrincipal.builder().id(7L).organisationId(10L).email("req@test")
                .active(true).permissions(Set.of("remote.view")).build();
    }

    private UserPrincipal controller() {
        return UserPrincipal.builder().id(7L).organisationId(10L).email("req@test")
                .active(true).permissions(Set.of("remote.view", "remote.control")).build();
    }

    private UserPrincipal employee() {
        return UserPrincipal.builder().id(8L).organisationId(10L).email("emp@test")
                .active(true).permissions(Set.of()).build();
    }

    private Map<String, Object> sessionJson() {
        return Map.of(
                "externalRemoteRef", "HRMS-REMOTE-x",
                "sourceTenantId", "org-1",
                "requesterSourceUserId", "7",
                "employeeSourceUserId", "8",
                "deviceId", "laptop-1",
                "status", "VIEW_ACTIVE",
                "viewStatus", "ACTIVE",
                "controlStatus", "NONE");
    }

    private void isForbidden(Throwable t, String code) {
        var ex = (ConnectRemoteService.RemoteException) t;
        assertThat(ex.getCode()).isEqualTo(code);
    }

    @Test
    void viewerWithoutViewPermissionCannotCreate() {
        UserPrincipal noPerm = UserPrincipal.builder().id(7L).organisationId(10L)
                .active(true).permissions(Set.of()).build();
        assertThatThrownBy(() -> service.create(noPerm,
                Map.of("employeeSourceUserId", "8", "deviceId", "laptop-1")))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> isForbidden(ex, "forbidden"));
        verify(connect, never()).create(anyString(), anyMap());
    }

    @Test
    void viewPermissionNeverImpliesControl() {
        assertThatThrownBy(() -> service.requestControl(viewer(), "HRMS-REMOTE-x"))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> service.controlToken(viewer(), "HRMS-REMOTE-x", "dev"))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(connect, never()).requestControl(anyString(), anyString(), anyMap());
        verify(connect, never()).controlToken(anyString(), anyString(), anyMap());
    }

    @Test
    void createWithViewPermissionSyncsAndUsesAuthenticatedIdentity() {
        when(connect.create(eq("10"), anyMap())).thenReturn(sessionJson());
        Map<String, Object> out = service.create(viewer(),
                Map.of("employeeSourceUserId", "8", "deviceId", "laptop-1"));
        assertThat(out.get("status")).isEqualTo("VIEW_ACTIVE");
        assertThat(out.get("localSyncStatus")).isEqualTo("SYNCED");
        verify(sessions, org.mockito.Mockito.atLeastOnce()).save(any(HrmsConnectRemoteSession.class));
    }

    @Test
    void createRejectsSelfTargetAndBadDevice() {
        assertThatThrownBy(() -> service.create(viewer(),
                Map.of("employeeSourceUserId", "7", "deviceId", "laptop-1")))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.create(viewer(),
                Map.of("employeeSourceUserId", "8", "deviceId", "bad device!")))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(connect, never()).create(anyString(), anyMap());
    }

    @Test
    void consentIsSignedOnlyForTheSessionEmployee() {
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(sessionJson());
        when(signer.sign(any(UserPrincipal.class), eq("HRMS-REMOTE-x"), eq("view"), eq("accept"), eq("laptop-1"), eq("org-1")))
                .thenReturn("assertion-value");
        when(connect.consentView(eq("10"), eq("HRMS-REMOTE-x"), anyMap()))
                .thenReturn(Map.of("session", sessionJson()));

        // The requester must never get a signature.
        assertThatThrownBy(() -> service.consent(viewer(), "HRMS-REMOTE-x", "view", "accept"))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("forbidden"));
        verify(signer, never()).sign(any(), anyString(), anyString(), anyString(), anyString(), anyString());

        Map<String, Object> out = service.consent(employee(), "HRMS-REMOTE-x", "view", "accept");
        assertThat(out.containsKey("session")).isTrue();
        verify(signer).sign(any(UserPrincipal.class), eq("HRMS-REMOTE-x"), eq("view"), eq("accept"), eq("laptop-1"), eq("org-1"));
    }

    @Test
    void absentSignerFailsClosedWith503() {
        @SuppressWarnings("unchecked")
        ObjectProvider<ConnectRemoteConsentSigner> empty = mock(ObjectProvider.class);
        when(empty.getIfAvailable()).thenReturn(null);
        ConnectRemoteService noSigner = new ConnectRemoteService(sessions, organisations, connect, empty);
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(sessionJson());
        assertThatThrownBy(() -> noSigner.consent(employee(), "HRMS-REMOTE-x", "view", "accept"))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("consent_unavailable");
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
        verify(connect, never()).consentView(anyString(), anyString(), anyMap());
    }

    @Test
    void withdrawGoesThroughControlConsentRoute() {
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(sessionJson());
        when(signer.sign(any(UserPrincipal.class), eq("HRMS-REMOTE-x"), eq("control"), eq("withdraw"), eq("laptop-1"), eq("org-1")))
                .thenReturn("assertion-value");
        when(connect.withdraw(eq("10"), eq("HRMS-REMOTE-x"), anyMap()))
                .thenReturn(Map.of("session", sessionJson()));
        service.consent(employee(), "HRMS-REMOTE-x", "control", "withdraw");
        verify(connect).withdraw(eq("10"), eq("HRMS-REMOTE-x"), anyMap());
    }

    @Test
    void terminateNeedsViewPermissionAndParty() {
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(sessionJson());
        when(connect.terminate(eq("10"), eq("HRMS-REMOTE-x"), anyMap()))
                .thenReturn(Map.of("session", sessionJson()));

        UserPrincipal stranger = UserPrincipal.builder().id(99L).organisationId(10L)
                .active(true).permissions(Set.of("remote.view")).build();
        assertThatThrownBy(() -> service.terminate(stranger, "HRMS-REMOTE-x", "test"))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("forbidden"));
        verify(connect, never()).terminate(anyString(), anyString(), anyMap());

        Map<String, Object> out = service.terminate(viewer(), "HRMS-REMOTE-x", "test");
        assertThat(out.containsKey("session")).isTrue();
    }

    @Test
    void inactivePrincipalAndSuspendedOrgFailClosed() {
        UserPrincipal inactive = UserPrincipal.builder().id(7L).organisationId(10L)
                .active(false).permissions(Set.of("remote.view")).build();
        assertThatThrownBy(() -> service.listMine(inactive))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("principal_ineligible"));

        when(organisations.findById(10L)).thenReturn(Optional.of(Organisation.builder()
                .id(10L).name("Acme").isActive(false).build()));
        assertThatThrownBy(() -> service.listMine(viewer()))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("principal_ineligible"));
        verify(connect, never()).listMine(anyString(), anyString());
    }

    @Test
    void connectErrorsMapToSafeCodesOnly() {
        when(connect.create(eq("10"), anyMap())).thenThrow(
                new ConnectRemoteClient.ConnectRemoteException("SOURCE_USER_UNMAPPED", 403));
        assertThatThrownBy(() -> service.create(viewer(),
                Map.of("employeeSourceUserId", "8", "deviceId", "laptop-1")))
                .isInstanceOfSatisfying(ConnectRemoteService.RemoteException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("SOURCE_USER_UNMAPPED"));
    }

    @Test
    void employeeCanReadOwnSessionWithoutViewPermission() {
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(sessionJson());
        Map<String, Object> out = service.retrieve(employee(), "HRMS-REMOTE-x");
        assertThat(out.get("canView")).isEqualTo(false);
        assertThat(out.get("canControl")).isEqualTo(false);
    }

    @Test
    void controlHolderCanRequestAndMintControlPass() {
        when(connect.requestControl(eq("10"), eq("HRMS-REMOTE-x"), anyMap()))
                .thenReturn(Map.of("session", sessionJson()));
        when(connect.controlToken(eq("10"), eq("HRMS-REMOTE-x"), anyMap()))
                .thenReturn(Map.of("token", "jwt", "role", "controller"));
        assertThat(service.requestControl(controller(), "HRMS-REMOTE-x")).isNotNull();
        assertThat(service.controlToken(controller(), "HRMS-REMOTE-x", "dev").get("role")).isEqualTo("controller");
    }

    @Test
    void allCallsSendPrincipalOrganisationIdAsSourceTenant() {
        Map<String, Object> session = sessionJson();
        when(connect.create(eq("10"), anyMap())).thenReturn(session);
        when(connect.get(eq("10"), eq("HRMS-REMOTE-x"))).thenReturn(session);
        when(connect.listMine(eq("10"), eq("7"))).thenReturn(Map.of("sessions", java.util.List.of()));
        when(connect.eligible(eq("10"))).thenReturn(Map.of("employees", java.util.List.of(), "total", 0));

        service.eligible(viewer());
        service.listMine(viewer());
        // A body that names another tenant must not change the header value.
        service.create(viewer(), Map.of(
                "employeeSourceUserId", "8", "deviceId", "laptop-1",
                "organisationId", 99, "sourceTenantId", "99"));
        service.retrieve(viewer(), "HRMS-REMOTE-x");

        verify(connect).eligible("10");
        verify(connect).listMine("10", "7");
        verify(connect).create(eq("10"), anyMap());
        verify(connect).get("10", "HRMS-REMOTE-x");
    }
}
