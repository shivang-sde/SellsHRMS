package com.sellspark.SellsHRMS.controller.api.connect;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.service.connect.ConnectDesktopClient;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;

class ConnectDesktopControllerTest {

    private static KeyPair keyPair;
    private MockMvc mockMvc;
    private ConnectDesktopClient desktopClient;
    private MockHttpSession session;

    @BeforeAll
    static void gen() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        keyPair = g.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        desktopClient = mock(ConnectDesktopClient.class);
        ConnectHandoffTokenSigner signer = new ConnectHandoffTokenSigner((RSAPrivateKey) keyPair.getPrivate(), "kid");
        ConnectDesktopController controller = new ConnectDesktopController(desktopClient, java.util.Optional.of(signer));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        UserPrincipal p = UserPrincipal.builder().id(7L).organisationId(10L).systemRole("ORG_ADMIN").email("a@b.com").active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(p, null, List.of(new SimpleGrantedAuthority("ORG_ADMIN"))));
        session = new MockHttpSession();
    }

    @Test
    void beginCallsVerifyAttempt() throws Exception {
        when(desktopClient.verifyAttempt(any(), any(), any())).thenReturn(Map.of("valid", true, "expiresInSeconds", 600));
        mockMvc.perform(post("/api/hrms/connect-desktop/begin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desktopAuth\":\"att1\",\"desktopState\":\"st1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
    }

    @Test
    void beginRejectsMissing() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-desktop/begin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authorizeWithoutBindingRejects() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-desktop/authorize")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userCode\":\"AAAA-BBBB\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authorizeReturnsCallbackUrl() throws Exception {
        when(desktopClient.verifyAttempt(any(), any(), any())).thenReturn(Map.of("valid", true, "expiresInSeconds", 600));
        when(desktopClient.complete(any(), any(), any(), any())).thenReturn(Map.of("code", "opaque-code", "success", true));
        mockMvc.perform(post("/api/hrms/connect-desktop/begin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desktopAuth\":\"att1\",\"desktopState\":\"st1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/hrms/connect-desktop/authorize")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userCode\":\"AAAA-BBBB\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.callbackUrl").value("allatone-connect://auth/callback?code=opaque-code&state=st1"));
    }
}
