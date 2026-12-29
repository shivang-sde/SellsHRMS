package com.sellspark.SellsHRMS.service.connect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsConnectRemoteSession;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectRemoteSessionRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * HRMS authorization authority for Remote Desk (Phase 5.6).
 *
 * <p>HRMS authenticates the user, checks the organisation is active, and
 * enforces the separate {@code remote.view} / {@code remote.control}
 * permissions on the backend. Only then does it call Connect with the
 * server-side service credential. Identity is always the authenticated
 * principal: {@code sourceUserId = String(hrmsUserId)}. Connect independently
 * re-checks scopes, tenant binding, mapped principals and session state.</p>
 *
 * <p>Employee consent is never decided by HRMS. This service only signs a
 * short-lived assertion for the authenticated employee after fetching the
 * session server-side and confirming that employee is the session employee;
 * Connect verifies the assertion, consumes its {@code jti} once, and moves
 * state. Without a provisioned signing key the consent routes fail closed
 * (503) rather than weakening the boundary.</p>
 */
@Service
public class ConnectRemoteService {

    private static final Logger log = LoggerFactory.getLogger(ConnectRemoteService.class);
    private static final Pattern DEVICE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:-]{0,63}$");

    public static final String PERM_VIEW = "remote.view";
    public static final String PERM_CONTROL = "remote.control";

    public static class RemoteException extends RuntimeException {
        private final String code;
        private final HttpStatus status;

        public RemoteException(String code, HttpStatus status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String getCode() { return code; }
        public HttpStatus getStatus() { return status; }
    }

    private final HrmsConnectRemoteSessionRepository sessions;
    private final OrganisationRepository organisations;
    private final ConnectRemoteClient connect;
    private final ObjectProvider<ConnectRemoteConsentSigner> signerProvider;

    public ConnectRemoteService(HrmsConnectRemoteSessionRepository sessions,
            OrganisationRepository organisations, ConnectRemoteClient connect,
            ObjectProvider<ConnectRemoteConsentSigner> signerProvider) {
        this.sessions = sessions;
        this.organisations = organisations;
        this.connect = connect;
        this.signerProvider = signerProvider;
    }

    /** Fail-closed eligibility, mirroring the Meet service. */
    private void requireEligible(UserPrincipal principal) {
        if (principal == null || principal.getId() == null || principal.getOrganisationId() == null) {
            throw new RemoteException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
        if (!principal.isActive()) {
            throw new RemoteException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
        Organisation org = organisations.findById(principal.getOrganisationId()).orElse(null);
        if (org == null || !Boolean.TRUE.equals(org.getIsActive())) {
            throw new RemoteException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
    }

    private void requireConfigured() {
        if (!connect.configured()) {
            throw new RemoteException("connect_unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Viewing never implies controlling: the two codes are checked apart. */
    private void requireView(UserPrincipal principal) {
        if (!principal.hasPermission(PERM_VIEW)) {
            throw new RemoteException("forbidden", HttpStatus.FORBIDDEN);
        }
    }

    private void requireControl(UserPrincipal principal) {
        if (!principal.hasPermission(PERM_CONTROL)) {
            throw new RemoteException("forbidden", HttpStatus.FORBIDDEN);
        }
    }

    private static String sourceUserId(UserPrincipal principal) {
        return String.valueOf(principal.getId());
    }

    /** The tenant sent to Connect is always the authenticated principal's organisation. */
    private static String sourceTenantId(UserPrincipal principal) {
        return String.valueOf(principal.getOrganisationId());
    }

    private ConnectRemoteConsentSigner requireSigner() {
        ConnectRemoteConsentSigner signer = signerProvider.getIfAvailable();
        if (signer == null) {
            throw new RemoteException("consent_unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        }
        return signer;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> eligible(UserPrincipal principal) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();
        Map<String, Object> remote = call(() -> connect.eligible(sourceTenantId(principal)));
        Map<String, Object> out = new LinkedHashMap<>(remote);
        out.put("canView", true);
        out.put("canControl", principal.hasPermission(PERM_CONTROL));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listMine(UserPrincipal principal) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();
        Map<String, Object> remote = call(() -> connect.listMine(sourceTenantId(principal), sourceUserId(principal)));
        Map<String, Object> out = new LinkedHashMap<>();
        List<Object> rows = new ArrayList<>();
        Object listObj = remote.get("sessions");
        if (listObj instanceof List<?> list) {
            rows.addAll(list);
        }
        out.put("sessions", rows);
        out.put("canView", true);
        out.put("canControl", principal.hasPermission(PERM_CONTROL));
        return out;
    }

    @Transactional
    public Map<String, Object> create(UserPrincipal principal, Map<String, Object> input) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();

        String employeeRaw = string(input.get("employeeSourceUserId"));
        if (employeeRaw == null || employeeRaw.isBlank()) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        long employeeId;
        try {
            employeeId = Long.parseLong(employeeRaw.trim());
        } catch (NumberFormatException ex) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        if (employeeId == principal.getId()) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        String deviceId = string(input.get("deviceId"));
        if (deviceId == null || !DEVICE.matcher(deviceId.trim()).matches()) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }

        String ref = "HRMS-REMOTE-" + UUID.randomUUID();
        HrmsConnectRemoteSession row = HrmsConnectRemoteSession.builder()
                .organisationId(principal.getOrganisationId())
                .requestedByUserId(principal.getId())
                .employeeUserId(employeeId)
                .externalRef(ref)
                .deviceId(deviceId.trim())
                .requestedAccess("view")
                .syncStatus(HrmsConnectRemoteSession.SYNC_PENDING)
                .version(0)
                .build();
        sessions.save(row);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("externalRemoteRef", ref);
        body.put("requesterSourceUserId", sourceUserId(principal));
        body.put("employeeSourceUserId", String.valueOf(employeeId));
        body.put("deviceId", deviceId.trim());
        body.put("requestedAccess", "view");

        try {
            Map<String, Object> created = connect.create(sourceTenantId(principal), body);
            applyRemote(row, created);
            sessions.save(row);
            Map<String, Object> out = new LinkedHashMap<>(created);
            out.put("localSyncStatus", row.getSyncStatus());
            return out;
        } catch (ConnectRemoteClient.ConnectRemoteException ex) {
            row.setSyncStatus(HrmsConnectRemoteSession.SYNC_FAILED);
            row.setLastError(ex.getCode());
            sessions.save(row);
            log.warn("connect-remote create failed userId={} orgId={} code={}",
                    principal.getId(), principal.getOrganisationId(), ex.getCode());
            throw mapConnect(ex);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> retrieve(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireConfigured();
        // Any party may read its own session (the employee needs this for the
        // consent screen, without holding remote.view). Non-parties fail closed.
        Map<String, Object> remote = call(() -> connect.get(sourceTenantId(principal), ref));
        requireParty(principal, remote);
        Map<String, Object> out = new LinkedHashMap<>(remote);
        out.put("canView", principal.hasPermission(PERM_VIEW));
        out.put("canControl", principal.hasPermission(PERM_CONTROL));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> viewToken(UserPrincipal principal, String ref, String device) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        if (device != null && !device.isBlank()) body.put("device", device);
        return call(() -> connect.viewToken(sourceTenantId(principal), ref, body));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> presenterToken(UserPrincipal principal, String ref, String device) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireEmployee(principal, session);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        if (device != null && !device.isBlank()) body.put("device", device);
        return call(() -> connect.presenterToken(sourceTenantId(principal), ref, body));
    }

    @Transactional
    public Map<String, Object> requestControl(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireControl(principal);
        requireConfigured();
        Map<String, Object> body = Map.of("sourceUserId", sourceUserId(principal));
        Map<String, Object> result = call(() -> connect.requestControl(sourceTenantId(principal), ref, body));
        syncLocal(principal, ref, result);
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> controlToken(UserPrincipal principal, String ref, String device) {
        requireEligible(principal);
        requireControl(principal);
        requireConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        if (device != null && !device.isBlank()) body.put("device", device);
        return call(() -> connect.controlToken(sourceTenantId(principal), ref, body));
    }

    /**
     * Forwards the authenticated employee's decision to Connect as a signed
     * assertion. The session is fetched server-side first; signing happens
     * only for the session employee. Connect is the consent authority.
     */
    @Transactional
    public Map<String, Object> consent(UserPrincipal principal, String ref, String access, String decision) {
        requireEligible(principal);
        requireConfigured();
        if (!"view".equals(access) && !"control".equals(access)) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        if (!"accept".equals(decision) && !"reject".equals(decision) && !"withdraw".equals(decision)) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        if ("withdraw".equals(decision) && !"control".equals(access)) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }

        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireEmployee(principal, session);
        String deviceId = string(session.get("deviceId"));
        if (deviceId == null || deviceId.isBlank()) {
            throw new RemoteException("connect_unavailable", HttpStatus.BAD_GATEWAY);
        }
        // Bind the assertion to the source tenant reported by Connect for this
        // session, so it matches the tenant-scoped service credential.
        String tenantId = string(session.get("sourceTenantId"));
        if (tenantId == null || tenantId.isBlank()) {
            tenantId = string(session.get("source_tenant_id"));
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }

        String assertion;
        try {
            assertion = requireSigner().sign(principal, ref, access, decision, deviceId, tenantId);
        } catch (IllegalArgumentException ex) {
            throw new RemoteException("invalid_request", HttpStatus.BAD_REQUEST);
        }

        Map<String, Object> body = Map.of("assertion", assertion);
        Map<String, Object> result;
        if ("view".equals(access)) {
            result = call(() -> connect.consentView(sourceTenantId(principal), ref, body));
        } else if ("withdraw".equals(decision)) {
            result = call(() -> connect.withdraw(sourceTenantId(principal), ref, body));
        } else {
            result = call(() -> connect.consentControl(sourceTenantId(principal), ref, body));
        }
        syncLocal(principal, ref, result.get("session") instanceof Map<?, ?> ? cast(result.get("session")) : result);
        return result;
    }

    @Transactional
    public Map<String, Object> deviceDisconnected(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireEmployee(principal, session);
        Map<String, Object> body = Map.of("sourceUserId", sourceUserId(principal));
        Map<String, Object> result = call(() -> connect.deviceDisconnected(sourceTenantId(principal), ref, body));
        syncLocal(principal, ref, unwrapSession(result));
        return result;
    }

    @Transactional
    public Map<String, Object> end(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireParty(principal, session);
        // The employee may always end its own session; the requester needs remote.view.
        if (!principal.hasPermission(PERM_VIEW)
                && !sourceUserId(principal).equals(string(session.get("employeeSourceUserId")))) {
            throw new RemoteException("forbidden", HttpStatus.FORBIDDEN);
        }
        Map<String, Object> body = Map.of("sourceUserId", sourceUserId(principal));
        Map<String, Object> result = call(() -> connect.end(sourceTenantId(principal), ref, body));
        syncLocal(principal, ref, unwrapSession(result));
        return result;
    }

    /**
     * Emergency termination. HRMS requires {@code remote.view} plus party
     * binding; Connect independently requires the
     * {@code remote.session.terminate} service scope and revokes the grant.
     */
    @Transactional
    public Map<String, Object> terminate(UserPrincipal principal, String ref, String reason) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();
        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireParty(principal, session);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        if (reason != null && !reason.isBlank()) body.put("reason", reason.trim().substring(0, Math.min(191, reason.trim().length())));
        Map<String, Object> result = call(() -> connect.terminate(sourceTenantId(principal), ref, body));
        syncLocal(principal, ref, unwrapSession(result));
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> audit(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireView(principal);
        requireConfigured();
        Map<String, Object> session = call(() -> connect.get(sourceTenantId(principal), ref));
        requireParty(principal, session);
        return call(() -> connect.audit(sourceTenantId(principal), ref, sourceUserId(principal)));
    }

    // ── helpers ──

    private void requireParty(UserPrincipal principal, Map<String, Object> session) {
        String me = sourceUserId(principal);
        if (!me.equals(string(session.get("requesterSourceUserId")))
                && !me.equals(string(session.get("employeeSourceUserId")))) {
            throw new RemoteException("forbidden", HttpStatus.FORBIDDEN);
        }
    }

    private void requireEmployee(UserPrincipal principal, Map<String, Object> session) {
        if (!sourceUserId(principal).equals(string(session.get("employeeSourceUserId")))) {
            throw new RemoteException("forbidden", HttpStatus.FORBIDDEN);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }

    private static Map<String, Object> unwrapSession(Map<String, Object> result) {
        Object s = result.get("session");
        return s instanceof Map<?, ?> ? cast(s) : result;
    }

    private void applyRemote(HrmsConnectRemoteSession row, Map<String, Object> remote) {
        Map<String, Object> s = unwrapSession(remote);
        row.setSyncStatus(HrmsConnectRemoteSession.SYNC_SYNCED);
        row.setConnectStatus(string(s.get("status")));
        row.setViewStatus(string(s.get("viewStatus")));
        row.setControlStatus(string(s.get("controlStatus")));
        row.setConnectMeetingId(string(s.get("connectMeetingId")));
        row.setLastError(null);
    }

    private void syncLocal(UserPrincipal principal, String ref, Map<String, Object> remote) {
        sessions.findByExternalRef(ref)
                .filter(r -> principal.getOrganisationId().equals(r.getOrganisationId()))
                .ifPresent(row -> {
                    applyRemote(row, remote);
                    sessions.save(row);
                });
    }

    private Map<String, Object> call(java.util.function.Supplier<Map<String, Object>> supplier) {
        try {
            return supplier.get();
        } catch (ConnectRemoteClient.ConnectRemoteException ex) {
            throw mapConnect(ex);
        }
    }

    private RemoteException mapConnect(ConnectRemoteClient.ConnectRemoteException ex) {
        int status = ex.getStatus();
        HttpStatus http = HttpStatus.resolve(status);
        if (http == null) {
            http = HttpStatus.BAD_GATEWAY;
        }
        String code = ex.getCode();
        if (status == 503 && "CONNECT_UNAVAILABLE".equals(code)) {
            code = "connect_unavailable";
        }
        return new RemoteException(code, http);
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
