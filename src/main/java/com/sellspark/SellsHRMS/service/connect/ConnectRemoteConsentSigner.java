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
 * Signs an employee consent assertion for Connect Remote Desk (Phase 5.6).
 * Connect verifies it with the trusted HRMS public keys: RS256 only,
 * audience {@code connect-remote}, lifetime at most 300 seconds, and a
 * unique {@code jti} that Connect consumes once (replay protection).
 *
 * <p>Identity comes only from the already-resolved authenticated employee
 * principal and the server-fetched session binding passed in by the service
 * layer. Request-body identity values are never used here.</p>
 */
public class ConnectRemoteConsentSigner {

    public static final String ISSUER = "sellspark-hrms-integration";
    public static final String AUDIENCE = "connect-remote";
    public static final long TOKEN_TTL_SECONDS = 300L;
    public static final JWSAlgorithm ALGORITHM = JWSAlgorithm.RS256;

    private static final Logger log = LoggerFactory.getLogger(ConnectRemoteConsentSigner.class);

    private final RSAPrivateKey signingKey;
    private final String keyId;
    private final Clock clock;

    public ConnectRemoteConsentSigner(RSAPrivateKey signingKey, String keyId) {
        this(signingKey, keyId, Clock.systemUTC());
    }

    public ConnectRemoteConsentSigner(RSAPrivateKey signingKey, String keyId, Clock clock) {
        if (signingKey == null) {
            throw new IllegalStateException("an RSA private key is required to sign remote consent assertions");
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
     * Signs one session-specific consent decision for the authenticated employee.
     *
     * @param principal  authenticated employee principal (the only identity source)
     * @param sessionRef external remote session reference from the server-fetched session
     * @param access     {@code view} or {@code control}
     * @param decision   {@code accept}, {@code reject} or {@code withdraw}
     * @param deviceId   device label bound into the session row by Connect
     * @return the compact JWS assertion; never logged
     */
    // The source tenant must always come from the server-fetched session binding;
    // there is no safe default derived from the HRMS organisation id.

    /**
     * Signs one session-specific consent decision, binding the assertion to the
     * source tenant id reported by Connect for the session (which is the
     * tenant the service credential is scoped to), rather than to the HRMS
     * organisation id.
     */
    public String sign(UserPrincipal principal, String sessionRef, String access, String decision, String deviceId, String tenantId) {
        if (principal == null || principal.getId() == null) {
            throw new IllegalArgumentException("an already-resolved authenticated employee principal is required");
        }
        if (sessionRef == null || sessionRef.isBlank() || access == null || decision == null
                || deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("session binding is required to sign a consent assertion");
        }
        if (!"view".equals(access) && !"control".equals(access)) {
            throw new IllegalArgumentException("access must be view or control");
        }
        if (!"accept".equals(decision) && !"reject".equals(decision) && !"withdraw".equals(decision)) {
            throw new IllegalArgumentException("decision must be accept, reject or withdraw");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("a source tenant id is required to sign a consent assertion");
        }

        Instant issuedAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plusSeconds(TOKEN_TTL_SECONDS);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .claim("aud", AUDIENCE)
                .subject(principal.getId().toString())
                .claim("tenant", tenantId)
                .claim("sessionRef", sessionRef)
                .claim("access", access)
                .claim("decision", decision)
                .claim("deviceId", deviceId)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .build();

        JWSHeader header = new JWSHeader.Builder(ALGORITHM)
                .type(JOSEObjectType.JWT)
                .keyID(keyId)
                .build();

        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(new RSASSASigner(signingKey));
        } catch (JOSEException ex) {
            throw new IllegalStateException("the remote consent assertion could not be signed");
        }

        log.debug("remote consent assertion signed kid={} sub={} tenant={} access={} decision={}",
                keyId, principal.getId(), tenantId, access, decision);
        return jwt.serialize();
    }
}
