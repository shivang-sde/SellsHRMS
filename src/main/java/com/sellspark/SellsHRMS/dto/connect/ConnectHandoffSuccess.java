package com.sellspark.SellsHRMS.dto.connect;

/**
 * Success body for {@code POST /api/hrms/connect-handoff}.
 *
 * <p>{@code redirectUri} is deliberately absent rather than {@code null}: no approved source for it
 * exists in HRMS, so the field is omitted until one is approved.
 *
 * @param handoffToken      compact RS256 JWT for Connect to validate and exchange
 * @param expiresInSeconds  approved token lifetime ({@code PO-11(a)}), 300 seconds
 */
public record ConnectHandoffSuccess(String handoffToken, long expiresInSeconds) {

    public ConnectHandoffSuccess {
        if (handoffToken == null || handoffToken.isBlank()) {
            throw new IllegalArgumentException("a signed handoff token is required");
        }
        if (expiresInSeconds <= 0) {
            throw new IllegalArgumentException("a positive token lifetime is required");
        }
    }
}
