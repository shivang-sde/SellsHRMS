package com.sellspark.SellsHRMS.dto.attendance;

import lombok.Data;

import java.time.Instant;

/**
 * Self-service punch-in body. Employee identity and authoritative time come
 * from the authenticated session and server clock. The client timestamp is
 * diagnostic metadata only.
 */
@Data
public class PunchInRequest {
    private Instant clientTimestamp;
    private String source; // WEB is forced by the self-service endpoint
    private String punchedFrom;
    private Double lat;
    private Double lng;
}
