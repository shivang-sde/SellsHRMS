package com.sellspark.SellsHRMS.dto.attendance;

import lombok.Data;

import java.time.Instant;

/**
 * Self-service punch-out body. The open punch is resolved from the session
 * employee; punch IDs and timestamps from the browser are not authoritative.
 */
@Data
public class PunchOutRequest {
    private Instant clientTimestamp;
}
