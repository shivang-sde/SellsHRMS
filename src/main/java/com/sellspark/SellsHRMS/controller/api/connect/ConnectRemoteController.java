package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.service.connect.ConnectRemoteService;

/**
 * HRMS-native Remote Desk API (Phase 5.6). Every route requires an
 * authenticated principal; the service then enforces eligibility and the
 * separate {@code remote.view} / {@code remote.control} permissions, and
 * Connect independently enforces its service scopes and session state.
 * Identity always comes from the authenticated principal, never the body.
 */
@RestController
@RequestMapping("/api/hrms/remote")
public class ConnectRemoteController {

    private final ConnectRemoteService service;

    public ConnectRemoteController(ConnectRemoteService service) {
        this.service = service;
    }

    @GetMapping("/eligible")
    public ResponseEntity<Map<String, Object>> eligible(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(service.eligible(principal));
    }

    @GetMapping("/sessions")
    public ResponseEntity<Map<String, Object>> listMine(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(service.listMine(principal));
    }

    @PostMapping("/sessions")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal, body));
    }

    @GetMapping("/sessions/{ref}")
    public ResponseEntity<Map<String, Object>> retrieve(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.retrieve(principal, ref));
    }

    @PostMapping("/sessions/{ref}/view-token")
    public ResponseEntity<Map<String, Object>> viewToken(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody(required = false) Map<String, Object> body) {
        return ResponseEntity.ok(service.viewToken(principal, ref, deviceOf(body)));
    }

    @PostMapping("/sessions/{ref}/presenter-token")
    public ResponseEntity<Map<String, Object>> presenterToken(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody(required = false) Map<String, Object> body) {
        return ResponseEntity.ok(service.presenterToken(principal, ref, deviceOf(body)));
    }

    @PostMapping("/sessions/{ref}/control-request")
    public ResponseEntity<Map<String, Object>> requestControl(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.requestControl(principal, ref));
    }

    @PostMapping("/sessions/{ref}/control-token")
    public ResponseEntity<Map<String, Object>> controlToken(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody(required = false) Map<String, Object> body) {
        return ResponseEntity.ok(service.controlToken(principal, ref, deviceOf(body)));
    }

    /** Employee consent decision: {access: view|control, decision: accept|reject|withdraw}. */
    @PostMapping("/sessions/{ref}/consent")
    public ResponseEntity<Map<String, Object>> consent(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody Map<String, Object> body) {
        String access = body == null ? null : string(body.get("access"));
        String decision = body == null ? null : string(body.get("decision"));
        return ResponseEntity.ok(service.consent(principal, ref, access, decision));
    }

    @PostMapping("/sessions/{ref}/device-disconnected")
    public ResponseEntity<Map<String, Object>> deviceDisconnected(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.deviceDisconnected(principal, ref));
    }

    @PostMapping("/sessions/{ref}/end")
    public ResponseEntity<Map<String, Object>> end(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.end(principal, ref));
    }

    @PostMapping("/sessions/{ref}/terminate")
    public ResponseEntity<Map<String, Object>> terminate(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? null : string(body.get("reason"));
        return ResponseEntity.ok(service.terminate(principal, ref, reason));
    }

    @GetMapping("/sessions/{ref}/audit")
    public ResponseEntity<Map<String, Object>> audit(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String ref) {
        return ResponseEntity.ok(service.audit(principal, ref));
    }

    private static String deviceOf(Map<String, Object> body) {
        return body == null ? null : string(body.get("device"));
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
