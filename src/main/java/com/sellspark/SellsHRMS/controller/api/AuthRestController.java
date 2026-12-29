package com.sellspark.SellsHRMS.controller.api;

import com.sellspark.SellsHRMS.dto.LoginRequest;
import com.sellspark.SellsHRMS.dto.LoginResponse;
import com.sellspark.SellsHRMS.dto.auth.OtpLoginVerificationRequest;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.exception.BootstrapRequestInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenUnavailableException;
import com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException;
import com.sellspark.SellsHRMS.service.AccessService;
import com.sellspark.SellsHRMS.service.AuthService;
import com.sellspark.SellsHRMS.service.SuperAdminService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.auth.LoginOtpAuthenticationService;
import com.sellspark.SellsHRMS.service.auth.OtpService;
import com.sellspark.SellsHRMS.service.auth.PendingLoginChallenge;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthRestController {

    private static final String PENDING_LOGIN_CHALLENGE = "PENDING_LOGIN_CHALLENGE";

    private final AuthService authService;
    private final SuperAdminService superAdminService;
    private final UserService userService;
    private final AccessService accessService;
    private final LoginOtpAuthenticationService loginOtpAuthenticationService;
    private final OtpService otpService;

    // Phase 5.7-B2 (approved Option A): first-super-admin bootstrap.
    // The token is accepted ONLY from the X-HRMS-Bootstrap-Token request
    // header. It is never read from the URL, query, form, or body, and is
    // never logged or returned. There is no session yet, so this endpoint
    // is CSRF-ignored in SecurityConfig like the device-punch endpoint
    // (which has its own header check instead of a session).
    @PostMapping("/register-superadmin")
    public ResponseEntity<?> registerSuperAdmin(
            @RequestHeader(value = "X-HRMS-Bootstrap-Token", required = false) String bootstrapToken,
            @RequestBody LoginRequest request) {
        try {
            var user = superAdminService.createFirstSuperAdmin(
                    request.getEmail(), request.getPassword(), bootstrapToken);
            return ResponseEntity.ok(Map.of("message", "First super admin created"));
        } catch (BootstrapRequestInvalidException e) {
            return ResponseEntity.status(400)
                    .body(Map.of("error", "A valid email and password are required"));
        } catch (BootstrapTokenUnavailableException e) {
            return ResponseEntity.status(503)
                    .body(Map.of("error", "Bootstrap is not available"));
        } catch (BootstrapTokenInvalidException e) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Bootstrap token is invalid"));
        } catch (SuperAdminAlreadyExistsException e) {
            return ResponseEntity.status(403)
                    .body(Map.of("error", "Super admin already exists"));
        }
    }

    // --------------------------
    // LOGIN
    // --------------------------
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        UserPrincipal principal = authService.verifyPassword(request.getEmail(), request.getPassword());

        if (principal == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Invalid email or password"));
        }

        if (loginOtpAuthenticationService.isOtpRequired(principal)) {
            // Preserve the desktop binding across the session invalidation that
            // follows, but only for the same account (or a fresh session). A
            // different account logging in must not inherit a prior binding.
            HttpSession oldSession = httpRequest.getSession(false);
            Long existingUserId = (oldSession != null) ? (Long) oldSession.getAttribute("USER_ID") : null;
            boolean preserveDesktopBinding = (existingUserId == null || existingUserId.equals(principal.getId()));

            java.util.Map<String, Object> preservedDesktopBinding = new java.util.HashMap<>();
            if (preserveDesktopBinding && oldSession != null) {
                for (String k : DESKTOP_BINDING_KEYS) {
                    Object v = oldSession.getAttribute(k);
                    if (v != null) preservedDesktopBinding.put(k, v);
                }
            }

            clearExistingAuthentication(httpRequest);
            var issue = loginOtpAuthenticationService.initiate(principal);
            if (issue == null) {
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Unable to start login verification. Please try again."));
            }
            HttpSession pendingSession = httpRequest.getSession(true);
            if (preserveDesktopBinding) {
                for (java.util.Map.Entry<String, Object> e : preservedDesktopBinding.entrySet()) {
                    pendingSession.setAttribute(e.getKey(), e.getValue());
                }
            }
            pendingSession.setAttribute(PENDING_LOGIN_CHALLENGE,
                    new PendingLoginChallenge(principal.getId(), principal.getOrganisationId(),
                            issue.challengeId(), issue.challengeExpiresAt()));
            return ResponseEntity.ok(Map.of(
                    "otpRequired", true,
                    "maskedEmail", maskEmail(principal.getEmail()),
                    "expiresInSeconds", Math.max(0,
                            java.time.Duration.between(java.time.LocalDateTime.now(), issue.expiresAt()).toSeconds()),
                    "resendAfterSeconds", Math.max(0,
                            java.time.Duration.between(java.time.LocalDateTime.now(),
                                    issue.resendAvailableAt()).toSeconds())));
        }

        // Do not let a desktop binding created for another account survive a
        // login by a different account in the same browser session.
        HttpSession existingSession = httpRequest.getSession(false);
        if (existingSession != null) {
            Long existingUserId = (Long) existingSession.getAttribute("USER_ID");
            if (existingUserId != null && !existingUserId.equals(principal.getId())) {
                for (String k : DESKTOP_BINDING_KEYS) {
                    existingSession.removeAttribute(k);
                }
            }
        }

        principal = authService.authenticateVerifiedUser(principal.getId(), httpRequest);
        if (principal == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Invalid email or password"));
        }
        return ResponseEntity.ok(toLoginResponse(principal, httpRequest.getSession(false)));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<?> verifyLoginOtp(
            @RequestBody OtpLoginVerificationRequest request,
            HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        PendingLoginChallenge challenge = pendingChallenge(session);
        if (challenge == null || !challenge.expiresAt().isAfter(java.time.LocalDateTime.now())) {
            clearPendingChallenge(session, challenge);
            return ResponseEntity.status(401).body(Map.of("error", "Login verification expired. Start again."));
        }

        OtpService.LoginOtpVerification verification = otpService.verifyLoginOtp(
                challenge.userId(), challenge.organisationId(), challenge.challengeId(),
                request != null ? request.getOtpCode() : null);
        if (verification == OtpService.LoginOtpVerification.INVALID) {
            return ResponseEntity.status(401).body(Map.of("error", "Invalid verification code."));
        }
        if (verification == OtpService.LoginOtpVerification.EXPIRED) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Verification code expired. Request a new code."));
        }
        if (verification == OtpService.LoginOtpVerification.LOCKED) {
            clearPendingChallenge(session, challenge);
            return ResponseEntity.status(429)
                    .body(Map.of("error", "Too many attempts. Start login again."));
        }

        if (!loginOtpAuthenticationService.isPendingChallengeValid(challenge)) {
            clearPendingChallenge(session, challenge);
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Login verification is no longer valid. Start again."));
        }

        // Preserve desktop binding across session rotation during OTP completion.
        HttpSession pendingSession = session;
        session.removeAttribute(PENDING_LOGIN_CHALLENGE);
        UserPrincipal principal = loginOtpAuthenticationService.completeAfterOtp(challenge, httpRequest);
        if (principal == null) {
            clearExistingAuthentication(httpRequest);
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Login verification is no longer valid. Start again."));
        }
        HttpSession authenticatedSession = httpRequest.getSession(false);
        if (authenticatedSession != null) {
            authenticatedSession.setAttribute("OrgId", principal.getOrganisationId());
            copyDesktopBinding(pendingSession, authenticatedSession);
        }
        return ResponseEntity.ok(toLoginResponse(principal, authenticatedSession));
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<?> resendLoginOtp(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        PendingLoginChallenge challenge = pendingChallenge(session);
        if (challenge == null || !challenge.expiresAt().isAfter(java.time.LocalDateTime.now())) {
            clearPendingChallenge(session, challenge);
            return ResponseEntity.status(401).body(Map.of("error", "Login verification expired. Start again."));
        }
        if (!loginOtpAuthenticationService.isPendingChallengeValid(challenge)) {
            clearPendingChallenge(session, challenge);
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Login verification is no longer valid. Start again."));
        }

        OtpService.LoginOtpResend resend =
                loginOtpAuthenticationService.resend(challenge);
        return switch (resend.status()) {
            case SENT -> ResponseEntity.ok(Map.of(
                    "message", "A new verification code was sent.",
                    "resendAfterSeconds", 60));
            case COOLDOWN -> ResponseEntity.status(429).body(Map.of(
                    "error", "Please wait before requesting another code.",
                    "retryAfterSeconds", resend.retryAfterSeconds()));
            case RATE_LIMITED -> ResponseEntity.status(429)
                    .body(Map.of("error", "Too many codes requested. Verify the current code or restart later."));
            case EXPIRED -> {
                clearPendingChallenge(session, challenge);
                yield ResponseEntity.status(401).body(Map.of("error", "Login verification expired. Start again."));
            }
            case LOCKED -> {
                clearPendingChallenge(session, challenge);
                yield ResponseEntity.status(429).body(Map.of("error", "Too many attempts. Start login again."));
            }
            case NOT_FOUND -> {
                clearPendingChallenge(session, challenge);
                yield ResponseEntity.status(401).body(Map.of("error", "Login verification expired. Start again."));
            }
        };
    }

    @PostMapping("/otp/cancel")
    public ResponseEntity<?> cancelLoginOtp(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        clearPendingChallenge(session, pendingChallenge(session));
        return ResponseEntity.ok(Map.of("message", "Login cancelled."));
    }

    // --------------------------
    // LOGOUT
    // --------------------------
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpSession session) {
        SecurityContextHolder.clearContext();
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    // --------------------------
    // CHECK SESSION
    // --------------------------
    @GetMapping("/me")
    public ResponseEntity<?> me(HttpSession session) {
        if (session == null || session.getAttribute("USER_ID") == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Not logged in"));
        }

        return ResponseEntity.ok(
                Map.of(
                        "id", session.getAttribute("USER_ID"),
                        "email", session.getAttribute("EMAIL"),
                        "role", session.getAttribute("SYSTEM_ROLE"),
                        "permissions", session.getAttribute("PERMISSIONS"),
                        "modules", session.getAttribute("MODULES")));
    }

    @GetMapping("/check-session")
    @ResponseBody
    public Map<String, Object> checkSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SecurityContext context = SecurityContextHolder.getContext();

        return Map.of(
                "sessionExists", session != null,
                // Phase 5.7-B: never return the raw session id to the browser.
                "authPrincipal",
                context.getAuthentication() != null ? context.getAuthentication().getPrincipal() : null,
                "authorities",
                context.getAuthentication() != null ? context.getAuthentication().getAuthorities() : null);
    }

    @PostMapping("/refresh-session")
    public ResponseEntity<Void> refreshSessionModules(HttpSession session) {
        Long userId = (Long) session.getAttribute("USER_ID");
        List<String> modules = accessService.getModuleCodesForUser(userId);
        session.setAttribute("MODULES", modules);
        return ResponseEntity.ok().build();
    }

    private LoginResponse toLoginResponse(UserPrincipal principal, HttpSession session) {
        if (session != null) {
            session.setAttribute("OrgId", principal.getOrganisationId());
        }
        return LoginResponse.builder()
                .id(principal.getId())
                .email(principal.getEmail())
                .systemRole(principal.getSystemRole())
                .organisationId(principal.getOrganisationId())
                .permissions(principal.getPermissions())
                .modules(null)
                .build();
    }

    private void clearExistingAuthentication(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
    }

    private static final String[] DESKTOP_BINDING_KEYS = {
            "CONNECT_DESKTOP_ATTEMPT_ID", "CONNECT_DESKTOP_STATE", "CONNECT_DESKTOP_SOURCE" };

    private void copyDesktopBinding(HttpSession from, HttpSession to) {
        if (from == null || to == null || from == to) return;
        for (String k : DESKTOP_BINDING_KEYS) {
            Object v = from.getAttribute(k);
            if (v != null) to.setAttribute(k, v);
        }
    }

    private PendingLoginChallenge pendingChallenge(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(PENDING_LOGIN_CHALLENGE);
        return value instanceof PendingLoginChallenge challenge ? challenge : null;
    }

    private void clearPendingChallenge(HttpSession session, PendingLoginChallenge challenge) {
        if (challenge != null) {
            otpService.cancelLoginOtp(
                    challenge.userId(), challenge.organisationId(), challenge.challengeId());
            session.removeAttribute(PENDING_LOGIN_CHALLENGE);
            session.invalidate();
            SecurityContextHolder.clearContext();
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "your registered email";
        }
        int at = email.lastIndexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at + 1);
        if (local.length() <= 2) {
            return "*@" + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + domain;
    }

}
