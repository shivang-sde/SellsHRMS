package com.sellspark.SellsHRMS.service.auth;

import java.io.Serializable;
import java.time.LocalDateTime;

public record PendingLoginChallenge(
        Long userId,
        Long organisationId,
        String challengeId,
        LocalDateTime expiresAt) implements Serializable {

    private static final long serialVersionUID = 1L;
}
