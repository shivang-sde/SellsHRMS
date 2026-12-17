package com.sellspark.SellsHRMS.service.connect;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Normalisation of the {@code X-Correlation-Id} header shared by every handoff response writer
 * (controller, error advice and {@code OrganisationAccessFilter}).
 *
 * <p>Rules (PO-12(a), {@code C-06} and {@code C-07}): the header is the only channel; a canonical
 * UUID is echoed unchanged; anything absent or malformed is replaced by a fresh UUID; the generated
 * value is echoed and logged instead of the caller's raw value. Keeping one implementation prevents
 * the three writers from disagreeing about what "canonical" means.
 */
public final class HandoffCorrelationId {

    /** Header carrying the handoff correlation identifier. */
    public static final String HEADER = "X-Correlation-Id";

    /**
     * Canonical UUID shape (8-4-4-4-12). Any canonical UUID is echoed so clock/version differences do
     * not break tracing, and anything else is replaced. This also keeps caller-controlled data bounded
     * to 36 safe characters before it reaches the logs.
     */
    private static final Pattern CANONICAL_UUID = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private HandoffCorrelationId() {
    }

    /**
     * Returns the caller's correlation identifier when it is a canonical UUID, otherwise a fresh one.
     *
     * @param candidate caller-supplied value, possibly {@code null} or malformed
     * @return a canonical UUID string safe to log and echo
     */
    public static String normalise(String candidate) {
        if (candidate != null && CANONICAL_UUID.matcher(candidate).matches()) {
            return candidate;
        }
        return UUID.randomUUID().toString();
    }
}
