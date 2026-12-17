package com.sellspark.SellsHRMS.service.connect;

import java.time.Instant;

/**
 * A signed Connect handoff token and the facts needed to report its issuance safely.
 *
 * @param token     the compact-serialised RS256 JWT
 * @param expiresAt {@code exp}, identical to {@code iat + 300 seconds}
 * @param tokenId   the {@code jti} claim, exposed so the endpoint can log it without decoding the token
 */
public record SignedConnectHandoffToken(String token, Instant expiresAt, String tokenId) {

    public SignedConnectHandoffToken {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("a signed handoff token is required");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("a token expiry is required");
        }
        if (tokenId == null || tokenId.isBlank()) {
            throw new IllegalArgumentException("a token identifier is required");
        }
    }
}
