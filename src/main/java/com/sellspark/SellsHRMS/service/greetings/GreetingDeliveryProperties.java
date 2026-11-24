package com.sellspark.SellsHRMS.service.greetings;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "greetings.delivery")
public class GreetingDeliveryProperties {

    /**
     * Master kill switch for greeting email delivery. Disabled by default.
     * Production activation must be explicit through configuration.
     */
    private boolean enabled = false;

    /**
     * Claim lease duration for each delivery.
     */
    private Duration lease = Duration.ofMinutes(5);

    /**
     * Maximum deliveries processed per worker execution.
     */
    private int batchSize = 50;

    /**
     * Maximum delivery attempts (including the first attempt). Bounded retry policy.
     */
    private int maxAttempts = 5;

    /**
     * Backoff between retry attempts.
     */
    private Duration backoff = Duration.ofMinutes(5);

    private Scheduler scheduler = new Scheduler();

    public static class Scheduler {

        private boolean enabled = false;

        private long fixedDelayMs = 60_000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getFixedDelayMs() {
            return fixedDelayMs;
        }

        public void setFixedDelayMs(long fixedDelayMs) {
            this.fixedDelayMs = fixedDelayMs;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Duration getLease() {
        return lease;
    }

    public void setLease(Duration lease) {
        this.lease = lease;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public Duration getBackoff() {
        return backoff;
    }

    public void setBackoff(Duration backoff) {
        this.backoff = backoff;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public void setScheduler(Scheduler scheduler) {
        this.scheduler = scheduler;
    }
}
