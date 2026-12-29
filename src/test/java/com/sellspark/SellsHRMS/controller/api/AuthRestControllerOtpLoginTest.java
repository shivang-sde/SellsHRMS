package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.LoginRequest;
import com.sellspark.SellsHRMS.service.AccessService;
import com.sellspark.SellsHRMS.service.AuthService;
import com.sellspark.SellsHRMS.service.SuperAdminService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.auth.LoginOtpAuthenticationService;
import com.sellspark.SellsHRMS.service.auth.OtpService;

@ExtendWith(MockitoExtension.class)
class AuthRestControllerOtpLoginTest {

    private static final Long USER_ID = 17L;
    private static final Long ORGANISATION_ID = 29L;

    @Mock
    private AuthService authService;
    @Mock
    private SuperAdminService superAdminService;
    @Mock
    private UserService userService;
    @Mock
    private AccessService accessService;
    @Mock
    private LoginOtpAuthenticationService loginOtpAuthenticationService;
    @Mock
    private OtpService otpService;

    private AuthRestController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new AuthRestController(authService, superAdminService, userService,
                accessService, loginOtpAuthenticationService, otpService);
        principal = UserPrincipal.builder()
                .id(USER_ID)
                .email("person@example.test")
                .systemRole("EMPLOYEE")
                .organisationId(ORGANISATION_ID)
                .active(true)
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void otpRequiredLoginLeavesNoAuthenticatedContextOrChallengeIdInResponse() {
        when(authService.verifyPassword("person@example.test", "password")).thenReturn(principal);
        when(loginOtpAuthenticationService.isOtpRequired(principal)).thenReturn(true);
        when(loginOtpAuthenticationService.initiate(principal)).thenReturn(
                new OtpService.LoginOtpIssue("internal-challenge", "004219",
                        LocalDateTime.now().plusMinutes(5), LocalDateTime.now().plusMinutes(10),
                        LocalDateTime.now().plusSeconds(60)));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("previous-user", "credentials"));
        MockHttpServletRequest request = new MockHttpServletRequest();

        ResponseEntity<?> response = controller.login(
                LoginRequest.builder().email("person@example.test").password("password").build(),
                request);

        assertTrue(response.getStatusCode().is2xxSuccessful());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(request.getSession(false).getAttribute("PENDING_LOGIN_CHALLENGE") != null);
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertTrue(Boolean.TRUE.equals(body.get("otpRequired")));
        assertFalse(body.containsKey("challengeId"));
        assertFalse(body.containsValue("internal-challenge"));
        assertFalse(body.containsValue("004219"));
        verify(authService, never()).authenticateVerifiedUser(USER_ID, request);
    }

    @Test
    void otpLoginPreservesDesktopBinding() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new org.springframework.mock.web.MockHttpSession());
        request.getSession().setAttribute("CONNECT_DESKTOP_ATTEMPT_ID", "att1");
        when(authService.verifyPassword("person@example.test", "password")).thenReturn(principal);
        when(loginOtpAuthenticationService.isOtpRequired(principal)).thenReturn(true);
        when(loginOtpAuthenticationService.initiate(principal)).thenReturn(
                new OtpService.LoginOtpIssue("internal-challenge", "004219",
                        LocalDateTime.now().plusMinutes(5), LocalDateTime.now().plusMinutes(10),
                        LocalDateTime.now().plusSeconds(60)));

        ResponseEntity<?> response = controller.login(
                LoginRequest.builder().email("person@example.test").password("password").build(),
                request);

        assertTrue(response.getStatusCode().is2xxSuccessful());
        org.junit.jupiter.api.Assertions.assertEquals("att1",
                request.getSession(false).getAttribute("CONNECT_DESKTOP_ATTEMPT_ID"));
    }

    @Test
    void otpLoginDropsDesktopBindingForDifferentAccount() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new org.springframework.mock.web.MockHttpSession());
        request.getSession().setAttribute("USER_ID", 999L);
        request.getSession().setAttribute("CONNECT_DESKTOP_ATTEMPT_ID", "att1");
        when(authService.verifyPassword("person@example.test", "password")).thenReturn(principal);
        when(loginOtpAuthenticationService.isOtpRequired(principal)).thenReturn(true);
        when(loginOtpAuthenticationService.initiate(principal)).thenReturn(
                new OtpService.LoginOtpIssue("internal-challenge", "004219",
                        LocalDateTime.now().plusMinutes(5), LocalDateTime.now().plusMinutes(10),
                        LocalDateTime.now().plusSeconds(60)));

        ResponseEntity<?> response = controller.login(
                LoginRequest.builder().email("person@example.test").password("password").build(),
                request);

        assertTrue(response.getStatusCode().is2xxSuccessful());
        org.junit.jupiter.api.Assertions.assertNull(
                request.getSession(false).getAttribute("CONNECT_DESKTOP_ATTEMPT_ID"));
    }
}
