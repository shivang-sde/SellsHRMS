package com.sellspark.SellsHRMS.entity.greetings;

public enum GreetingOccurrenceStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    CANCELLED;

    /** Occurrences in these states may still prepare and claim deliveries. */
    public boolean allowsDeliveryActivity() {
        return this == PENDING || this == PROCESSING;
    }
}
