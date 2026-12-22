package com.sellspark.SellsHRMS.controller.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.NoHandlerFoundException;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.exception.core.GlobalExceptionHandler;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

class HomeRoutingTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        OrganisationRepository repository = mock(OrganisationRepository.class);
        when(repository.findByDomain(anyString())).thenReturn(Optional.empty());
        LoginPageController controller = new LoginPageController(repository);
        ReflectionTestUtils.setField(controller, "baseUrl", "https://hrms.sellspark.in");
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unauthenticatedRootShowsExistingLoginPage() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("auth/new_login"));
    }

    @Test
    void unauthenticatedHomeRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void adminRootRedirectsToEmployeeDashboard() throws Exception {
        authenticate("ORG_ADMIN");
        assertRedirect("/", "/employee/dashboard");
    }

    @Test
    void employeeRootRedirectsToEmployeeDashboard() throws Exception {
        authenticate("EMPLOYEE");
        assertRedirect("/", "/employee/dashboard");
    }

    @Test
    void accountantRootRedirectsToAccountantPanel() throws Exception {
        authenticate("ACCOUNTANT");
        assertRedirect("/", "/accountant-panel");
    }

    @Test
    void homeFollowsTheSameRoleRouting() throws Exception {
        authenticate("ORG_ADMIN");
        assertRedirect("/home", "/employee/dashboard");

        authenticate("EMPLOYEE");
        assertRedirect("/home", "/employee/dashboard");

        authenticate("ACCOUNTANT");
        assertRedirect("/home", "/accountant-panel");
    }

    @Test
    void unsupportedRoleGetsAForbiddenPageWithoutRedirectLoop() throws Exception {
        authenticate("SYSTEM_ACCOUNT");
        mockMvc.perform(get("/"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("layout/error_base"));
        mockMvc.perform(get("/home"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("layout/error_base"));
    }

    @Test
    void redirectTargetsNeverLoopBackToRootOrHome() throws Exception {
        authenticate("ORG_ADMIN");
        MvcResult result = mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String target = result.getResponse().getRedirectedUrl();
        assertThat(target).isEqualTo("/employee/dashboard");
        assertThat(target).isNotEqualTo("/");
        assertThat(target).isNotEqualTo("/home");
    }

    @Test
    void loginEndpointStillRendersLoginPage() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("auth/new_login"));
    }

    @Test
    void loginPageHasNoBrokenOptionalInstallerLink() throws IOException {
        String loginPage = Files.readString(Path.of("src/main/webapp/WEB-INF/views/auth/new_login.jsp"));
        assertThat(loginPage).doesNotContain("Allatone-Connect-Setup.exe");
        assertThat(loginPage).doesNotContain("/downloads/");
    }

    @Test
    void unmappedPathIs404Not500() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest(HttpMethod.GET.name(), "/does-not-exist");
        ResponseEntity<?> response = handler.handleNotFound(
                new NoHandlerFoundException("GET", "/does-not-exist", new HttpHeaders()),
                new ServletWebRequest(request));
        assertThat(response.getStatusCode().value()).isEqualTo(404);
    }

    private void authenticate(String role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(7L)
                .organisationId(10L)
                .systemRole(role)
                .email("user@sellspark.test")
                .active(true)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        List.of(new SimpleGrantedAuthority(role))));
    }

    private void assertRedirect(String path, String expected) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(expected));
    }
}
