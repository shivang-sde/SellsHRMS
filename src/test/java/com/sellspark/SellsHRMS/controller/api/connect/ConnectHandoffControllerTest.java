package com.sellspark.SellsHRMS.controller.api.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffService;
import com.sellspark.SellsHRMS.service.connect.ConnectHandoffTokenSigner;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * Focused tests for {@code POST /api/hrms/connect-handoff}.
 *
 * <p>The real signer signs with an ephemeral in-memory RSA key pair, so issuance is asserted on an
 * actual token rather than a mock. The scoped error advice is registered so the integration envelope
 * is exercised exactly as it ships.
 */
class ConnectHandoffControllerTest {

    private static final long AUTHENTICATED_USER_ID = 7L;
    private static final long AUTHENTICATED_ORGANISATION_ID = 10L;
    private static final String KEY_ID = "hrms-test-key";

    private static KeyPair keyPair;

    private MockMvc mockMvc;
    private OrganisationRepository organisationRepository;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeAll
    static void generateEphemeralKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        organisationRepository = mock(OrganisationRepository.class);
        when(organisationRepository.findById(AUTHENTICATED_ORGANISATION_ID))
                .thenReturn(Optional.of(activeOrganisation()));

        ConnectHandoffTokenSigner signer = new ConnectHandoffTokenSigner(
                (RSAPrivateKey) keyPair.getPrivate(), KEY_ID);
        ConnectHandoffService service = new ConnectHandoffService(
                organisationRepository, Optional.of(signer));

