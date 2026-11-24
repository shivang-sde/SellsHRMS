package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;

public record GreetingDeliveryCountsResponse(
        int pending,
        int processing,
        int sent,
        int retrying,
        int failed,
        int skipped,
        int unknown) {

    public static GreetingDeliveryCountsResponse from(int[] counts) {
        // Index order follows GreetingDeliveryStatus ordinal: PENDING=0, PROCESSING=1,
        // SENT=2, FAILED=3, RETRYING=4, SKIPPED=5, UNKNOWN=6
        return new GreetingDeliveryCountsResponse(
                counts[GreetingDeliveryStatus.PENDING.ordinal()],
                counts[GreetingDeliveryStatus.PROCESSING.ordinal()],
                counts[GreetingDeliveryStatus.SENT.ordinal()],
                counts[GreetingDeliveryStatus.RETRYING.ordinal()],
                counts[GreetingDeliveryStatus.FAILED.ordinal()],
                counts[GreetingDeliveryStatus.SKIPPED.ordinal()],
                counts[GreetingDeliveryStatus.UNKNOWN.ordinal()]);
    }
}
