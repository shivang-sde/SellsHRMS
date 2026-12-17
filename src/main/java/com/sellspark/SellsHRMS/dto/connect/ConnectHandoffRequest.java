package com.sellspark.SellsHRMS.dto.connect;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /api/hrms/connect-handoff}.
 *
 * <p>Contract: Phase 2 frozen contract (21-phase-2-contract-freeze.md, section 2 and 4.1) and
 * PO-03 option (a). {@code userId} and {@code tenantId} are required JSON <strong>strings</strong>;
 * numeric JSON values are accepted as a compatibility alias by Jackson's documented scalar coercion,
 * which the tests pin so the behaviour cannot change silently.
 *
 * <p>No identity field here is trusted as authenticated identity. The authoritative principal is
 * always taken from the authenticated HRMS session, never from this payload: the values below can
 * only cause a {@code 403 identity_mismatch}, never grant anything.
 *
 * @param userId      HRMS user identifier the caller claims to hand off (canonical positive decimal)
 * @param tenantId    HRMS organisation identifier (tenant), same rule
 * @param workspaceId Optional intended Connect workspace. Not interpreted in this scope.
 * @param scope       Optional requested scope. Not interpreted and not forwarded: no scope claim is
 *                    emitted, and Connect remains responsible for its own authorization (SQ-03 open).
 */
public record ConnectHandoffRequest(

        @NotBlank(message = "userId is required")
        @Pattern(regexp = "^[1-9][0-9]{0,18}$", message = "userId must be a positive decimal identifier")
        String userId,

        @NotBlank(message = "tenantId is required")
        @Pattern(regexp = "^[1-9][0-9]{0,18}$", message = "tenantId must be a positive decimal identifier")
        String tenantId,

        @Size(max = 128, message = "workspaceId must not exceed 128 characters")
        String workspaceId,

        @Size(max = 256, message = "scope must not exceed 256 characters")
        String scope
) {
}
