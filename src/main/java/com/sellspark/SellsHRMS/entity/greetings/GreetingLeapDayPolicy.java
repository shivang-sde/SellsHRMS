package com.sellspark.SellsHRMS.entity.greetings;

public enum GreetingLeapDayPolicy {
    /** Celebrate on 28 February in non-leap years. */
    FEBRUARY_28,
    /** Celebrate on 1 March in non-leap years. */
    MARCH_01,
    /** Skip the occurrence in non-leap years. */
    SKIP
}
