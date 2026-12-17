package com.sellspark.SellsHRMS.dto.connect;

import java.time.Instant;
import java.util.List;

/**
 * Response body for {@code GET /api/hrms/directory-snapshot}.
 */
public record DirectorySnapshotResponse(
        String sourceSystem,
        String sourceTenantId,
        Instant generatedAt,
        String cursor,
        boolean hasMore,
        int batchSize,
        List<DirectoryPersonRecord> records) {

    public DirectorySnapshotResponse {
        if (records == null) {
            throw new IllegalArgumentException("records is required");
        }
    }
}
