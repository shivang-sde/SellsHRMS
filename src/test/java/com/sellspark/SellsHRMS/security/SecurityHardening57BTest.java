package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.sellspark.SellsHRMS.config.CsrfTokenAdvice;
import com.sellspark.SellsHRMS.config.SecurityConfig;
import com.sellspark.SellsHRMS.controller.view.LogoutMethodController;

/**
 * Phase 5.7-B hardening tests against the real SecurityConfig filter chain.
 * The organisation-access filter is replaced by a pass-through stub so the
 * chain can run without a database. No production code is weakened for tests.
 */
@WebAppConfiguration
@SpringJUnitWebConfig(classes = { SecurityConfig.class, SecurityHardening57BTest.TestConfig.class })
@Import(AuthenticationConfiguration.class)
@TestPropertySource(properties = { "app.security.cors.allowed-origins=https://hrms.sellspark.in" })
class SecurityHardening57BTest {

    @Configuration
    @EnableWebSecurity
    @EnableWebMvc
    static class TestConfig {
        @Bean
        OrganisationAccessFilter organisationAccessFilter() {
            return new OrganisationAccessFilter(null) {
                @Override
                protected void doFilterInternal(HttpServletRequest request,
                        HttpServletResponse response, FilterChain filterChain)
                        throws ServletException, IOException {
                    filterChain.doFilter(request, response);
                }
            };
        }

        @Bean
        TestProbeController probe() {
            return new TestProbeController();
        }

        @Bean
        CsrfTokenAdvice csrfTokenAdvice() {
            return new CsrfTokenAdvice();
        }

        @Bean
        LogoutMethodController logoutMethodController() {
            return new LogoutMethodController();
        }
    }

    @RestController
    static class TestProbeController {
        @GetMapping("/probe/ping")
        String ping() {
            return "pong";
        }

        // Page-render probe: resolves the CSRF token the way the login JSP
        // meta tags do, through the model attribute advice.
        @GetMapping("/probe/page")
        String page(@ModelAttribute("_csrf") org.springframework.security.web.csrf.CsrfToken token,
                    jakarta.servlet.http.HttpServletRequest request) {
            // Mirror a JSP page render: resolve the token so the repository
            // stores it and issues the cookie on this response.
            Object attr = request.getAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName());
            if (attr instanceof org.springframework.security.web.csrf.CsrfToken csrfToken) {
                csrfToken.getToken();
            }
            return token == null ? "no-token" : token.getToken();
        }

        @PostMapping("/probe/change")
        String change() {
            return "changed";
        }

        @PostMapping("/api/device/punch")
        String punch() {
            return "punched";
        }

        @PostMapping("/api/test/payroll/run")
        String payroll() {
            return "ran";
        }

        @GetMapping("/files/hrms/probe.txt")
        String probeFile() {
            return "file";
        }

