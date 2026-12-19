package com.sellspark.SellsHRMS.dto.connect;

import java.time.Instant;

/**
 * One person in the HRMS directory snapshot (T4).
 *
 * <p>Field set is deliberately minimal: identity and lifecycle status only. No salary, bank,
 * document, attendance or leave data is ever included.
 */
public record DirectoryPersonRecord(
        String sourceSystem,
        String sourceTenantId,
        String sourceUserId,
        String employeeId,
        String employeeCode,
        String firstName,
        String lastName,
        String displayName,
        String workEmail,
        String status,
        String department,
        String designation,
        String managerSourceUserId,
        String photoRef,
        boolean orgHidden,
        Instant updatedAt,
        long revision,
        String systemRole) {

    public DirectoryPersonRecord {
        if (sourceSystem == null || sourceSystem.isBlank()) {
            throw new IllegalArgumentException("sourceSystem is required");
        }
        if (sourceTenantId == null || sourceTenantId.isBlank()) {
            throw new IllegalArgumentException("sourceTenantId is required");
        }
        if (sourceUserId == null || sourceUserId.isBlank()) {
            throw new IllegalArgumentException("sourceUserId is required");
        }
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("status is required");
        }
    }
}
