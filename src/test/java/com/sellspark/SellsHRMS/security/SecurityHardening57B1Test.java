package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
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
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.sellspark.SellsHRMS.config.SecurityConfig;
import com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.SuperAdminRepository;
import com.sellspark.SellsHRMS.service.SuperAdminService;
import com.sellspark.SellsHRMS.service.impl.SuperAdminServiceImpl;

/**
 * Phase 5.7-B1 tests against the real SecurityConfig filter chain.
 * The organisation-access filter is replaced by a pass-through stub so the
 * chain can run without a database. No production code is weakened for tests.
 */
@WebAppConfiguration
@SpringJUnitWebConfig(classes = { SecurityConfig.class, SecurityHardening57B1Test.TestConfig.class })
@Import(AuthenticationConfiguration.class)
@TestPropertySource(properties = { "app.security.cors.allowed-origins=https://hrms.sellspark.in" })
class SecurityHardening57B1Test {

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
        B1ProbeController probe() {
            return new B1ProbeController();
        }
    }

    @RestController
    static class B1ProbeController {
        @GetMapping("/probe/ping")
        String ping() {
            return "pong";
        }

        @PostMapping("/probe/change")
        String change() {
            return "changed";
        }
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

    // --- Task 2: GET logout must not end a session ---

    @Test
    void getLogoutDoesNotTerminateSession() throws Exception {
        // GET /logout is not a logout request anymore. With a logged-in user
        // the request reaches the app (no handler -> 404 in this probe context)
        // and the session must survive: a follow-up authenticated GET still works.
        MvcResult result = mvc.perform(get("/logout").with(user(employee())))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isNotEqualTo(302);
        mvc.perform(get("/probe/ping").with(user(employee())))
                .andExpect(status().isOk());
    }

    @Test
    void postLogoutRequiresCsrf() throws Exception {
        mvc.perform(post("/logout").with(user(employee())))
                .andExpect(status().isForbidden());
    }

    @Test
    void postLogoutWithCsrfLogsOut() throws Exception {
        mvc.perform(post("/logout").with(user(employee())).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/login"));
    }

    // --- Task 3: CORS header consistency ---

    @Test
    void corsPreflightAllowsXsrfHeaderName() throws Exception {
        mvc.perform(options("/probe/change")
                .header("Origin", "https://hrms.sellspark.in")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "X-XSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://hrms.sellspark.in"))
                .andExpect(header().string("Access-Control-Allow-Headers", org.hamcrest.Matchers.containsString("X-XSRF-TOKEN")));
    }

    @Test
    void corsPreflightAllowsCsrfHeaderNameToo() throws Exception {
        mvc.perform(options("/probe/change")
                .header("Origin", "https://hrms.sellspark.in")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "X-CSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Headers", org.hamcrest.Matchers.containsString("X-CSRF-TOKEN")));
    }

    @Test
    void foreignOriginStillRejected() throws Exception {
        MvcResult result = mvc.perform(options("/probe/change")
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "X-XSRF-TOKEN"))
                .andReturn();
        assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
    }

    // --- Task 1 interim guard: first super admin only ---

    @Test
    void superAdminCreateBlockedWhenOneExists() {
        SuperAdminRepository repo = mock(SuperAdminRepository.class);
        when(repo.count()).thenReturn(1L);
        SuperAdminService service = new SuperAdminServiceImpl(repo, mock(OrganisationRepository.class), null);
        assertThatThrownBy(() -> service.create("second@example.com", "pw"))
                .isInstanceOf(SuperAdminAlreadyExistsException.class)
                .hasMessage("Super admin already exists");
    }
}
