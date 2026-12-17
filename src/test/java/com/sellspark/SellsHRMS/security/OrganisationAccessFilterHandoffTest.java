package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;

import jakarta.servlet.FilterChain;

/**
 * Verifies that refusals on {@code /api/hrms/} use the approved two-field integration envelope while
 * every other path keeps its current response shape.
 */
class OrganisationAccessFilterHandoffTest {

    private static final String HANDOFF_PATH = "/api/hrms/connect-handoff";
    private static final String OTHER_API_PATH = "/api/leave/requests";
    private static final String EMAIL = "admin@sellspark.test";

    private UserRepository userRepository;
    private OrganisationAccessFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        filter = new OrganisationAccessFilter(userRepository);
        chain = mock(FilterChain.class);

        authenticate();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void inactiveUserOnTheIntegrationPathGetsTheEnvelope() throws Exception {
        givenUser(activeUser(false, activeOrganisation()));

        MockHttpServletResponse response = perform(HANDOFF_PATH);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(UUID.fromString(response.getHeader(HandoffCorrelationId.HEADER))).isNotNull();

        JsonNode body = json(response);
        assertThat(body.get("error").asText()).isEqualTo("principal_ineligible");
        assertThat(body.get("message").asText()).isEqualTo("Your HRMS account is not active.");
        assertThat(body.has("errorCode")).isFalse();
        verify(chain, never()).doFilter(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void inactiveUserOnAnotherApiPathKeepsTheExistingPlainTextBody() throws Exception {
        givenUser(activeUser(false, activeOrganisation()));

        MockHttpServletResponse response = perform(OTHER_API_PATH);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).isEqualTo("User account is deactivated.");
    }

    @Test
    void inactiveOrganisationOnTheIntegrationPathGetsTheEnvelope() throws Exception {
        givenUser(activeUser(true, organisation(false, null, true)));

        JsonNode body = json(perform(HANDOFF_PATH));

        assertThat(body.get("error").asText()).isEqualTo("principal_ineligible");
        assertThat(body.get("message").asText()).isEqualTo("Your organisation is not active.");
    }

    @Test
    void inactiveOrganisationOnAnotherApiPathKeepsTheExistingErrorCodeShape() throws Exception {
        givenUser(activeUser(true, organisation(false, null, true)));

        JsonNode body = json(perform(OTHER_API_PATH));

        assertThat(body.get("errorCode").asText()).isEqualTo("ORG_INACTIVE");
        assertThat(body.has("error")).isFalse();
    }

    @Test
    void expiredLicenceOnTheIntegrationPathGetsTheEnvelope() throws Exception {
        givenUser(activeUser(true, organisation(true, LocalDate.now().minusDays(1), true)));

        JsonNode body = json(perform(HANDOFF_PATH));

        assertThat(body.get("error").asText()).isEqualTo("principal_ineligible");
        assertThat(body.get("message").asText()).isEqualTo("Your organisation's licence has expired.");
    }

    @Test
    void pendingDocumentVerificationOnTheIntegrationPathGetsTheEnvelope() throws Exception {
        givenUser(activeUser(true, organisation(true, null, false)));

        JsonNode body = json(perform(HANDOFF_PATH));

        assertThat(body.get("error").asText()).isEqualTo("principal_ineligible");
        assertThat(body.get("message").asText())
                .isEqualTo("Document verification is required before Connect access.");
    }

    @Test
    void unauthenticatedHandoffRequestGetsTheFourZeroOneEnvelope() throws Exception {
        SecurityContextHolder.clearContext();

        MockHttpServletRequest request = new MockHttpServletRequest("POST", HANDOFF_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(UUID.fromString(response.getHeader(HandoffCorrelationId.HEADER))).isNotNull();

        JsonNode body = json(response);
        assertThat(body.get("error").asText()).isEqualTo("invalid_service_authentication");
        assertThat(body.has("errorCode")).isFalse();
        verify(chain, never()).doFilter(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void getOnTheHandoffPathDoesNotInheritTheHandoffEnvelope() throws Exception {
        givenUser(activeUser(false, activeOrganisation()));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", HANDOFF_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);

        // GET is not the handoff endpoint, so the existing shape is preserved.
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).isEqualTo("User account is deactivated.");
    }

    @Test
    void otherHrmsPathDoesNotInheritTheHandoffEnvelope() throws Exception {
        givenUser(activeUser(false, activeOrganisation()));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/hrms/other-endpoint");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).isEqualTo("User account is deactivated.");
    }

    @Test
    void pendingDocumentVerificationOnAnotherApiPathKeepsTheExistingShape() throws Exception {
        givenUser(activeUser(true, organisation(true, null, false)));

        JsonNode body = json(perform(OTHER_API_PATH));

        assertThat(body.get("errorCode").asText()).isEqualTo("DOC_VERIFICATION_REQUIRED");
        assertThat(body.has("redirectUrl")).isTrue();
    }

    @Test
    void directorySnapshotWithServiceCredentialBypassesTheUserSessionGate() throws Exception {
        SecurityContextHolder.clearContext();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/hrms/directory-snapshot");
        request.addHeader("X-HRMS-Directory-Key", "service-credential");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void eligiblePrincipalPassesThrough() throws Exception {
        givenUser(activeUser(true, activeOrganisation()));

        MockHttpServletResponse response = perform(HANDOFF_PATH);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void theFilterStillExemptsSuperAdminsFromOrganisationChecks() throws Exception {
        // The handler's PO-02 eligibility check is the guard for a super admin's organisation; the
        // filter's bypass is pre-existing behaviour and is deliberately unchanged.
        givenUser(User.builder()
                .id(7L)
                .email(EMAIL)
                .isActive(true)
                .systemRole(User.SystemRole.SUPER_ADMIN)
                .organisation(organisation(false, null, false))
                .build());

        MockHttpServletResponse response = perform(HANDOFF_PATH);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    private MockHttpServletResponse perform(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    private static JsonNode json(MockHttpServletResponse response) throws Exception {
        return new ObjectMapper().readTree(response.getContentAsString());
    }

    private void givenUser(User user) {
        when(userRepository.findByEmailWithOrganisation(EMAIL)).thenReturn(Optional.of(user));
    }

    private static void authenticate() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(7L)
                .organisationId(10L)
                .systemRole("ORG_ADMIN")
                .email(EMAIL)
                .active(true)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, List.of(new SimpleGrantedAuthority("ORG_ADMIN"))));
    }

    private static User activeUser(boolean active, Organisation organisation) {
        return User.builder()
                .id(7L)
                .email(EMAIL)
                .isActive(active)
                .systemRole(User.SystemRole.ORG_ADMIN)
                .organisation(organisation)
                .build();
    }

    private static Organisation activeOrganisation() {
        return organisation(true, null, true);
    }

    private static Organisation organisation(boolean active, LocalDate validity, boolean verifiedDocuments) {
        return Organisation.builder()
                .id(10L)
                .name("Test Org")
                .isActive(active)
                .validity(validity)
                .isPanVerified(verifiedDocuments)
                .isAadharVerified(verifiedDocuments)
                .build();
    }
}
