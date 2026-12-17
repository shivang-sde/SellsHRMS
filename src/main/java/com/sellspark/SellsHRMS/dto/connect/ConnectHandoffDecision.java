package com.sellspark.SellsHRMS.dto.connect;

import org.springframework.http.HttpStatus;

import com.sellspark.SellsHRMS.service.connect.SignedConnectHandoffToken;

/**
 * Outcome of evaluating a {@code POST /api/hrms/connect-handoff} request.
 *
 * <p>A success carries the signed token and no error; every failure carries an approved lower-snake
 * code and a safe message. The two shapes are mutually exclusive so a caller can never receive a
 * token together with an error.
 *
 * @param status  HTTP status to return.
 * @param error   Contract error code, or {@code null} for a successful outcome.
 * @param message Safe caller-facing message, or {@code null} on success.
 * @param token   Signed token, or {@code null} for a failure.
 */
public record ConnectHandoffDecision(HttpStatus status, String error, String message,
        SignedConnectHandoffToken token) {

    /** A handoff token was issued for the authenticated principal. */
    public static ConnectHandoffDecision success(SignedConnectHandoffToken token) {
        return new ConnectHandoffDecision(HttpStatus.OK, null, null, token);
    }

    /** The authenticated user is suspended/deactivated, or their organisation is not active. */
    public static ConnectHandoffDecision principalIneligible(String message) {
        return new ConnectHandoffDecision(
                HttpStatus.FORBIDDEN,
                ConnectHandoffErrorCodes.PRINCIPAL_INELIGIBLE,
                message,
                null);
    }

    /** The authenticated HRMS principal does not verify the identity the request claims. */
    public static ConnectHandoffDecision identityMismatch() {
        return new ConnectHandoffDecision(
                HttpStatus.FORBIDDEN,
                ConnectHandoffErrorCodes.IDENTITY_MISMATCH,
                "The request does not match your session.",
                null);
    }

    /** The request body is unusable once validated (for example an out-of-range identifier). */
    public static ConnectHandoffDecision invalidRequest(String message) {
        return new ConnectHandoffDecision(
                HttpStatus.BAD_REQUEST,
                ConnectHandoffErrorCodes.INVALID_REQUEST,
                message,
                null);
    }

    /** Signing is not activated or failed at request time. Retryable; never fallback-signed. */
    public static ConnectHandoffDecision signingUnavailable() {
        return new ConnectHandoffDecision(
                HttpStatus.SERVICE_UNAVAILABLE,
                ConnectHandoffErrorCodes.TEMPORARY_SOURCE_UNAVAILABLE,
                "Connect sign-in is temporarily unavailable. Please try again.",
                null);
    }

    /**
     * An internal inconsistency or unexpected failure.
     *
     * @param correlationId normalised identifier echoed in the message per C-05; never caller input
     */
    public static ConnectHandoffDecision internalError(String correlationId) {
        return new ConnectHandoffDecision(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ConnectHandoffErrorCodes.INTERNAL_ERROR,
                "An unexpected error occurred. Correlation id: " + correlationId,
                null);
    }

    /** Whether this decision represents a failed handoff. */
    public boolean isFailure() {
        return error != null;
    }
}
