package com.sellspark.SellsHRMS.entity.greetings;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum GreetingDeliveryStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED,
    RETRYING,
    SKIPPED,
    /** Ambiguous outcome: the provider may already have accepted the message. Manual review only. */
    UNKNOWN;

    private static final Map<GreetingDeliveryStatus, Set<GreetingDeliveryStatus>> ALLOWED_TRANSITIONS = Map.of(
            PENDING, EnumSet.of(PROCESSING, FAILED, SKIPPED),
            PROCESSING, EnumSet.of(SENT, FAILED, RETRYING, UNKNOWN),
            RETRYING, EnumSet.of(PROCESSING, FAILED),
            FAILED, EnumSet.of(PROCESSING, RETRYING),
            UNKNOWN, EnumSet.of(SENT, FAILED),
            SENT, EnumSet.noneOf(GreetingDeliveryStatus.class),
            SKIPPED, EnumSet.noneOf(GreetingDeliveryStatus.class));

    public boolean canTransitionTo(GreetingDeliveryStatus target) {
        return target != null && ALLOWED_TRANSITIONS.get(this).contains(target);
    }
}
