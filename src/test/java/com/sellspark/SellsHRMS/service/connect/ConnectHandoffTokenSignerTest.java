package com.sellspark.SellsHRMS.service.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.sellspark.SellsHRMS.config.UserPrincipal;

/**
 * Focused tests for the isolated RS256 handoff signer.
 *
 * <p>Every case inspects the real compact token with a real RSA key pair generated in memory; the
 * signing operation is never mocked. No key material is written to disk or to the repository.
 */
class ConnectHandoffTokenSignerTest {

    private static final String KEY_ID = "hrms-signing-2026-12";
    private static final long USER_ID = 7L;
    private static final long ORGANISATION_ID = 10L;
    private static final Instant NOW = Instant.parse("2026-12-08T10:15:30Z");

    private static KeyPair keyPair;
    private static KeyPair otherKeyPair;

    @BeforeAll
    static void generateEphemeralKeyPairs() throws GeneralSecurityException {
        keyPair = generateRsaKeyPair(2048);
        otherKeyPair = generateRsaKeyPair(2048);
    }

    @Test
    void signsRs256TokenVerifiableWithCorrespondingPublicKey() throws Exception {
        SignedJWT jwt = SignedJWT.parse(sign().token());

        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwt.getHeader().getAlgorithm().getName()).isEqualTo("RS256");
        assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) keyPair.getPublic()))).isTrue();
    }

    @Test
    void headerCarriesConfiguredKidAndJwtType() throws Exception {
        SignedJWT jwt = SignedJWT.parse(sign().token());

        assertThat(jwt.getHeader().getKeyID()).isEqualTo(KEY_ID);
        assertThat(jwt.getHeader().getType()).isEqualTo(JOSEObjectType.JWT);
        assertThat(jwt.getHeader().toJSONObject().get("kid")).isEqualTo(KEY_ID);
    }

    @Test
    void carriesApprovedIssuerAndStringAudience() throws Exception {
        JsonNode claims = rawClaims();

        assertThat(claims.get("iss").isTextual()).as("iss must be a JSON string").isTrue();
        assertThat(claims.get("iss").asText()).isEqualTo("sellspark-hrms-integration");

        // A string, not ["connect"]: the validator rejects the array form instead of coercing it.
        assertThat(claims.get(ConnectHandoffTokenSigner.AUDIENCE_CLAIM).isTextual())
                .as("aud must be a JSON string").isTrue();
        assertThat(claims.get(ConnectHandoffTokenSigner.AUDIENCE_CLAIM).asText()).isEqualTo("connect");
    }

    @Test
    void subjectAndTenantAreStrings() throws Exception {
        JsonNode claims = rawClaims();

        assertThat(claims.get("sub").isTextual()).as("sub must be a JSON string").isTrue();
        assertThat(claims.get("sub").asText()).isEqualTo(Long.toString(USER_ID));
        assertThat(claims.get("tenant").isTextual()).as("tenant must be a JSON string").isTrue();
        assertThat(claims.get("tenant").asText()).isEqualTo(Long.toString(ORGANISATION_ID));
    }

    @Test
    void issuedAtAndExpiryAreIntegerEpochSeconds() throws Exception {
        JsonNode claims = rawClaims();

        assertThat(claims.get("iat").isIntegralNumber()).as("iat must be an integer").isTrue();
        assertThat(claims.get("exp").isIntegralNumber()).as("exp must be an integer").isTrue();
        assertThat(claims.get("iat").asLong()).isEqualTo(NOW.getEpochSecond());
        assertThat(claims.get("iat").asText()).isEqualTo(Long.toString(NOW.getEpochSecond()));
    }

    @Test
    void expiryIsExactlyThreeHundredSecondsAfterIssue() throws Exception {
        JsonNode claims = rawClaims();

        long issuedAt = claims.get("iat").asLong();
        long expiresAt = claims.get("exp").asLong();

        assertThat(expiresAt - issuedAt).isEqualTo(300L);
        assertThat(sign().expiresAt()).isEqualTo(NOW.plusSeconds(300));
    }

    @Test
    void everyIssuanceUsesAFreshUuidV4Jti() throws Exception {
        String first = rawClaims().get("jti").asText();
        String second = rawClaims().get("jti").asText();

        assertThat(first).isNotEqualTo(second);
        assertThat(UUID.fromString(first).version()).isEqualTo(4);
        assertThat(UUID.fromString(first).variant()).isEqualTo(2);
        assertThat(UUID.fromString(second).version()).isEqualTo(4);
    }

    @Test
    void exposesTheIssuedJtiSoItCanBeLoggedWithoutDecodingTheToken() throws Exception {
        SignedConnectHandoffToken issued = sign();

        assertThat(issued.tokenId()).isNotBlank();
        assertThat(UUID.fromString(issued.tokenId()).version()).isEqualTo(4);

        String[] parts = issued.token().split("\\.");
        JsonNode claims = new ObjectMapper().readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertThat(claims.get("jti").asText()).isEqualTo(issued.tokenId());
    }

    @Test
    void emitsExactlyTheApprovedClaimSet() throws Exception {
        JsonNode claims = rawClaims();
        List<String> names = new ArrayList<>();
        claims.fieldNames().forEachRemaining(names::add);

        assertThat(Set.copyOf(names))
                .containsExactlyInAnyOrder("iss", "aud", "sub", "tenant", "iat", "exp", "jti", "role", "systemRole", "email");
        assertThat(names).doesNotContain("nbf", "scope", "redirect_uri", "purpose", "source_system");
    }

    @Test
    void tokenIsNotVerifiableWithAnotherKeyPair() throws Exception {
        SignedJWT jwt = SignedJWT.parse(sign().token());

        assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) otherKeyPair.getPublic()))).isFalse();
    }

    @Test
    void noSymmetricFallbackIsPossibleForTheSignedToken() throws Exception {
        SignedJWT jwt = SignedJWT.parse(sign().token());
        MACVerifier symmetricVerifier = new MACVerifier("a-test-hmac-secret-of-at-least-32-bytes-long");

        // Asking a symmetric verifier to accept this token is refused outright, never downgraded.
        assertThatThrownBy(() -> jwt.verify(symmetricVerifier))
                .isInstanceOf(JOSEException.class)
                .hasMessageContaining("Unsupported JWS algorithm");
        assertThat(jwt.getHeader().getAlgorithm()).isNotIn(JWSAlgorithm.HS256, JWSAlgorithm.HS384,
                JWSAlgorithm.HS512);
    }

    @Test
    void exposesNoAlgorithmSelectionParameter() {
        assertThat(Arrays.stream(ConnectHandoffTokenSigner.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes())))
                .doesNotContain(JWSAlgorithm.class);
        assertThat(Arrays.stream(ConnectHandoffTokenSigner.class.getDeclaredMethods())
                .flatMap(method -> Arrays.stream(method.getParameterTypes())))
                .doesNotContain(JWSAlgorithm.class);
        assertThat(ConnectHandoffTokenSigner.ALGORITHM).isEqualTo(JWSAlgorithm.RS256);
    }

    @Test
    void rejectsNullPrincipal() {
        assertThatThrownBy(() -> signer().sign(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("principal");
    }

    @Test
    void rejectsPrincipalWithoutUserOrOrganisationIdentity() {
        UserPrincipal withoutUser = principal(null, ORGANISATION_ID);
        UserPrincipal withoutOrganisation = principal(USER_ID, null);

        assertThatThrownBy(() -> signer().sign(withoutUser)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> signer().sign(withoutOrganisation)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsConstructionWithoutAKeyOrKeyIdentifier() {
        assertThatThrownBy(() -> new ConnectHandoffTokenSigner(null, KEY_ID))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ConnectHandoffTokenSigner((RSAPrivateKey) keyPair.getPrivate(), " "))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void neverLogsTokenContentsOrKeyMaterial() throws Exception {
        Logger signerLogger = (Logger) LoggerFactory.getLogger(ConnectHandoffTokenSigner.class);
        Level previousLevel = signerLogger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        signerLogger.setLevel(Level.DEBUG);
        signerLogger.addAppender(appender);

        try {
            SignedConnectHandoffToken issued = sign();

            List<String> messages = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();

            assertThat(messages).isNotEmpty();
            assertThat(messages).noneMatch(message -> message.contains(issued.token()));
            assertThat(messages).noneMatch(message -> message.contains("eyJ"));
            assertThat(messages).noneMatch(message -> message.contains("PRIVATE KEY"));
            assertThat(messages).noneMatch(message -> message.contains(
                    Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded())));
        } finally {
            signerLogger.setLevel(previousLevel);
            signerLogger.detachAppender(appender);
        }
    }

    private static SignedConnectHandoffToken sign() {
        return signer().sign(principal(USER_ID, ORGANISATION_ID));
    }

    /**
     * Decodes the serialised token payload, so wire types are asserted on what is actually sent rather
     * than on a parsed representation that may normalise claims.
     */
    private static JsonNode rawClaims() throws Exception {
        String[] parts = sign().token().split("\\.");
        assertThat(parts).hasSize(3);
        return new ObjectMapper().readTree(Base64.getUrlDecoder().decode(parts[1]));
    }

    private static ConnectHandoffTokenSigner signer() {
        return new ConnectHandoffTokenSigner((RSAPrivateKey) keyPair.getPrivate(), KEY_ID,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static UserPrincipal principal(Long userId, Long organisationId) {
        return UserPrincipal.builder()
                .id(userId)
                .organisationId(organisationId)
                .systemRole("ORG_ADMIN")
                .email("admin@sellspark.test")
                .active(true)
                .build();
    }

    private static KeyPair generateRsaKeyPair(int bits) throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
