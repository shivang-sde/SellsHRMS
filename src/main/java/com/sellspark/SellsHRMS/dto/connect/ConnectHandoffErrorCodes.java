package com.sellspark.SellsHRMS.dto.connect;

/**
 * Error codes the HRMS issuer may emit for {@code POST /api/hrms/connect-handoff}.
 *
 * <p>Casing is lower snake throughout (PO-04 option (a)). The set is closed: every code below is
 * either approved by PO-04 or already frozen in the integration contract, and the issuer must never
 * emit a Connect-side code ({@code unverified_identity}, {@code expired_handoff},
 * {@code replayed_handoff}, {@code tenant_not_linked}, {@code inactive_principal},
 * {@code missing_membership}, {@code invalid_signature}).
 */
public final class ConnectHandoffErrorCodes {

    /** No HRMS session or an invalid/expired one. Requires the scoped 401 entry point (PO-13). */
    public static final String INVALID_SERVICE_AUTHENTICATION = "invalid_service_authentication";

    /** Authenticated, but not {@code ORG_ADMIN}/{@code SUPER_ADMIN}. */
    public static final String INSUFFICIENT_AUTHORITIES = "insufficient_authorities";

    /** The authenticated user or their organisation is not eligible to hand off. */
    public static final String PRINCIPAL_INELIGIBLE = "principal_ineligible";

    /** The request identifiers do not match the authenticated principal. */
    public static final String IDENTITY_MISMATCH = "identity_mismatch";

    /** The request body is missing, malformed or contains an invalid identifier. */
    public static final String INVALID_REQUEST = "invalid_request";

    /**
     * Defensive, currently unreachable 503 alias retained in the public contract. Distinguished from
     * {@link #INVALID_SERVICE_AUTHENTICATION} (401, no session) and {@link #INTERNAL_ERROR} (500,
     * incomplete principal). No code path emits it; kept so existing Connect clients have a stable
     * code. Uppercase legacy values ({@code NO_PRINCIPAL}, {@code UNVERIFIED_IDENTITY}) are retired.
     */
    public static final String NO_PRINCIPAL = "no_principal";

    /** Signing is not activated or failed at request time; retryable, never fallback-signed. */
    public static final String TEMPORARY_SOURCE_UNAVAILABLE = "temporary_source_unavailable";

    /** Unexpected internal failure; the message carries only the correlation identifier. */
    public static final String INTERNAL_ERROR = "internal_error";

    private ConnectHandoffErrorCodes() {
    }
}