        ConnectHandoffController controller = new ConnectHandoffController(service);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ConnectHandoffErrorAdvice())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        authenticate(true);

        logAppender = new ListAppender<>();
        logAppender.start();
        controllerLogger().addAppender(logAppender);
        serviceLogger().addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        controllerLogger().detachAppender(logAppender);
        serviceLogger().detachAppender(logAppender);
        SecurityContextHolder.clearContext();
    }

    @Test
    void activePrincipalReceivesContractShapedSignedToken() throws Exception {
        String correlationId = UUID.randomUUID().toString();

        String body = mockMvc.perform(post("/api/hrms/connect-handoff")
                        .header(ConnectHandoffController.CORRELATION_ID_HEADER, correlationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(AUTHENTICATED_USER_ID, AUTHENTICATED_ORGANISATION_ID)))
                .andExpect(status().isOk())
                .andExpect(header().string(ConnectHandoffController.CORRELATION_ID_HEADER, correlationId))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.handoffToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(300))
                .andExpect(jsonPath("$.redirectUri").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = new ObjectMapper().readTree(body);
        SignedJWT jwt = SignedJWT.parse(json.get("handoffToken").asText());

        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwt.getHeader().getKeyID()).isEqualTo(KEY_ID);
        assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) keyPair.getPublic()))).isTrue();

        JsonNode claims = claims(jwt);
        assertThat(claims.get("iss").asText()).isEqualTo("sellspark-hrms-integration");
        assertThat(claims.get("aud").isTextual()).isTrue();
        assertThat(claims.get("aud").asText()).isEqualTo("connect");
        assertThat(claims.get("sub").asText()).isEqualTo(Long.toString(AUTHENTICATED_USER_ID));
        assertThat(claims.get("tenant").asText()).isEqualTo(Long.toString(AUTHENTICATED_ORGANISATION_ID));
        assertThat(claims.get("exp").asLong() - claims.get("iat").asLong()).isEqualTo(300L);
        assertThat(claims.has("scope")).isFalse();
        assertThat(claims.has("redirect_uri")).isFalse();
        assertThat(claims.has("nbf")).isFalse();
    }

    @Test
    void canonicalStringIdentifiersAreAccepted() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"7\",\"tenantId\":\"10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handoffToken").isNotEmpty());
    }

    @Test
    void numericIdentifiersAreAcceptedAsCompatibilityAlias() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":7,\"tenantId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handoffToken").isNotEmpty());
    }

    @Test
    void clientSuppliedUserIdCannotOverrideAuthenticatedPrincipal() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"999\",\"tenantId\":\"10\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("identity_mismatch"))
                .andExpect(jsonPath("$.handoffToken").doesNotExist());
    }

    @Test
    void clientSuppliedTenantCannotOverrideAuthenticatedOrganisation() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"7\",\"tenantId\":\"999\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("identity_mismatch"));
    }

    @Test
    void inactivePrincipalIsRejectedAsIneligibleBeforeIdentityComparison() throws Exception {
        authenticate(false);

        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"999\",\"tenantId\":\"999\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("principal_ineligible"))
                .andExpect(jsonPath("$.handoffToken").doesNotExist());
    }

    @Test
    void inactiveOrganisationIsRejectedAsIneligible() throws Exception {
        when(organisationRepository.findById(AUTHENTICATED_ORGANISATION_ID))
                .thenReturn(Optional.of(Organisation.builder()
                        .id(AUTHENTICATED_ORGANISATION_ID)
                        .name("Inactive Org")
                        .isActive(false)
                        .build()));

        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(AUTHENTICATED_USER_ID, AUTHENTICATED_ORGANISATION_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("principal_ineligible"))
                .andExpect(jsonPath("$.message").value("Your organisation is not active."));
    }

    @Test
    void missingUserIdIsRejectedWithTheIntegrationEnvelope() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantId\":\"10\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"))
                .andExpect(jsonPath("$.message").value("userId is required"))
                .andExpect(jsonPath("$.errorCode").doesNotExist())
                .andExpect(header().exists(ConnectHandoffController.CORRELATION_ID_HEADER));
    }

    @Test
    void nonPositiveUserIdIsRejected() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":0,\"tenantId\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void blankUserIdIsRejected() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"  \",\"tenantId\":\"10\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void nonCanonicalIdentifierIsRejected() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"007\",\"tenantId\":\"10\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void identifierOutsideTheLongRangeIsRejected() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"9999999999999999999\",\"tenantId\":\"10\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"))
                .andExpect(jsonPath("$.handoffToken").doesNotExist());
    }

    @Test
    void malformedJsonIsRejectedWithTheIntegrationEnvelope() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ this is not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"))
                .andExpect(jsonPath("$.errorCode").doesNotExist());
    }

    @Test
    void oversizedWorkspaceIdIsRejected() throws Exception {
        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":"7","tenantId":"10","workspaceId":"%s"}
                                """.formatted("w".repeat(129))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void suppliedCanonicalUuidIsEchoedOnSuccess() throws Exception {
        String correlationId = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .header(ConnectHandoffController.CORRELATION_ID_HEADER, correlationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(AUTHENTICATED_USER_ID, AUTHENTICATED_ORGANISATION_ID)))
                .andExpect(status().isOk())
                .andExpect(header().string(ConnectHandoffController.CORRELATION_ID_HEADER, correlationId));
    }

    @Test
    void malformedCorrelationIdIsReplacedWithCanonicalUuid() throws Exception {
        String result = mockMvc.perform(post("/api/hrms/connect-handoff")
                        .header(ConnectHandoffController.CORRELATION_ID_HEADER, "not-a-uuid\ninjected=1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(AUTHENTICATED_USER_ID, AUTHENTICATED_ORGANISATION_ID)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader(ConnectHandoffController.CORRELATION_ID_HEADER);

        assertThat(result).isNotNull();
        assertThat(UUID.fromString(result).toString()).isEqualTo(result);
    }

    @Test
    void issuanceCreatesNoAuthenticationState() throws Exception {
        Authentication before = SecurityContextHolder.getContext().getAuthentication();

        mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(AUTHENTICATED_USER_ID, AUTHENTICATED_ORGANISATION_ID)))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(before);
    }

    @Test
    void noTokenMaterialOrRequestPayloadIsWrittenToLogs() throws Exception {
        String marker = "SCOPE_MARKER_abc123";
        String requestBody = """
                {"userId":"7","tenantId":"10","scope":"%s"}
                """.formatted(marker);

        String responseBody = mockMvc.perform(post("/api/hrms/connect-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = new ObjectMapper().readTree(responseBody).get("handoffToken").asText();
        List<String> messages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(messages).isNotEmpty();
        assertThat(messages).anyMatch(message -> message.contains("outcome=SUCCESS"));
        assertThat(messages).noneMatch(message -> message.contains(marker));
        assertThat(messages).noneMatch(message -> message.contains(token));
        assertThat(messages).noneMatch(message -> message.contains("eyJ"));
    }

    /**
     * Decodes the serialised payload, so wire types are asserted on what is actually sent.
     */
    private static JsonNode claims(SignedJWT jwt) throws Exception {
        String[] parts = jwt.serialize().split("\\.");
        return new ObjectMapper().readTree(java.util.Base64.getUrlDecoder().decode(parts[1]));
    }

    private static void authenticate(boolean active) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(AUTHENTICATED_USER_ID)
                .organisationId(AUTHENTICATED_ORGANISATION_ID)
                .systemRole("ORG_ADMIN")
                .email("admin@sellspark.test")
                .active(active)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, List.of(new SimpleGrantedAuthority("ORG_ADMIN"))));
    }

    private static Organisation activeOrganisation() {
        return Organisation.builder()
                .id(AUTHENTICATED_ORGANISATION_ID)
                .name("Active Org")
                .isActive(true)
                .isPanVerified(true)
                .isAadharVerified(true)
                .build();
    }

    private static String body(long userId, long tenantId) {
        return """
                {"userId":%d,"tenantId":%d}
                """.formatted(userId, tenantId);
    }

    private static Logger controllerLogger() {
        return (Logger) LoggerFactory.getLogger(ConnectHandoffController.class);
    }

    private static Logger serviceLogger() {
        return (Logger) LoggerFactory.getLogger(ConnectHandoffService.class);
    }
}
