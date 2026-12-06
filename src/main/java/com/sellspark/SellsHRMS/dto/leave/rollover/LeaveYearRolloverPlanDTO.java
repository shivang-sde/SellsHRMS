package com.sellspark.SellsHRMS.dto.leave.rollover;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Server-computed preview of a leave-year preparation. Building it never
 * writes anything; preparation recomputes the same plan inside its transaction
 * instead of trusting these numbers.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveYearRolloverPlanDTO {

    private String leaveYear;
    private LocalDate leaveYearStart;
    private LocalDate leaveYearEnd;
    private boolean currentYear;
    private boolean carryForwardEnabled;

    @Builder.Default
    private List<LeaveYearRolloverRowDTO> rows = new ArrayList<>();

    @Builder.Default
    private List<SkippedEmployee> skippedEmployees = new ArrayList<>();

    @Builder.Default
    private List<String> leaveTypeWarnings = new ArrayList<>();

    private LeaveYearRolloverSummaryDTO summary;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SkippedEmployee {
        private Long employeeId;
        private String employeeName;
        private String employeeCode;
        private String employmentType;
        private String reason;
    }
}
