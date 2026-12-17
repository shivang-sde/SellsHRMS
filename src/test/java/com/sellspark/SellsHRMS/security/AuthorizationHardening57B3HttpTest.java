package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.anyOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.sellspark.SellsHRMS.config.SecurityConfig;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.controller.api.OrganisationRestController;
import com.sellspark.SellsHRMS.controller.api.UsersRestController;
import com.sellspark.SellsHRMS.service.OrganisationAdminService;
import com.sellspark.SellsHRMS.service.OrganisationPolicyService;
import com.sellspark.SellsHRMS.service.OrganisationService;
import com.sellspark.SellsHRMS.service.UserService;

// Test-only imports for real service beans created in TestConfig (unused
// directly below; controllers take the UserService/OrganisationService
// interfaces, and the verification mocks are plain interface mocks).
import com.sellspark.SellsHRMS.service.impl.OrganisationServiceImpl;
import com.sellspark.SellsHRMS.service.impl.UserServiceImpl;
import com.sellspark.SellsHRMS.repository.DepartmentRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;

/**
 * Phase 5.7-B3 HTTP tests against the real SecurityConfig filter chain plus
 * method security. The real controllers are used with mocked services, so
 * {@code @PreAuthorize} and the CSRF filter are exercised for real.
 * The organisation-access filter is replaced by a pass-through stub (as in
 * SecurityHardening57B1Test) so no database is needed. Passwords are
 * test-only placeholders.
 *
 * <p>The mocked services are created once in {@link TestConfig} and shared
 * through static holders. Mockito is reset before each test so no stubbing
 * or verification leaks between tests. The verification targets are the
 * SAME mock instances the controllers use, so "service never called" checks
 * are honest.
 */
@WebAppConfiguration
@SpringJUnitWebConfig(classes = { SecurityConfig.class, AuthorizationHardening57B3HttpTest.TestConfig.class })
@Import(AuthenticationConfiguration.class)
@EnableMethodSecurity(prePostEnabled = true)
@TestPropertySource(properties = { "app.security.cors.allowed-origins=https://hrms.sellspark.in" })
class AuthorizationHardening57B3HttpTest {

    static UserService userService;
    static OrganisationService organisationService;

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
        UsersRestController usersController() {
            userService = mock(UserService.class);
            return new UsersRestController(userService);
        }

        @Bean
        OrganisationRestController organisationController() {
            organisationService = mock(OrganisationService.class);
            return new OrganisationRestController(organisationService,
                    mock(OrganisationPolicyService.class), mock(OrganisationAdminService.class));
        }

        @Bean
        BCryptPasswordEncoder encoder() {
            return new BCryptPasswordEncoder();
        }

        // Real service beans so production wiring types stay present. The
        // controllers above use the interface mocks; these beans only prove
        // the real implementations can be constructed.
        @Bean
        UserServiceImpl realUserService() {
            return new UserServiceImpl(mock(UserRepository.class), mock(EmployeeRepository.class),
                    mock(RoleRepository.class), mock(OrganisationRepository.class),
                    new BCryptPasswordEncoder());
        }

        @Bean
        OrganisationServiceImpl realOrganisationService() {
            return new OrganisationServiceImpl(mock(com.sellspark.SellsHRMS.service.OrganisationModuleService.class),
                    mock(OrganisationRepository.class), mock(EmployeeRepository.class),
                    mock(DepartmentRepository.class), mock(OrganisationAdminRepository.class),
                    mock(com.sellspark.SellsHRMS.dto.mapper.DtoMapper.class),
                    mock(UserService.class),
                    mock(OrganisationPolicyService.class));
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp(WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
                .build();
        Mockito.clearInvocations(userService, organisationService);
    }

    @AfterEach
    void clearStubs() {
        Mockito.reset(userService, organisationService);
    }

    private UserPrincipal principal(String email, String systemRole, Long orgId, String... authorities) {
        List<GrantedAuthority> auths = new ArrayList<>();
        for (String a : authorities) {
            auths.add(new SimpleGrantedAuthority(a));
        }
        return UserPrincipal.builder()
                .id(1L).email(email).systemRole(systemRole).organisationId(orgId)
                .authorities(auths).permissions(Set.of(authorities)).active(true).build();
    }

    private static final String RESET_JSON = "{\"userId\":5,\"newPassword\":\"NewPass123!\"}";
    private static final String CREATE_ORG_JSON = "{\"name\":\"New Org\",\"domain\":\"new.example.test\",\"prefix\":\"NEW1\"}";

    // ----- admin reset password -----

    // Anonymous callers are refused before the controller. With form login
    // the chain answers 302 to /login (in a real browser turn). Either 401
    // or a redirect to the login page proves the request was rejected;
    // crucially the service is never called.
    @Test
    void anonymousResetIsRejected() throws Exception {
        var result = mvc.perform(post("/api/users/admin-reset-password")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_JSON).with(csrf()))
                .andReturn();
        int status = result.getResponse().getStatus();
        assertThat(status).satisfiesAnyOf(s -> org.assertj.core.api.Assertions.assertThat(s).isEqualTo(401),
                s -> org.assertj.core.api.Assertions.assertThat(s).isEqualTo(302));
        if (status == 302) {
            assertThat(result.getResponse().getHeader("Location")).contains("/login");
        }
        verify(userService, never()).adminResetPassword(Mockito.any(), Mockito.any());
    }

