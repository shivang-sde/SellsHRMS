package com.sellspark.SellsHRMS.service.connect;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.HrmsConnectMeeting;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HrmsConnectMeetingRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * HRMS-native Meet behaviour (Phase 5.5). HRMS authenticates the user, checks
 * the organisation is active, applies the role policy, and only then calls
 * Connect with the server-side service credential. Identity is always the
 * authenticated principal: {@code sourceUserId = String(hrmsUserId)} and
 * {@code sourceTenantId} is bound by the tenant-scoped credential. Client
 * supplied identifiers are never used.
 */
@Service
public class ConnectMeetService {

    private static final Logger log = LoggerFactory.getLogger(ConnectMeetService.class);
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    public static class MeetException extends RuntimeException {
        private final String code;
        private final HttpStatus status;

        public MeetException(String code, HttpStatus status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String getCode() {
            return code;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }

    private final HrmsConnectMeetingRepository meetings;
    private final OrganisationRepository organisations;
    private final ConnectMeetClient connect;

    public ConnectMeetService(HrmsConnectMeetingRepository meetings,
            OrganisationRepository organisations, ConnectMeetClient connect) {
        this.meetings = meetings;
        this.organisations = organisations;
        this.connect = connect;
    }

    public boolean canManage(UserPrincipal principal) {
        if (principal == null) {
            return false;
        }
        // HRMS principals carry the system role as a field; authorities vary by
        // login path (form login adds permission codes, /api/auth/login adds the
        // system role). Accept either, never both-wrong: EMPLOYEE never passes.
        String systemRole = principal.getSystemRole();
        if ("ORG_ADMIN".equals(systemRole) || "SUPER_ADMIN".equals(systemRole)) {
            return true;
        }
        return principal.getAuthorities() != null
                && principal.getAuthorities().stream()
                        .anyMatch(a -> "ORG_ADMIN".equals(a.getAuthority()) || "SUPER_ADMIN".equals(a.getAuthority()));
    }

    /** Fail-closed eligibility, mirroring the handoff service. */
    private void requireEligible(UserPrincipal principal) {
        if (principal == null || principal.getId() == null || principal.getOrganisationId() == null) {
            throw new MeetException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
        if (!principal.isActive()) {
            throw new MeetException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
        Organisation org = organisations.findById(principal.getOrganisationId()).orElse(null);
        if (org == null || !Boolean.TRUE.equals(org.getIsActive())) {
            throw new MeetException("principal_ineligible", HttpStatus.FORBIDDEN);
        }
    }

    private void requireConfigured() {
        if (!connect.configured()) {
            throw new MeetException("connect_unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static String sourceUserId(UserPrincipal principal) {
        return String.valueOf(principal.getId());
    }

    /** The tenant sent to Connect is always the authenticated principal's organisation. */
    private static String sourceTenantId(UserPrincipal principal) {
        return String.valueOf(principal.getOrganisationId());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(UserPrincipal principal, String status) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> remote;
        try {
            remote = connect.listMeetings(sourceTenantId(principal), sourceUserId(principal), status);
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
        List<Object> result = new ArrayList<>();
        Object listObj = remote.get("meetings");
        if (listObj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> meeting = (Map<String, Object>) m;
                    result.add(meeting);
                }
            }
        }
        // Pending/failed local creates stay visible for retry.
        for (HrmsConnectMeeting local : meetings
                .findByOrganisationIdAndSyncStatusInOrderByCreatedAtDesc(principal.getOrganisationId(),
                        List.of(HrmsConnectMeeting.SYNC_PENDING, HrmsConnectMeeting.SYNC_FAILED))) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("externalMeetingRef", local.getExternalRef());
            row.put("title", local.getTitle());
            row.put("status", "pending_sync");
            row.put("localSyncStatus", local.getSyncStatus());
            row.put("lastError", local.getLastError());
            row.put("startsAt", local.getStartsAt() == null ? null : local.getStartsAt().format(ISO));
            row.put("durationMin", local.getDurationMin());
            row.put("timezone", local.getTimezone());
            row.put("mine", principal.getId().equals(local.getCreatedByUserId()));
            result.add(0, row);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("meetings", result);
        out.put("canCreate", canManage(principal));
        return out;
    }

    @Transactional
    public Map<String, Object> create(UserPrincipal principal, Map<String, Object> input) {
        requireEligible(principal);
        if (!canManage(principal)) {
            throw new MeetException("forbidden", HttpStatus.FORBIDDEN);
        }
        requireConfigured();

        String title = string(input.get("title"));
        if (title == null || title.isBlank() || title.trim().length() < 2 || title.trim().length() > 200) {
            throw new MeetException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        String description = string(input.get("description"));
        String startsAt = string(input.get("startsAt"));
        String timezone = string(input.get("timezone"));
        if (timezone == null || timezone.isBlank()) {
            timezone = "Asia/Kolkata";
        }
        int durationMin = 30;
        Object dur = input.get("durationMin");
        if (dur instanceof Number n) {
            durationMin = n.intValue();
        } else if (dur != null) {
            try {
                durationMin = Integer.parseInt(String.valueOf(dur));
            } catch (NumberFormatException ex) {
                throw new MeetException("invalid_request", HttpStatus.BAD_REQUEST);
            }
        }
        if (durationMin < 5 || durationMin > 600) {
            throw new MeetException("invalid_request", HttpStatus.BAD_REQUEST);
        }

        String ref = "HRMS-MEET-" + UUID.randomUUID();
        HrmsConnectMeeting row = HrmsConnectMeeting.builder()
                .organisationId(principal.getOrganisationId())
                .createdByUserId(principal.getId())
                .externalRef(ref)
                .title(title.trim())
                .description(description != null && description.length() > 2000 ? description.substring(0, 2000) : description)
                .startsAt(parseLocal(startsAt))
                .durationMin(durationMin)
                .timezone(timezone)
                .syncStatus(HrmsConnectMeeting.SYNC_PENDING)
                .version(0)
                .build();
        meetings.save(row);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("externalMeetingRef", ref);
        body.put("title", row.getTitle());
        if (row.getDescription() != null) {
            body.put("description", row.getDescription());
        }
        if (startsAt != null && !startsAt.isBlank()) {
            body.put("startsAt", startsAt);
        }
        body.put("durationMin", durationMin);
        body.put("timezone", timezone);
        body.put("allowGuests", Boolean.TRUE.equals(input.get("allowGuests")));
        body.put("waitingRoom", input.get("waitingRoom") == null || Boolean.TRUE.equals(input.get("waitingRoom")));
        body.put("sourceUserId", sourceUserId(principal));

        try {
            Map<String, Object> created = connect.createMeeting(sourceTenantId(principal), body);
            applyRemote(row, created);
            meetings.save(row);
            Map<String, Object> out = new LinkedHashMap<>(created);
            out.put("localSyncStatus", row.getSyncStatus());
            return out;
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            row.setSyncStatus(HrmsConnectMeeting.SYNC_FAILED);
            row.setLastError(ex.getCode());
            meetings.save(row);
            log.warn("connect-meet create failed userId={} orgId={} code={}",
                    principal.getId(), principal.getOrganisationId(), ex.getCode());
            throw mapConnect(ex);
        }
    }

    @Transactional
    public Map<String, Object> retrieve(UserPrincipal principal, String ref) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> remote;
        try {
            remote = connect.getMeeting(sourceTenantId(principal), ref);
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
        String code = string(remote.get("meetingCode"));
        if (code != null && !code.isBlank()) {
            meetings.findByExternalRef(ref)
                    .filter(r -> principal.getOrganisationId().equals(r.getOrganisationId()))
                    .filter(r -> HrmsConnectMeeting.SYNC_SYNCED.equals(r.getSyncStatus()))
                    .filter(r -> r.getMeetingCode() == null || r.getMeetingCode().isBlank())
                    .ifPresent(row -> {
                        // Read-only resolution of legacy rows: store the existing
                        // Connect meeting code, never create another meeting.
                        row.setMeetingCode(code);
                        meetings.save(row);
                    });
        }
        return remote;
    }

    @Transactional
    public Map<String, Object> cancel(UserPrincipal principal, String ref) {
        requireEligible(principal);
        if (!canManage(principal)) {
            throw new MeetException("forbidden", HttpStatus.FORBIDDEN);
        }
        requireConfigured();
        try {
            Map<String, Object> result = connect.cancelMeeting(sourceTenantId(principal), ref, sourceUserId(principal));
            syncLocal(principal, ref, result);
            return result;
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
    }

    @Transactional
    public Map<String, Object> end(UserPrincipal principal, String ref) {
        requireEligible(principal);
        if (!canManage(principal)) {
            throw new MeetException("forbidden", HttpStatus.FORBIDDEN);
        }
        requireConfigured();
        try {
            Map<String, Object> result = connect.endMeeting(sourceTenantId(principal), ref, sourceUserId(principal));
            syncLocal(principal, ref, result);
            return result;
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> searchEmployees(UserPrincipal principal, String query) {
        requireEligible(principal);
        requireConfigured();
        try {
            Map<String, Object> remote = connect.searchEmployees(sourceTenantId(principal), query);
            // Keep Connect principal ids out of the HRMS-facing response: they
            // are internal identity material, not display identity.
            Object employees = remote.get("employees");
            if (employees instanceof List<?> list) {
                List<Map<String, Object>> safe = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> row = new LinkedHashMap<>((Map<String, Object>) m);
                        row.remove("principalId");
                        safe.add(row);
                    }
                }
                remote = new LinkedHashMap<>(remote);
                remote.put("employees", safe);
            }
            return remote;
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
    }

    @Transactional
    public Map<String, Object> invite(UserPrincipal principal, String ref, String participantSourceUserId) {
        requireEligible(principal);
        if (!canManage(principal)) {
            throw new MeetException("forbidden", HttpStatus.FORBIDDEN);
        }
        requireConfigured();
        if (participantSourceUserId == null || participantSourceUserId.isBlank()) {
            throw new MeetException("invalid_request", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        body.put("externalInvitationRef", "HRMS-MEET-INVITE-" + java.util.UUID.randomUUID());
        body.put("participantType", "internal");
        body.put("participantSourceUserId", participantSourceUserId.trim());
        try {
            return connect.inviteParticipant(sourceTenantId(principal), ref, body);
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> joinToken(UserPrincipal principal, String ref, String device) {
        requireEligible(principal);
        requireConfigured();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceUserId", sourceUserId(principal));
        if (device != null && !device.isBlank()) {
            body.put("device", device);
        }
        try {
            return connect.joinToken(sourceTenantId(principal), ref, body);
        } catch (ConnectMeetClient.ConnectMeetException ex) {
            throw mapConnect(ex);
        }
    }

    @Transactional
    public Map<String, Object> retrySync(UserPrincipal principal, String ref) {
        requireEligible(principal);
        if (!canManage(principal)) {
            throw new MeetException("forbidden", HttpStatus.FORBIDDEN);
        }
        requireConfigured();
        HrmsConnectMeeting row = meetings.findByExternalRef(ref)
                .filter(r -> principal.getOrganisationId().equals(r.getOrganisationId()))
                .orElseThrow(() -> new MeetException("not_found", HttpStatus.NOT_FOUND));
        if (!HrmsConnectMeeting.SYNC_SYNCED.equals(row.getSyncStatus())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("externalMeetingRef", row.getExternalRef());
            body.put("title", row.getTitle());
            if (row.getDescription() != null) {
                body.put("description", row.getDescription());
            }
            if (row.getStartsAt() != null) {
                body.put("startsAt", row.getStartsAt().atZone(ZoneId.of(row.getTimezone())).toInstant().toString());
            }
            body.put("durationMin", row.getDurationMin());
            body.put("timezone", row.getTimezone());
            body.put("sourceUserId", sourceUserId(principal));
            try {
                Map<String, Object> created = connect.createMeeting(sourceTenantId(principal), body);
                applyRemote(row, created);
                meetings.save(row);
                Map<String, Object> out = new LinkedHashMap<>(created);
                out.put("localSyncStatus", row.getSyncStatus());
                return out;
            } catch (ConnectMeetClient.ConnectMeetException ex) {
                row.setSyncStatus(HrmsConnectMeeting.SYNC_FAILED);
                row.setLastError(ex.getCode());
                meetings.save(row);
                throw mapConnect(ex);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("externalMeetingRef", row.getExternalRef());
        out.put("status", row.getConnectStatus());
        out.put("localSyncStatus", row.getSyncStatus());
        return out;
    }

    private void applyRemote(HrmsConnectMeeting row, Map<String, Object> remote) {
        row.setSyncStatus(HrmsConnectMeeting.SYNC_SYNCED);
        row.setConnectStatus(string(remote.get("status")));
        row.setConnectMeetingId(string(remote.get("connectMeetingId")));
        row.setMeetingCode(string(remote.get("meetingCode")));
        row.setLastError(null);
        Object version = remote.get("version");
        if (version instanceof Number n) {
            row.setVersion(n.intValue());
        }
    }

    private void syncLocal(UserPrincipal principal, String ref, Map<String, Object> remote) {
        meetings.findByExternalRef(ref)
                .filter(r -> principal.getOrganisationId().equals(r.getOrganisationId()))
                .ifPresent(row -> {
                    applyRemote(row, remote);
                    meetings.save(row);
                });
    }

    private MeetException mapConnect(ConnectMeetClient.ConnectMeetException ex) {
        int status = ex.getStatus();
        HttpStatus http = HttpStatus.resolve(status);
        if (http == null) {
            http = HttpStatus.BAD_GATEWAY;
        }
        String code = ex.getCode();
        if (status == 503 && "CONNECT_UNAVAILABLE".equals(code)) {
            code = "connect_unavailable";
        }
        return new MeetException(code, http);
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static LocalDateTime parseLocal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, ISO);
        } catch (Exception ex) {
            try {
                return LocalDateTime.ofInstant(java.time.Instant.parse(value), ZoneId.of("Asia/Kolkata"));
            } catch (Exception ignored) {
                throw new MeetException("invalid_request", HttpStatus.BAD_REQUEST);
            }
        }
    }
}
