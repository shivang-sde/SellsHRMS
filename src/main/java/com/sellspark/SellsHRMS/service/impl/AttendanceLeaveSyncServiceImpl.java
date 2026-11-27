package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AttendanceLeaveSyncServiceImpl implements com.sellspark.SellsHRMS.service.AttendanceLeaveSyncService {

    private final AttendanceSummaryRepository attendanceSummaryRepository;

    @Override
    public void syncApprovedLeaveToAttendance(Leave leave) {
        log.info("Synchronizing approved leave {} to attendance summaries for employee {}",
                leave.getId(), leave.getEmployee().getId());

        List<AttendanceSummary> summaries = attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        leave.getEmployee().getId(), leave.getStartDate(), leave.getEndDate());

        for (AttendanceSummary summary : summaries) {
            // Idempotency: this summary is already linked to this exact leave.
            if (summary.getLeave() != null && summary.getLeave().getId().equals(leave.getId())) {
                log.debug("AttendanceSummary {} already linked to leave {}; skipping",
                        summary.getId(), leave.getId());
                continue;
            }
            // Never steal a summary that belongs to a different leave; HR must resolve that.
            if (summary.getLeave() != null) {
                log.warn("AttendanceSummary {} on {} is already linked to leave {} (different from leave {}). "
                                + "Skipping; resolve manually.",
                        summary.getId(), summary.getAttendanceDate(), summary.getLeave().getId(), leave.getId());
                continue;
            }

            summary.setLeave(leave);
            summary.setStatus(leave.getLeaveDays() != null && leave.getLeaveDays() < 1.0
                    ? AttendanceSummary.AttendanceStatus.HALF_DAY
                    : AttendanceSummary.AttendanceStatus.ON_LEAVE);
            summary.setSource(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM);
            attendanceSummaryRepository.save(summary);

            log.debug("Updated AttendanceSummary {} for employee {} on date {} to status {} with leave {}",
                    summary.getId(), leave.getEmployee().getId(), summary.getAttendanceDate(), summary.getStatus(),
                    leave.getId());
        }
    }
}
