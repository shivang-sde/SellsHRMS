package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.service.connect.ConnectMeetService;

/**
 * HRMS-native Meet API (Phase 5.5). Viewing/joining require only an
 * authenticated, eligible user; create/cancel/end/retry require an
 * organisation administrator authority. Authorization is enforced here and
 * again in the service; identity always comes from the authenticated
 * principal, never from the request body.
 */
@RestController
@RequestMapping("/api/hrms/meet")
public class ConnectMeetController {

    private final ConnectMeetService service;

    public ConnectMeetController(ConnectMeetService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(@AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(service.list(principal, status));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal, body));
    }

    @GetMapping("/employees")
    public ResponseEntity<Map<String, Object>> employees(@AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(service.searchEmployees(principal, query));
    }

    @PostMapping("/{ref}/invitations")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> invite(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody Map<String, Object> body) {
        String participant = body == null ? null : String.valueOf(body.getOrDefault("participantSourceUserId", ""));
        return ResponseEntity.status(HttpStatus.CREATED).body(service.invite(principal, ref, participant));
    }

    @GetMapping("/{ref}")
    public ResponseEntity<Map<String, Object>> retrieve(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.retrieve(principal, ref));
    }

    @PostMapping("/{ref}/join-token")
    public ResponseEntity<Map<String, Object>> joinToken(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody(required = false) Map<String, Object> body) {
        String device = body == null ? null : String.valueOf(body.getOrDefault("device", ""));
        return ResponseEntity.ok(service.joinToken(principal, ref, device));
    }

    @PostMapping("/{ref}/cancel")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> cancel(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.cancel(principal, ref));
    }

    @PostMapping("/{ref}/end")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> end(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.end(principal, ref));
    }

    @PostMapping("/{ref}/retry-sync")
    @PreAuthorize("hasAnyAuthority('ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> retrySync(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.retrySync(principal, ref));
    }
}
