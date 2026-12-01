package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.dto.leave.LeaveRequestDTO;
import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSettlementService;
import com.sellspark.SellsHRMS.service.LeaveService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AttendanceLeaveSettlementServiceImpl implements AttendanceLeaveSettlementService {

    private final LeaveService leaveService;
    private final LeaveRepository leaveRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final OrganisationPolicyRepository organisationPolicyRepository;
    private final Clock clock;

    @Override
    public void processLeaveForAttendance(AttendanceSummary summary, PunchRecordResponse request) {
        if (summary.getAttendanceDate() == null) {
            throw new IllegalStateException("attendanceDate must be set before settling leave");
        }
        if (request.getLeaveTypeId() == null) {
            throw new InvalidOperationException(
                    "Leave type is required when marking attendance as ON_LEAVE or HALF_DAY");
        }

        Employee emp = summary.getEmployee();
        Organisation org = summary.getOrganisation();

        LeaveType leaveType = leaveTypeRepository.findById(request.getLeaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("LeaveType", "leave", request.getLeaveReason()));

        double days = summary.getStatus() == AttendanceSummary.AttendanceStatus.ON_LEAVE ? 1.0 : 0.5;
        Leave.DayBreakdown breakdown = Leave.DayBreakdown.FULL_DAY;
        if (summary.getStatus() == AttendanceSummary.AttendanceStatus.HALF_DAY) {
            if ("FIRST_HALF".equals(request.getHalfDayType())) {
                breakdown = Leave.DayBreakdown.FIRST_HALF;
            } else if ("SECOND_HALF".equals(request.getHalfDayType())) {
                breakdown = Leave.DayBreakdown.SECOND_HALF;
            } else {
                throw new InvalidOperationException(
                        "Half Day Type (FIRST_HALF / SECOND_HALF) is required for HALF_DAY status.");
            }
        }

        // Replace the previously linked leave (if any). Re-processing the exact same
        // leave is a no-op so an ON_LEAVE -> ON_LEAVE edit cannot double-deduct.
        Leave existingLeave = summary.getLeave();
        if (existingLeave != null) {
            boolean sameType = existingLeave.getLeaveType() != null
                    && existingLeave.getLeaveType().getId().equals(leaveType.getId());
            boolean sameDates = summary.getAttendanceDate().equals(existingLeave.getStartDate())
                    && summary.getAttendanceDate().equals(existingLeave.getEndDate());
            boolean sameDays = existingLeave.getLeaveDays() != null
                    && Double.compare(existingLeave.getLeaveDays(), days) == 0;
            if (sameType && existingLeave.getLeaveStatus() != Leave.LeaveStatus.CANCELED
                    && sameDates && sameDays) {
                log.debug("AttendanceSummary {} already linked to matching active leave {}; skipping",
                        summary.getId(), existingLeave.getId());
                return;
            }
        }

        List<Leave> overlappingLeaves = leaveRepository.findOverlappingLeaves(
                emp.getId(), summary.getAttendanceDate(), summary.getAttendanceDate());
        List<Leave> conflictingLeaves = overlappingLeaves.stream()
                .filter(leave -> existingLeave == null || !leave.getId().equals(existingLeave.getId()))
                .toList();
        if (!conflictingLeaves.isEmpty()) {
            List<Long> overlappingLeaveIds = overlappingLeaves.stream().map(Leave::getId).toList();
            log.warn(
                    "Overlapping leave records {} already exist for employee {} on {} while regularizing attendance "
                            + "summary {}. Existing records were not auto-resolved; HR must review the overlap.",
                    overlappingLeaveIds, emp.getId(), summary.getAttendanceDate(), summary.getId());
            throw new InvalidOperationException(
                    "Overlapping leave records require HR review before attendance can be regularized.");
        }

        if (leaveRepository.existsOverlappingApprovedLeave(
                emp.getId(), leaveType.getId(), summary.getAttendanceDate(), summary.getAttendanceDate(),
                existingLeave != null ? existingLeave.getId() : null)) {
            throw new InvalidOperationException(
                    "An approved leave already covers this date; reverse it before regularizing attendance.");
        }

        if (existingLeave != null) {
            leaveService.cancelLeave(existingLeave.getId(), emp.getId(), org.getId());
            summary.setLeave(null);
        }

        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisation(org)
                .orElseThrow(() -> new ResourceNotFoundException("OrganisationPolicy", "organisationId", org.getId()));

        LeaveRequestDTO dummyReq = new LeaveRequestDTO();
        dummyReq.setStartDate(summary.getAttendanceDate());
        dummyReq.setEndDate(summary.getAttendanceDate());
        dummyReq.setStartDayBreakdown(breakdown.name());
        dummyReq.setEndDayBreakdown(breakdown.name());
        dummyReq.setIsHalfDay(days == 0.5);

        // Validate Leave
        leaveService.validateLeaveAgainstTypePolicy(emp, leaveType, dummyReq, days, policy);

        String leaveYear = leaveService.getLeaveYearForDate(org.getId(), summary.getAttendanceDate());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long approverUserId = null;
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal) {
            approverUserId = ((UserPrincipal) auth.getPrincipal()).getId();
        }

        Leave newLeave = Leave.builder()
                .organisation(org)
                .employee(emp)
                .leaveType(leaveType)
                .startDate(summary.getAttendanceDate())
                .endDate(summary.getAttendanceDate())
                .startDayBreakdown(breakdown)
                .endDayBreakdown(breakdown)
                .leaveDays(days)
                .reason(request.getLeaveReason() != null ? request.getLeaveReason() : "Attendance regularization")
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .appliedOn(LocalDate.now(clock))
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear(leaveYear)
                .build();

        newLeave = leaveRepository.save(newLeave);

        // autoApproveLeave defaults to true when the field is omitted.
        boolean autoApprove = request.getAutoApproveLeave() == null
                || Boolean.TRUE.equals(request.getAutoApproveLeave());
        if (autoApprove) {
            // approveLeaveAndReturn performs the balance update without notifying or
            // syncing attendance, which would re-enter this method recursively.
            newLeave = leaveService.approveLeaveAndReturn(newLeave.getId(), approverUserId,
                    "Auto-approved via Attendance Edit", org.getId());
        }

        summary.setLeave(newLeave);
        summary.setSource(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM);

        // I5 post-check: the summary must point at a leave that actually covers it.
        if (summary.getLeave() == null
                || summary.getAttendanceDate().isBefore(newLeave.getStartDate())
                || summary.getAttendanceDate().isAfter(newLeave.getEndDate())) {
            throw new IllegalStateException("Attendance summary " + summary.getId()
                    + " is not covered by leave " + newLeave.getId());
        }
    }

    @Override
    public void reverseLeaveForAttendance(AttendanceSummary summary) {
        if (summary.getLeave() == null) {
            return;
        }
        Leave leave = summary.getLeave();
        // cancelLeave is idempotent for leaves that are already CANCELED.
        if (leave.getLeaveStatus() != Leave.LeaveStatus.CANCELED) {
            leaveService.cancelLeave(leave.getId(), leave.getEmployee().getId(), leave.getOrganisation().getId());
        }
        summary.setLeave(null);
    }
}
