package com.sellspark.SellsHRMS.dto.attendance;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Canonical employee-day attendance state used by the dashboard hero.
 * The server owns state transitions and action legality; the UI only renders.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttendanceTodayResponse {

    private Long employeeId;
    private String employeeName;
    private String ProfilePicUrl;
    private LocalDate attendanceDate;
    private String timeZone;
    private OffsetDateTime serverTime;

    private String state;
    private String reasonCode;
    private String reason;
    private boolean canPunchIn;
    private boolean canPunchOut;

    private Long summaryId;
    private Long punchId;
    private OffsetDateTime punchIn;
    private OffsetDateTime punchOut;
    private Double workHours;
    private boolean late;
    private boolean earlyOut;
    private String remarks;

    private boolean holiday;
    private String holidayName;
    private String holidayType;
    private boolean onLeave;
    private boolean weekOff;
    private String weekOffDay;

    private String officeStart;
    private String officeClosed;
    private int lateGraceMinutes;
    private int earlyOutGraceMinutes;
    private boolean withinShiftWindow;
    private String shiftStatus;
    private boolean policyMissing;

    private MonthSummary month;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthSummary {
        private int present;
        private int halfDay;
        private int shortDay;
        private int absent;
        private int leave;
        private int holiday;
        private int weekOff;
        private int lateCount;
        private int earlyOutCount;
        private double totalHours;
    }
}
