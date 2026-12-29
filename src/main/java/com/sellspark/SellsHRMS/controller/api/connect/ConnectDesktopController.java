package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.service.connect.ConnectDesktopClient;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;
import com.sellspark.SellsHRMS.service.connect.SignedConnectHandoffToken;

import java.util.Optional;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class ConnectDesktopController {

    private static final Logger log = LoggerFactory.getLogger(ConnectDesktopController.class);
    private static final String SESSION_ATTEMPT_ID = "CONNECT_DESKTOP_ATTEMPT_ID";
    private static final String SESSION_STATE = "CONNECT_DESKTOP_STATE";
    private static final String SESSION_SOURCE = "CONNECT_DESKTOP_SOURCE";

    private final ConnectDesktopClient desktopClient;
    private final Optional<ConnectHandoffTokenSigner> tokenSigner;

    /**
     * Begin: unauthenticated or pre-auth. Accepts desktopAuth + desktopState from browser.
     * Calls Connect verify-attempt, stores binding in session.
     */
    @PostMapping("/api/hrms/connect-desktop/begin")
    public ResponseEntity<?> begin(@RequestBody Map<String, Object> body, HttpSession session) {
        String attemptId = str(body.get("desktopAuth"));
        String state = str(body.get("desktopState"));
        String source = "HRMS";
        if (attemptId == null || state == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "missing_fields"));
        }
        try {
            Map<String, Object> res = desktopClient.verifyAttempt(attemptId, state, source);
            if (!Boolean.TRUE.equals(res.get("valid"))) {
                return ResponseEntity.status(400).body(Map.of("error", "invalid_attempt"));
            }
            session.setAttribute(SESSION_ATTEMPT_ID, attemptId);
            session.setAttribute(SESSION_STATE, state);
            session.setAttribute(SESSION_SOURCE, source);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (ConnectDesktopClient.ConnectDesktopException ex) {
            log.warn("connect-desktop begin failed code={}", ex.getCode());
            return ResponseEntity.status(ex.getStatus()).body(Map.of("error", ex.getCode()));
        }
    }

    /**
     * Authorize: authenticated. Reads binding from session, signs handoff token,
     * calls Connect complete, returns callbackUrl.
     */
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/api/hrms/connect-desktop/authorize")
    public ResponseEntity<?> authorize(@AuthenticationPrincipal UserPrincipal principal,
                                      @RequestBody Map<String, Object> body,
                                      HttpSession session) {
        String attemptId = (String) session.getAttribute(SESSION_ATTEMPT_ID);
        String state = (String) session.getAttribute(SESSION_STATE);
        String userCode = str(body.get("userCode"));
        if (attemptId == null || state == null || userCode == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "missing_binding_or_code"));
        }
        if (principal == null || principal.getId() == null || principal.getOrganisationId() == null) {
            return ResponseEntity.status(401).body(Map.of("error", "unauthenticated"));
        }
        // Sign handoff token
        ConnectHandoffTokenSigner signer = tokenSigner.orElse(null);
        if (signer == null) {
            return ResponseEntity.status(503).body(Map.of("error", "signing_unavailable"));
        }
        SignedConnectHandoffToken signed;
        try {
            signed = signer.sign(principal);
        } catch (Exception ex) {
            log.error("connect-desktop signing failed");
            return ResponseEntity.status(503).body(Map.of("error", "signing_unavailable"));
        }
        try {
            Map<String, Object> res = desktopClient.complete(attemptId, state, userCode, signed.token());
            String code = (String) res.get("code");
            if (code == null) {
                return ResponseEntity.status(500).body(Map.of("error", "no_code_returned"));
            }
            String callbackUrl = "allatone-connect://auth/callback?code=" + code + "&state=" + state;
            // clear binding
            session.removeAttribute(SESSION_ATTEMPT_ID);
            session.removeAttribute(SESSION_STATE);
            session.removeAttribute(SESSION_SOURCE);
            return ResponseEntity.ok(Map.of("callbackUrl", callbackUrl));
        } catch (ConnectDesktopClient.ConnectDesktopException ex) {
            log.warn("connect-desktop complete failed code={}", ex.getCode());
            return ResponseEntity.status(ex.getStatus()).body(Map.of("error", ex.getCode()));
        }
    }

    private static String str(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }
}
