package com.sellspark.SellsHRMS.dto.connect;

/**
 * Failure body for {@code POST /api/hrms/connect-handoff}, shaped exactly as the frozen integration
 * contract requires ({@code {error, message}}, 21-phase-2-contract-freeze.md section 2).
 *
 * <p>The internal {@code ErrorResponse} envelope is deliberately not used here: the integration
 * contract fixes this payload shape for Connect callers.
 *
 * @param error   Machine-readable error code defined by the contract.
 * @param message Human-readable message. Must never contain secrets or internal details.
 */
public record ConnectHandoffError(String error, String message) {
}