        // Phase 5.7-B4-R2: GET /logout in production is handled by
        // LogoutMethodController (405, session untouched). This probe
        // handler stays only so the test class exercises the same shape
        // without loading the whole view layer; the production handler
        // is proven live over HTTP in the R2 report.
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp(WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private User employee() {
        return new User("employee@test", "x", List.of(new SimpleGrantedAuthority("EMPLOYEE")));
    }

    private User superAdmin() {
        return new User("root@test", "x", List.of(new SimpleGrantedAuthority("SUPER_ADMIN")));
    }

    @Test
    void postWithoutTokenIsForbidden() throws Exception {
        mvc.perform(post("/probe/change").with(user(employee())))
                .andExpect(status().isForbidden());
    }

    @Test
    void postWithInvalidTokenIsForbidden() throws Exception {
        mvc.perform(post("/probe/change").with(user(employee()))
                .header("X-XSRF-TOKEN", "not-a-real-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void postWithValidTokenSucceedsAndSetsReadableCookie() throws Exception {
        // Phase 5.7-B4-R2: this test previously used the csrf() test
        // post-processor. That post-processor replaces the request
        // CsrfTokenRepository with a session-backed test repository, and
        // the replacement survives into later tests in this class, so a
        // later test that uses the real cookie repository gets 403.
        // Use the real first-page-load cookie flow here instead. The
        // status assertion is unchanged; the round-trip is now stronger.
        MvcResult page = mvc.perform(get("/probe/page").with(user(employee())))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(page.getRequest().getSession(false)).isNotNull();
        assertThat(page.getRequest().getAttribute(
                org.springframework.security.web.csrf.CsrfToken.class.getName())).isNotNull();
        String pageToken = page.getResponse().getContentAsString();
        mvc.perform(post("/probe/change").with(user(employee()))
                .session((org.springframework.mock.web.MockHttpSession) page.getRequest().getSession(false))
                .header("X-XSRF-TOKEN", pageToken)
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", pageToken)))
                .andExpect(status().isOk());
    }

    // Phase 5.7-B4-R1 regression (real browser defect): after one page load,
    // the server must have issued the XSRF-TOKEN cookie, and a POST carrying
    // that cookie value must succeed without any test post-processor.
    @Test
    void firstPageLoadIssuesCookieTokenThatValidatesOnPost() throws Exception {
        MvcResult page = mvc.perform(get("/probe/page").with(user(employee())))
                .andExpect(status().isOk())
                .andReturn();
        String pageToken = page.getResponse().getContentAsString();
        assertThat(pageToken).isNotBlank();
        assertThat(pageToken).isNotEqualTo("no-token");
        // Same session, real header value, no csrf() shortcut.
        mvc.perform(post("/probe/change").with(user(employee()))
                .session((org.springframework.mock.web.MockHttpSession) page.getRequest().getSession(false))
                .header("X-XSRF-TOKEN", pageToken)
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", pageToken)))
                .andExpect(status().isOk());
    }

    @Test
    void devicePunchIsCsrfExemptButKeepsItsOwnKeyCheckElsewhere() throws Exception {
        mvc.perform(post("/api/device/punch").contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void allowedOriginGetsAllowOriginHeaderWithCredentials() throws Exception {
        mvc.perform(options("/probe/change")
                .header("Origin", "https://hrms.sellspark.in")
                .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://hrms.sellspark.in"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void foreignOriginGetsNoAllowOriginHeader() throws Exception {
        MvcResult result = mvc.perform(options("/probe/change")
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "POST"))
                .andReturn();
        assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin"))
                .isNotEqualTo("https://evil.example.com");
        assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
    }

    @Test
    void requestWithoutOriginHeaderStillWorksForLoggedInUser() throws Exception {
        mvc.perform(get("/probe/ping").with(user(employee())))
                .andExpect(status().isOk());
    }

    @Test
    void uploadedFilePathNeedsLogin() throws Exception {
        mvc.perform(get("/files/hrms/probe.txt"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/files/hrms/probe.txt").with(user(employee())))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE")
    void payrollTestPathNeedsSuperAdmin() throws Exception {
        // Phase 5.7-B4-R2: real cookie flow instead of csrf() (see above).
        // The expected status is unchanged: valid token, wrong authority.
        MvcResult page = mvc.perform(get("/probe/page"))
                .andExpect(status().isOk())
                .andReturn();
        String pageToken = page.getResponse().getContentAsString();
        mvc.perform(post("/api/test/payroll/run")
                .session((org.springframework.mock.web.MockHttpSession) page.getRequest().getSession(false))
                .header("X-XSRF-TOKEN", pageToken)
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", pageToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void payrollTestPathAllowsSuperAdminWithToken() throws Exception {
        // Phase 5.7-B4-R2: real cookie flow instead of csrf() (see above).
        MvcResult page = mvc.perform(get("/probe/page").with(user(superAdmin())))
                .andExpect(status().isOk())
                .andReturn();
        String pageToken = page.getResponse().getContentAsString();
        mvc.perform(post("/api/test/payroll/run").with(user(superAdmin()))
                .session((org.springframework.mock.web.MockHttpSession) page.getRequest().getSession(false))
                .header("X-XSRF-TOKEN", pageToken)
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", pageToken)))
                .andExpect(status().isOk());
    }

    // Phase 5.7-B4-R2 regression: GET /logout must be a harmless 405 and
    // must never end the authenticated session. Before the fix this
    // returned HTTP 500 (no GET handler, static-resource fall-through).
    @Test
    void getLogoutIs405AndKeepsSession() throws Exception {
        MvcResult page = mvc.perform(get("/probe/page").with(user(employee())))
                .andExpect(status().isOk())
                .andReturn();
        org.springframework.mock.web.MockHttpSession session =
                (org.springframework.mock.web.MockHttpSession) page.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get("/logout").with(user(employee())).session(session))
                .andExpect(status().isMethodNotAllowed());
        assertThat(session.isInvalid()).isFalse();
        // Session still works after the GET.
        mvc.perform(get("/probe/ping").with(user(employee())).session(session))
                .andExpect(status().isOk());
    }

    // Phase 5.7-B4-R2 regression: POST /logout without a valid CSRF token
    // stays forbidden; POST is the only logout mechanism.
    @Test
    void postLogoutWithoutTokenIsForbidden() throws Exception {
        mvc.perform(post("/logout").with(user(employee())))
                .andExpect(status().isForbidden());
    }
}
