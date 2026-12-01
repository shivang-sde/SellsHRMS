package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

        Set<LocalDate> linkedDates = new HashSet<>();
        for (AttendanceSummary summary : summaries) {
            // Idempotency: this summary is already linked to this exact leave.
            if (summary.getLeave() != null && summary.getLeave().getId().equals(leave.getId())) {
                log.debug("AttendanceSummary {} already linked to leave {}; skipping",
                        summary.getId(), leave.getId());
                linkedDates.add(summary.getAttendanceDate());
                continue;
            }
            // Never steal a summary that belongs to a different leave: that would
            // strand the other leave's balance deduction. Fail loudly instead.
            if (summary.getLeave() != null) {
                throw new IllegalStateException("Leave date overlaps existing attendance regularization for summary "
                        + summary.getId() + ", leave " + summary.getLeave().getId());
            }

            summary.setLeave(leave);
            summary.setStatus(leave.getLeaveDays() != null && leave.getLeaveDays() < 1.0
                    ? AttendanceSummary.AttendanceStatus.HALF_DAY
                    : AttendanceSummary.AttendanceStatus.ON_LEAVE);
            summary.setSource(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM);
            attendanceSummaryRepository.save(summary);
            linkedDates.add(summary.getAttendanceDate());

            log.debug("Updated AttendanceSummary {} for employee {} on date {} to status {} with leave {}",
                    summary.getId(), leave.getEmployee().getId(), summary.getAttendanceDate(), summary.getStatus(),
                    leave.getId());
        }

        // Defensive post-check: every summary in the leave range must either point
        // at this leave or be explicitly reported as missing. A different leave id
        // is always a hard failure.
        List<AttendanceSummary> after = attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        leave.getEmployee().getId(), leave.getStartDate(), leave.getEndDate());
        for (AttendanceSummary summary : after) {
            if (summary.getLeave() != null && !summary.getLeave().getId().equals(leave.getId())) {
                throw new IllegalStateException("Leave date overlaps existing attendance regularization for summary "
                        + summary.getId() + ", leave " + summary.getLeave().getId());
            }
            if (summary.getLeave() == null) {
                log.warn("AttendanceSummary {} on {} was not linked to leave {} because it is not a leave summary",
                        summary.getId(), summary.getAttendanceDate(), leave.getId());
            }
        }
        LocalDate date = leave.getStartDate();
        while (!date.isAfter(leave.getEndDate())) {
            if (!linkedDates.contains(date)) {
                log.warn("No attendance summary exists for employee {} on {}; leave {} could not be linked to it",
                        leave.getEmployee().getId(), date, leave.getId());
            }
            date = date.plusDays(1);
        }
    }
}