    @Test
    void employeeResetIsForbiddenByMethodSecurity() throws Exception {
        mvc.perform(post("/api/users/admin-reset-password")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_JSON)
                .with(user(principal("emp@example.test", "EMPLOYEE", 10L, "EMPLOYEE")))
                .with(csrf()))
                .andExpect(status().isForbidden());
        verify(userService, never()).adminResetPassword(Mockito.any(), Mockito.any());
    }

    @Test
    void orgAdminResetReachesService() throws Exception {
        mvc.perform(post("/api/users/admin-reset-password")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_JSON)
                .with(user(principal("admin@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN")))
                .with(csrf()))
                .andExpect(status().isOk());
        verify(userService).adminResetPassword(5L, "NewPass123!");
    }

    @Test
    void superAdminResetReachesService() throws Exception {
        mvc.perform(post("/api/users/admin-reset-password")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_JSON)
                .with(user(principal("root@example.test", "SUPER_ADMIN", 1L, "SUPER_ADMIN")))
                .with(csrf()))
                .andExpect(status().isOk());
        verify(userService).adminResetPassword(5L, "NewPass123!");
    }

    @Test
    void resetWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/users/admin-reset-password")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_JSON)
                .with(user(principal("admin@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN"))))
                .andExpect(status().isForbidden());
        verify(userService, never()).adminResetPassword(Mockito.any(), Mockito.any());
    }

    // ----- organisation create -----

    @Test
    void anonymousOrganisationCreateIsRejected() throws Exception {
        var result = mvc.perform(post("/api/organisation/create")
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_ORG_JSON).with(csrf()))
                .andReturn();
        int status = result.getResponse().getStatus();
        assertThat(status).satisfiesAnyOf(s -> org.assertj.core.api.Assertions.assertThat(s).isEqualTo(401),
                s -> org.assertj.core.api.Assertions.assertThat(s).isEqualTo(302));
        if (status == 302) {
            assertThat(result.getResponse().getHeader("Location")).contains("/login");
        }
        verify(organisationService, never()).createBySuperAdmin(Mockito.any());
        verify(organisationService, never()).create(Mockito.any());
    }

    @Test
    void employeeOrganisationCreateIsForbidden() throws Exception {
        mvc.perform(post("/api/organisation/create")
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_ORG_JSON)
                .with(user(principal("emp@example.test", "EMPLOYEE", 10L, "EMPLOYEE")))
                .with(csrf()))
                .andExpect(status().isForbidden());
        verify(organisationService, never()).createBySuperAdmin(Mockito.any());
    }

    @Test
    void orgAdminOrganisationCreateIsForbidden() throws Exception {
        mvc.perform(post("/api/organisation/create")
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_ORG_JSON)
                .with(user(principal("admin@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN")))
                .with(csrf()))
                .andExpect(status().isForbidden());
        verify(organisationService, never()).createBySuperAdmin(Mockito.any());
    }

    @Test
    void superAdminOrganisationCreateReachesService() throws Exception {
        Mockito.when(organisationService.createBySuperAdmin(Mockito.any())).thenAnswer(inv -> {
            com.sellspark.SellsHRMS.dto.organisation.OrganisationDTO dto = inv.getArgument(0);
            dto.setId(99L);
            return dto;
        });
        mvc.perform(post("/api/organisation/create")
                .contentType(MediaType.APPLICATION_JSON).content(CREATE_ORG_JSON)
                .with(user(principal("root@example.test", "SUPER_ADMIN", 1L, "SUPER_ADMIN")))
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(99));
        verify(organisationService).createBySuperAdmin(Mockito.any());
    }
}
