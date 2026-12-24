package com.sellspark.SellsHRMS.notification.enums;

/**
 * Controlled set of email template keys allowed for Connect-to-HRMS delivery.
 * Only these keys may be used in the internal delivery API.
 * Unrestricted template execution is prohibited.
 */
public enum TemplateKey {

    /** Meeting invitation */
    MEETING_INVITE("meeting.invite"),

    /** Meeting invitation cancelled */
    MEETING_INVITE_CANCELLED("meeting.invite:cancelled"),

    /** Meeting response */
    MEETING_RESPONSE("meeting.response"),

    /** Meeting reminder */
    MEETING_REMINDER("meeting.reminder"),

    /** Meeting code */
    MEETING_CODE("meeting.code"),

    /** Recording started */
    MEETING_RECORDING_STARTED("meeting.recording.started"),

    /** Recording available */
    MEETING_RECORDING_AVAILABLE("meeting.recording.available"),

    /** Recording expiring */
    MEETING_RECORDING_EXPIRING("meeting.recording.expiring");

    private final String key;

    TemplateKey(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    /**
     * Validate that a template key string is an allowed key.
     * Returns the TemplateKey enum if valid, null if invalid.
     */
    public static TemplateKey fromKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        for (TemplateKey tk : values()) {
            if (tk.key.equals(key)) {
                return tk;
            }
        }
        return null;
    }
}