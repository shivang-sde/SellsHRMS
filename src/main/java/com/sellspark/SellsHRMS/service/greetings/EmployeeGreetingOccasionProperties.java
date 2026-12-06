package com.sellspark.SellsHRMS.service.greetings;

import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import com.sellspark.SellsHRMS.entity.greetings.GreetingLeapDayPolicy;

@Component
@ConfigurationProperties(prefix = "greetings.employee-occasions")
public class EmployeeGreetingOccasionProperties {

    /** Local delivery time for employee birthdays and work anniversaries. */
    private LocalTime sendTime = LocalTime.of(9, 0);

    /** Explicit policy for 29 February in non-leap years. */
    private GreetingLeapDayPolicy leapDayPolicy = GreetingLeapDayPolicy.FEBRUARY_28;

    public LocalTime getSendTime() {
        return sendTime;
    }

    public void setSendTime(LocalTime sendTime) {
        this.sendTime = sendTime == null ? LocalTime.of(9, 0) : sendTime;
    }

    public GreetingLeapDayPolicy getLeapDayPolicy() {
        return leapDayPolicy == null ? GreetingLeapDayPolicy.FEBRUARY_28 : leapDayPolicy;
    }

    public void setLeapDayPolicy(GreetingLeapDayPolicy leapDayPolicy) {
        this.leapDayPolicy = leapDayPolicy == null ? GreetingLeapDayPolicy.FEBRUARY_28 : leapDayPolicy;
    }
}
