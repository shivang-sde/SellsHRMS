package com.sellspark.SellsHRMS.service.connect;

import java.security.interfaces.RSAPrivateKey;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import com.sellspark.SellsHRMS.config.UserPrincipal;

/**
 * Signs the HRMS&rarr;Connect handoff token with RS256 (Phase 2.12-A / PO-01, PO-06, PO-07, PO-08,
 * PO-11, PO-12 option (a)).
 *
 * <p><strong>Bounded scope.</strong> This component only signs. It is not a Spring bean, it is not
 * wired into {@code POST /api/hrms/connect-handoff}, and it performs no validation, no mapping, no
 * {@code jti} consumption and no session creation: those remain Connect's duties.
 *
 * <p><strong>Identity.</strong> The only accepted identity input is an already-resolved
 * {@link UserPrincipal}. Request-body values are never read here, so a caller cannot substitute a
 * {@code sub} or {@code tenant}.
 *
 * <p><strong>Algorithm.</strong> {@code RS256} is hard-coded. No method on this class accepts an
 * algorithm, so there is no symmetric fallback to select.
 *
 * <p><strong>Claims.</strong> {@code iss}, {@code aud}, {@code sub}, {@code tenant}, {@code iat},
 * {@code exp} and {@code jti} are emitted; the header carries {@code alg}, {@code typ} and
 * {@code kid}. {@code nbf} and any purpose claim are deliberately omitted, and the optional
 * {@code scope}/{@code redirect_uri} claims are not emitted because no approved value exists for them
 * in this task. No other claim is invented.
 */
public class ConnectHandoffTokenSigner {

    /** Fixed issuer literal, compared by exact string equality by the validator (PO-06(a)). */
    public static final String ISSUER = "sellspark-hrms-integration";

    /** Fixed audience literal, a string and not an array (PO-12(a)). */
    public static final String AUDIENCE = "connect";

    /** Name of the audience claim, emitted as a JSON string rather than a one-element array. */
    public static final String AUDIENCE_CLAIM = "aud";

    /** Approved token lifetime: {@code exp = iat + 300 seconds} (PO-11(a)). */
    public static final long TOKEN_TTL_SECONDS = 300L;

    /** Name of the organisation claim. */
    public static final String TENANT_CLAIM = "tenant";

    /** The single permitted algorithm. */
    public static final JWSAlgorithm ALGORITHM = JWSAlgorithm.RS256;

    private static final Logger log = LoggerFactory.getLogger(ConnectHandoffTokenSigner.class);

    private final RSAPrivateKey signingKey;
    private final String keyId;
    private final Clock clock;

    /**
     * Creates a signer bound to one RSA key and one key identifier.
     *
     * @param signingKey RSA private key with a modulus of at least 2048 bits
     * @param keyId      non-secret identifier emitted in the JWT header
     */
    public ConnectHandoffTokenSigner(RSAPrivateKey signingKey, String keyId) {
        this(signingKey, keyId, Clock.systemUTC());
    }

    /**
     * Creates a signer with an explicit clock, for deterministic tests.
     *
     * @param signingKey RSA private key with a modulus of at least 2048 bits
     * @param keyId      non-secret identifier emitted in the JWT header
     * @param clock      clock used to derive {@code iat} and {@code exp}
     */
    public ConnectHandoffTokenSigner(RSAPrivateKey signingKey, String keyId, Clock clock) {
        if (signingKey == null) {
            throw new IllegalStateException("an RSA private key is required to sign the handoff token");
        }
        if (signingKey.getModulus().bitLength() < 2048) {
            throw new IllegalStateException("the RSA private key is weaker than the required 2048 bits");
        }
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalStateException("a key identifier is required for the JWT header");
        }
        if (clock == null) {
            throw new IllegalStateException("a clock is required to derive token timestamps");
        }
        this.signingKey = signingKey;
        this.keyId = keyId.strip();
        this.clock = clock;
    }

    /**
     * Builds and signs a fresh handoff token for an already-resolved principal.
     *
     * @param principal authenticated HRMS principal; the only identity source used
     * @return the compact JWT and its expiry
     * @throws IllegalArgumentException if the principal or its identity values are missing
     * @throws IllegalStateException    if the token cannot be signed
     */
    public SignedConnectHandoffToken sign(UserPrincipal principal) {
        if (principal == null) {
            throw new IllegalArgumentException("an already-resolved authenticated principal is required");
        }
        if (principal.getId() == null || principal.getOrganisationId() == null) {
            throw new IllegalArgumentException("the authenticated principal has no user or organisation identifier");
        }

        // Second precision keeps iat/exp whole epoch seconds and makes the 300 s lifetime exact.
        Instant issuedAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plusSeconds(TOKEN_TTL_SECONDS);

        String tokenId = UUID.randomUUID().toString();

        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                // A JSON string, not ["connect"]: the validator rejects the array form instead of
                // coercing it, so the issuer must emit the documented shape.
                .claim(AUDIENCE_CLAIM, AUDIENCE)
                .subject(principal.getId().toString())
                .claim(TENANT_CLAIM, principal.getOrganisationId().toString());
        if (principal.getSystemRole() != null && !principal.getSystemRole().isBlank()) {
            claimsBuilder = claimsBuilder
                    .claim("role", principal.getSystemRole())
                    .claim("systemRole", principal.getSystemRole());
        }
        if (principal.getEmail() != null && !principal.getEmail().isBlank()) {
            claimsBuilder = claimsBuilder.claim("email", principal.getEmail());
        }
        JWTClaimsSet claims = claimsBuilder
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .jwtID(tokenId)
                .build();

        JWSHeader header = new JWSHeader.Builder(ALGORITHM)
                .type(JOSEObjectType.JWT)
                .keyID(keyId)
                .build();

        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(new RSASSASigner(signingKey));
        } catch (JOSEException ex) {
            // The cause is not propagated: JOSE messages can quote key or claim material.
            throw new IllegalStateException("the connect handoff token could not be signed");
        }

        // Only non-secret correlation-style identifiers are logged; never the token or any signature.
        log.debug("connect handoff token signed kid={} sub={} tenant={}",
                keyId, principal.getId(), principal.getOrganisationId());

        return new SignedConnectHandoffToken(jwt.serialize(), expiresAt, tokenId);
    }
}
