package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.dto.attendance.*;
import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.exception.AttendancePolicyException;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.notification.enums.TargetRole;
import com.sellspark.SellsHRMS.notification.event.NotificationEventData;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.repository.*;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSettlementService;
import com.sellspark.SellsHRMS.service.AttendanceService;
import com.sellspark.SellsHRMS.service.attendance.AttendancePolicyService;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.sellspark.SellsHRMS.config.UserPrincipal;

import java.util.Set;
import java.util.Collections;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AttendanceServiceImpl implements AttendanceService {

        private final PunchInOutRepository punchRepo;
    private final AttendanceSummaryRepository summaryRepo;
    private final AttendanceAuditRepository auditRepo;

    private final EmployeeRepository employeeRepo;
    private final EmployeeHierarchyUtil employeeHierarchyUtil;
    private final LeaveRepository leaveRepo;
    private final HolidayRepository holidayRepo;
    private final OrganisationPolicyRepository policyRepo;
    private final DeviceRepository deviceRepo;

    private final AttendanceLeaveSettlementService attendanceLeaveSettlementService;
    private final AttendancePolicyService attendancePolicyService;
    private final Clock clock;

    private final NotificationEventPublisher notificationEventPublisher;

    @Override
    public PunchRecordResponse punchIn(Long employeeId, PunchInRequest request) {
        return punchIn(employeeId, request, clock.instant());
    }

    private PunchRecordResponse punchIn(Long employeeId, PunchInRequest request, Instant at) {
        log.info("Processing punch in for employee: {}", employeeId);

        Employee employee = employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        ZoneId zoneId = attendancePolicyService.zoneId(employee);

        // One open punch per employee, even when it was opened on a previous date.
        List<PunchInOut> openPunches = openPunchesForUpdate(employeeId);
        if (!openPunches.isEmpty()) {
            PunchInOut activePunch = openPunches.get(0);
            log.info("Punch-in ignored for employee {}; punch {} is still open", employeeId, activePunch.getId());
            return mapToResponse(activePunch, summaryForRead(employee, activePunch), zoneId);
        }

        LocalDate attendanceDate = LocalDate.ofInstant(at, zoneId);

        AttendanceSummary existingSummary = summaryRepo
                .findByEmployeeIdAndAttendanceDate(employeeId, attendanceDate)
                .orElse(null);

        if (existingSummary != null && existingSummary.getEffectivePunchIn() != null) {
            log.info("Punch-in is idempotent for employee {} on {}", employeeId, attendanceDate);
            return mapToResponse(existingSummary.getPunchRecord(), existingSummary, zoneId);
        }

        attendancePolicyService.validatePunchIn(employee, at);
        // Determine if today is a holiday or week-off, and set the appropriate worked status.        boolean isWeekOff = attendancePolicyService.isWeekOff(attendanceDate, attendancePolicyService.requirePolicy(employee));        Optional<Holiday> holidayOpt = attendancePolicyService.holiday(employee, attendanceDate);        AttendanceSummary.AttendanceStatus workedStatus;        if (holidayOpt.isPresent()) {            workedStatus = AttendanceSummary.AttendanceStatus.HOLIDAY_WORKED;        } else if (isWeekOff) {            workedStatus = AttendanceSummary.AttendanceStatus.WEEK_OFF_WORKED;        } else {            workedStatus = null;        }        AttendanceSummary summary = existingSummary == null
                ? attendancePolicyService.newSummary(employee, attendanceDate)
                : existingSummary;

                if (summary != null && summary.getAttendanceDate() == null) {
            summary.setAttendanceDate(attendanceDate);
        }

                PunchInOut.PUNCHFROM punchedFrom = parsePunchedFrom(request.getPunchedFrom());
        PunchInOut punch = PunchInOut.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .punchIn(at)
                .punchSource(parsePunchSource(request.getSource()))
                .punchedFrom(punchedFrom)
                .attendanceDate(attendanceDate)
                .lat(request.getLat())
                .lng(request.getLng())
                .build();
        try {
            punch = punchRepo.save(punch);
        } catch (DataIntegrityViolationException e) {
            if (isOneOpenPunchViolation(e)) {
                throw new AttendancePolicyException("MULTIPLE_ACTIVE_PUNCHES",
                        "Another open punch already exists for this employee. Close it before punching in again.");
            }
            throw e;
        }

        if (workedStatus != null) {
            summary.setStatus(workedStatus);
        } else {
            summary.setStatus(AttendanceSummary.AttendanceStatus.PRESENT);
        }
        summary.setPunchRecord(punch);
        summary.setEffectivePunchIn(at);
        summary.setSource(AttendanceSummary.AttendanceSource.PUNCH_SYSTEM);
        summary.setRemarks("Punched in via " + punchedFrom.name());
        summary.setIsLate(attendancePolicyService.isLate(employee, at));
        summary.setIsEarlyOut(false);

        summaryRepo.save(summary);
        summaryRepo.flush();
        log.info("Punch in successful for employee: {}", employee.getEmployeeCode());
        return mapToResponse(punch, summary, zoneId);
    }

    @Override
    public PunchRecordResponse punchOut(Long employeeId, PunchOutRequest request) {
        return punchOut(employeeId, request, clock.instant());
    }

    private PunchRecordResponse punchOut(Long employeeId, PunchOutRequest request, Instant at) {
        log.info("Processing punch out for employee: {}", employeeId);

        Employee employee = employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        ZoneId zoneId = attendancePolicyService.zoneId(employee);

        List<PunchInOut> openPunches = openPunchesForUpdate(employeeId);
        if (openPunches.isEmpty()) {
            AttendanceSummary todaySummary = summaryRepo
                    .findForRead(employeeId, LocalDate.ofInstant(at, zoneId))
                    .orElse(null);
            if (todaySummary != null && todaySummary.getEffectivePunchOut() != null) {
                return mapToResponse(todaySummary.getPunchRecord(), todaySummary, zoneId);
            }
            throw new AttendancePolicyException("NO_OPEN_PUNCH", "You are not currently punched in.");
        }

        PunchInOut punch = openPunches.get(0);
        if (punch.getPunchOut() != null) {
            return mapToResponse(punch, summaryForRead(employee, punch), zoneId);
        }

        if (at.isBefore(punch.getPunchIn())) {
            throw new InvalidOperationException("Punch out time cannot be before punch in time");
        }

        punch.setPunchOut(at);
        double hours = Math.max(0, Duration.between(punch.getPunchIn(), at).toMinutes() / 60.0);
        hours = Math.round(hours * 100.0) / 100.0;
        punch.setWorkHours(hours);
        if (punch.getAttendanceDate() == null) {
            // Legacy rows created before attendance_date was stamped.
            punch.setAttendanceDate(LocalDate.ofInstant(punch.getPunchIn(), zoneId));
        }
        punchRepo.save(punch);

        if (punch.getAttendanceDate() == null) {
            punch.setAttendanceDate(LocalDate.ofInstant(punch.getPunchIn(), zoneId));
        }

        AttendanceSummary summary = summaryRepo
                .findByEmployeeIdAndAttendanceDate(employeeId, punch.getAttendanceDate())
                .orElseGet(() -> attendancePolicyService.newSummary(employee, punch.getAttendanceDate()));

        if (summary != null && summary.getAttendanceDate() == null) {
            summary.setAttendanceDate(punch.getAttendanceDate());
        }

        OrganisationPolicy policy = policyRepo.findByOrganisation(employee.getOrganisation()).orElse(null);
        double fullDayHours = policy != null && policy.getStandardDailyHours() != null
                ? policy.getStandardDailyHours()
                : 8.0;
        double halfDayHours = fullDayHours / 2;

        summary.setPunchRecord(punch);
        summary.setEffectivePunchIn(punch.getPunchIn());
        summary.setEffectivePunchOut(at);
        summary.setWorkHours(hours);
        summary.setSource(AttendanceSummary.AttendanceSource.PUNCH_SYSTEM);

        if (hours >= fullDayHours) {
            summary.setStatus(AttendanceSummary.AttendanceStatus.PRESENT);
        } else if (hours >= halfDayHours) {
            summary.setStatus(AttendanceSummary.AttendanceStatus.HALF_DAY);
            summary.setRemarks("Half day - worked " + String.format("%.2f", hours) + " hours");
        } else {
            summary.setStatus(AttendanceSummary.AttendanceStatus.SHORT_DAY);
            summary.setRemarks("Short day - worked " + String.format("%.2f", hours) + " hours");
        }

        boolean crossesMidnight = !punch.getAttendanceDate().equals(LocalDate.ofInstant(at, zoneId));
        summary.setIsEarlyOut(!crossesMidnight && attendancePolicyService.isEarlyOut(employee, at));
        summaryRepo.save(summary);

        return mapToResponse(punch, summary, zoneId);
    }

    @Override
    public AttendanceTodayResponse getTodayState(Long employeeId) {
        return attendancePolicyService.getToday(employeeId);
    }

    private AttendanceSummary summaryForRead(Employee employee, PunchInOut punch) {
        LocalDate date = punch.getAttendanceDate() != null
                ? punch.getAttendanceDate()
                : LocalDate.ofInstant(punch.getPunchIn(), attendancePolicyService.zoneId(employee));
        return summaryRepo.findForRead(employee.getId(), date)
                .orElseGet(() -> attendancePolicyService.newSummary(employee, date));
    }

    private List<PunchInOut> openPunchesForUpdate(Long employeeId) {
        List<PunchInOut> openPunches = punchRepo.findOpenPunchesByEmployeeForUpdate(employeeId);
        if (openPunches.size() > 1) {
            log.error("Employee {} has {} open punches: {}", employeeId, openPunches.size(),
                    openPunches.stream().map(PunchInOut::getId).toList());
            throw new AttendancePolicyException("MULTIPLE_ACTIVE_PUNCHES",
                    "Multiple open punch records were found for your account. Contact HR to reconcile your attendance.");
        }
        return openPunches;
    }

    private void requireNoOtherOpenPunch(Long employeeId, Long punchId) {
        boolean anotherOpen = punchRepo.findOpenPunchesByEmployee(employeeId).stream()
                .anyMatch(open -> !Objects.equals(open.getId(), punchId));
        if (anotherOpen) {
            throw new AttendancePolicyException("MULTIPLE_ACTIVE_PUNCHES",
                    "This edit would create a second open punch for the employee. Close the other open punch first.");
        }
    }

    private boolean isOneOpenPunchViolation(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException constraintViolation) {
                String constraintName = constraintViolation.getConstraintName();
                if (constraintName != null
                        && constraintName.toLowerCase(Locale.ROOT).contains("one_open_punch_per_employee")) {
                    return true;
                }
            }
            String message = cause.getMessage();
            if (message != null
                    && message.toLowerCase(Locale.ROOT).contains("one_open_punch_per_employee")) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    @Override
    public PunchRecordResponse updateAttendance(PunchRecordResponse request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        Long currentEmployeeId = principal.getEmployeeId();
        String role = principal.getSystemRole();
        boolean isOrgAdmin = "ORG_ADMIN".equals(role) || "SUPER_ADMIN".equals(role);

        AttendanceSummary summaryReference = summaryRepo.findById(request.getSummaryId())
                .orElseThrow(() -> new ResourceNotFoundException("Attendance summary not found"));
        AttendanceSummary summary = summaryRepo
                .findByEmployeeIdAndAttendanceDate(
                        summaryReference.getEmployee().getId(), summaryReference.getAttendanceDate())
                .orElseThrow(() -> new ResourceNotFoundException("Attendance summary not found"));

        if (summary.getEmployee() == null) {
            throw new InvalidOperationException("Attendance summary has no associated employee");
        }
        if (summary.getOrganisation() == null
                || (!"SUPER_ADMIN".equals(role)
                        && !Objects.equals(summary.getOrganisation().getId(), principal.getOrganisationId()))) {
            throw new InvalidOperationException("You are not authorized to edit this attendance record");
        }

        // Require a reason for manual changes.
        String reason = request.getRemarks();
        if (reason == null || reason.isBlank()) {
            throw new InvalidOperationException("A reason is required for manual attendance changes");
        }

        // Capture old values before overwriting.
        Instant oldPunchIn = summary.getEffectivePunchIn();
        Instant oldPunchOut = summary.getEffectivePunchOut();
        String oldSummaryStatus = summary.getStatus() != null ? summary.getStatus().name() : null;

        Long targetEmployeeId = summary.getEmployee().getId();

        if (!isOrgAdmin) {
            if (targetEmployeeId.equals(currentEmployeeId)) {
                throw new InvalidOperationException("You cannot edit your own attendance record");
            }

            Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(currentEmployeeId);
            if (!subordinateIds.contains(targetEmployeeId)) {
                throw new InvalidOperationException("You are not authorized to edit this attendance record");
            }
        }

        ZoneId zoneId = ZoneId.of(summary.getOrganisation().getTimeZone());
        Instant punchIn = request.getPunchIn() != null ? request.getPunchIn().atZone(zoneId).toInstant() : null;
        Instant punchOut = request.getPunchOut() != null ? request.getPunchOut().atZone(zoneId).toInstant() : null;

        if (punchIn != null && punchOut != null && punchIn.isAfter(punchOut)) {
            throw new InvalidOperationException("Punch In time cannot be after Punch Out time");
        }

        OrganisationPolicy policy = policyRepo.findByOrganisation(summary.getOrganisation())
                .orElseThrow(() -> new ResourceNotFoundException("Organisation policy", "policy",
                        summary.getOrganisation().getName()));

        Double workHours = 0.0;
        if (punchIn != null && punchOut != null) {
            workHours = Duration.between(punchIn, punchOut).toMinutes() / 60.0;
        }

        boolean isLate = false;
        if (punchIn != null) {
            LocalDateTime punchInDateTime = LocalDateTime.ofInstant(punchIn, zoneId);
            LocalTime allowedTime = policy.getOfficeStart().plusMinutes(policy.getLateGraceMinutes());
            if (punchInDateTime.toLocalTime().isAfter(allowedTime)) {
                isLate = true;
            }
        }

        boolean isEarlyOut = false;
        if (punchOut != null) {
            LocalDateTime punchOutDateTime = LocalDateTime.ofInstant(punchOut, zoneId);
            LocalTime allowedExit = policy.getOfficeClosed().minusMinutes(policy.getEarlyOutGraceMinutes());
            if (punchOutDateTime.toLocalTime().isBefore(allowedExit)) {
                isEarlyOut = true;
            }
        }

        PunchInOut punch = summary.getPunchRecord();

        if (punch != null) {
            punch.setPunchIn(punchIn);
            punch.setPunchOut(punchOut);
            punch.setWorkHours(workHours);

            if (request.getPunchSource() != null && !request.getPunchSource().isBlank()) {
                punch.setPunchSource(PunchInOut.Source.valueOf(request.getPunchSource()));
            }
            if (request.getPunchedFrom() != null && !request.getPunchedFrom().isBlank()) {
                punch.setPunchedFrom(PunchInOut.PUNCHFROM.valueOf(request.getPunchedFrom()));
            }
            if (punchIn != null) {
                punch.setAttendanceDate(LocalDate.ofInstant(punchIn, zoneId));
            }
            if (punchOut == null) {
                requireNoOtherOpenPunch(targetEmployeeId, punch.getId());
            }
            punchRepo.save(punch);
        }

        summary.setEffectivePunchIn(punchIn);
        summary.setEffectivePunchOut(punchOut);
        summary.setWorkHours(workHours);

        // Status is still updated from request if UI permits, but derived flags are
        // backend authoritative
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            AttendanceSummary.AttendanceStatus newStatus = AttendanceSummary.AttendanceStatus
                    .valueOf(request.getStatus());
            AttendanceSummary.AttendanceStatus oldStatus = summary.getStatus();
            summary.setStatus(newStatus);

            boolean wasOnLeave = (oldStatus == AttendanceSummary.AttendanceStatus.ON_LEAVE
                    || oldStatus == AttendanceSummary.AttendanceStatus.HALF_DAY);
            boolean isOnLeave = (newStatus == AttendanceSummary.AttendanceStatus.ON_LEAVE
                    || newStatus == AttendanceSummary.AttendanceStatus.HALF_DAY);

            if (isOnLeave) {
                attendanceLeaveSettlementService.processLeaveForAttendance(summary, request);
            } else if (wasOnLeave && summary.getLeave() != null) {
                attendanceLeaveSettlementService.reverseLeaveForAttendance(summary);
            }
        }

        summary.setIsLate(isLate);
        summary.setIsEarlyOut(isEarlyOut);

        if (request.getRemarks() != null) {
            summary.setRemarks(request.getRemarks());
        }
        summaryRepo.save(summary);

        // Write audit record for the manual change.
        try {
            AttendanceAudit audit = AttendanceAudit.builder()
                    .organisationId(summary.getOrganisation().getId())
                    .summaryId(summary.getId())
                    .employeeId(targetEmployeeId)
                    .editorId(principal.getEmployeeId())
                    .editorRole(role)
                    .attendanceDate(summary.getAttendanceDate())
                    .oldPunchIn(oldPunchIn)
                    .oldPunchOut(oldPunchOut)
                    .oldStatus(oldSummaryStatus)
                    .newPunchIn(punchIn)
                    .newPunchOut(punchOut)
                    .newStatus(summary.getStatus() != null ? summary.getStatus().name() : null)
                    .reason(reason)
                    .build();
            auditRepo.save(audit);
        } catch (Exception ex) {
            log.error("Failed to write attendance audit record: {}", ex.getMessage());
        }

        notificationEventPublisher.publish(
                NotificationEventData.builder()
                        .orgId(summary.getOrganisation().getId())
                        .eventCode("ATTENDANCE_REGULARIZED")
                        .targetRole(TargetRole.EMPLOYEE)
                        .recipientEmail(summary.getEmployee().getEmail())
                        .recipientName(summary.getEmployee().getFullName())
                        .templateVariables(Map.of(
                                "employeeName", summary.getEmployee().getFullName(),
                                "date", summary.getAttendanceDate().toString(),
                                "workHours", summary.getWorkHours().toString()))
                        .build());

        return mapToResponse(punch, summary, zoneId);
    }

    @Override
    public List<PunchRecordResponse> getOrgAttendanceByRange(
            Long orgId,
            LocalDate startDate,
            LocalDate endDate) {

        List<AttendanceSummary> summaries = summaryRepo
                .findWithEmployeeAndDepartmentByEmployeeIdAndDateRange(orgId, startDate, endDate);

        summaries = filterSummariesByPermission(summaries);

        ZoneId zoneId = summaries.stream()
                .findFirst()
                .map(s -> ZoneId.of(s.getOrganisation().getTimeZone()))
                .orElse(ZoneId.systemDefault());

        List<PunchRecordResponse> response = summaries.stream()
                .map(summary -> mapToResponse(summary.getPunchRecord(), summary, zoneId))
                .collect(Collectors.toList());

        return response;
    }

    @Override
    public PunchRecordResponse getTodayPunch(Long employeeId) {
        Employee emp = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        ZoneId zoneId = ZoneId.of(emp.getOrganisation().getTimeZone());
        LocalDate today = LocalDate.now(zoneId);

        AttendanceSummary summary = summaryRepo
                .findForRead(employeeId, today)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found"));

        if (summary.getPunchRecord() != null) {
            return mapToResponse(summary.getPunchRecord(), summary, zoneId);
        }

        // Return empty response if no punch yet
        PunchRecordResponse response = new PunchRecordResponse();
        response.setEmployeeId(employeeId);
        response.setStatus(summary.getStatus().name());
        return response;
    }

    @Override
    public List<PunchRecordResponse> getEmployeeAttendance(
            Long employeeId,
            LocalDate startDate,
            LocalDate endDate) {

        List<AttendanceSummary> summaries = summaryRepo
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(employeeId, startDate, endDate);

        ZoneId zoneId = summaries.isEmpty()
                ? ZoneId.systemDefault()
                : ZoneId.of(summaries.get(0).getEmployee().getOrganisation().getTimeZone());

        return summaries.stream()
                .map(summary -> mapToResponse(summary.getPunchRecord(), summary, zoneId))
                .collect(Collectors.toList());
    }

    @Override
    public List<PunchRecordResponse> getOrgAttendanceByDate(Long orgId, LocalDate date) {
        List<AttendanceSummary> summaries = summaryRepo
                .findByOrganisationIdAndAttendanceDateOrderByAttendanceDateDesc(orgId, date);

        if (summaries.isEmpty()) {
            return Collections.emptyList();
        }

        summaries = filterSummariesByPermission(summaries);

        if (summaries.isEmpty()) {
            return Collections.emptyList();
        }

        ZoneId zoneId = ZoneId.of(summaries.get(0).getOrganisation().getTimeZone());

        return summaries.stream()
                .map(summary -> {
                    PunchRecordResponse response = new PunchRecordResponse();
                    response.setSummaryId(summary.getId());
                    Employee emp = summary.getEmployee();
                    if (emp != null) {
                        response.setEmployeeId(emp.getId());
                        response.setEmployeeName(emp.getFirstName() + " " + emp.getLastName());
                        response.setEmployeeCode(emp.getEmployeeCode());
                        response.setDepartment(emp.getDepartment().getName());
                    }
                    response.setStatus(summary.getStatus() != null ? summary.getStatus().name() : "UNKNOWN");
                    response.setWorkHours(summary.getWorkHours() != null ? summary.getWorkHours() : 0.0);
                    response.setPunchIn(safeConvert(summary.getEffectivePunchIn(), zoneId));
                    response.setPunchOut(safeConvert(summary.getEffectivePunchOut(), zoneId));
                    response.setIsLate(summary.getIsLate());
                    response.setIsEarlyOut(summary.getIsEarlyOut());
                    response.setRemarks(summary.getRemarks());

                    PunchInOut punch = summary.getPunchRecord();
                    if (punch != null) {
                        response.setPunchId(punch.getId());
                        response.setPunchSource(punch.getPunchSource().name());
                    } else {
                        response.setPunchSource("SYSTEM");
                    }

                    return response;
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<PunchRecordResponse> getOrgAttendanceByDateSystem(Long orgId, LocalDate date) {
        List<AttendanceSummary> summaries = summaryRepo
                .findWithEmployeeAndDepartmentByOrgAndDate(orgId, date);

        if (summaries.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        ZoneId zoneId = ZoneId.of(summaries.get(0).getOrganisation().getTimeZone() != null 
                ? summaries.get(0).getOrganisation().getTimeZone() : "Asia/Kolkata");

        return summaries.stream()
                .map(summary -> mapToResponse(summary.getPunchRecord(), summary, zoneId))
                .collect(Collectors.toList());
    }

    @Override
    public List<AttendanceSummary> getOrgAttendanceSummary(Long orgId, LocalDate date) {
        List<AttendanceSummary> summaries = summaryRepo
                .findByOrganisationIdAndAttendanceDateOrderByAttendanceDateDesc(orgId, date);
        return filterSummariesByPermission(summaries);
    }

    @Override
    public List<PunchRecordResponse> getTodayOrgAttendance(Long orgId) {
        return getOrgAttendanceByDate(orgId, LocalDate.now());
    }

    @Override
    public AttendanceSummaryResponse getAttendanceSummary(
            Long employeeId,
            LocalDate startDate,
            LocalDate endDate) {

        List<AttendanceSummary> summaries = summaryRepo
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(employeeId, startDate, endDate);

        Employee employee = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        AttendanceSummaryResponse response = new AttendanceSummaryResponse();
        response.setEmployeeId(employeeId);
        response.setEmployeeName(employee.getFirstName() + " " + employee.getLastName());

        int totalPresent = 0;
        int totalAbsent = 0;
        double totalHours = 0;
        int lateCount = 0;
        int earlyOutCount = 0;

        for (AttendanceSummary summary : summaries) {
            switch (summary.getStatus()) {
                case PRESENT:
                case HALF_DAY:
                    totalPresent++;
                    break;
                case ABSENT:
                    totalAbsent++;
                    break;
                default:
                    break;
            }

            if (summary.getWorkHours() != null) {
                totalHours += summary.getWorkHours();
            }

            if (Boolean.TRUE.equals(summary.getIsLate())) {
                lateCount++;
            }

            if (Boolean.TRUE.equals(summary.getIsEarlyOut())) {
                earlyOutCount++;
            }
        }

        response.setTotalDaysPresent(totalPresent);
        response.setTotalDaysAbsent(totalAbsent);
        response.setTotalWorkHours(totalHours);
        response.setLateCheckIns(lateCount);
        response.setEarlyCheckOuts(earlyOutCount);

        return response;
    }

    // Helper method to map entity to response
    private PunchRecordResponse mapToResponse(PunchInOut punch, AttendanceSummary summary, ZoneId zoneId) {
        PunchRecordResponse response = new PunchRecordResponse();

        // Punch details
        if (punch != null) {
            response.setPunchId(punch.getId());
            response.setPunchedFrom(punch.getPunchedFrom() == null ? "SYSTEM" : punch.getPunchedFrom().name());
            response.setPunchSource(
                    punch.getPunchSource() != null && !"null".equals(punch.getPunchSource().name())
                            ? punch.getPunchSource().name()
                            : "SYSTEM");
        } else {
            response.setPunchId(0L);
            response.setPunchSource("SYSTEM");
            response.setPunchedFrom("SYSTEM");
        }

        response.setSummaryId(summary.getId());

        // Employee details
        Employee emp = summary.getEmployee();
        if (emp != null) {
            response.setEmployeeId(emp.getId());

            String firstName = emp.getFirstName() != null ? emp.getFirstName() : "";
            String lastName = emp.getLastName() != null ? emp.getLastName() : "";
            response.setEmployeeName((firstName + " " + lastName).trim());

            response.setEmployeeCode(emp.getEmployeeCode() != null ? emp.getEmployeeCode() : "N/A");
            response.setDepartment(emp.getDepartment() != null ? emp.getDepartment().getName() : "Unassigned");
        } else {
            response.setEmployeeId(0L);
            response.setEmployeeName("Unknown Employee");
            response.setEmployeeCode("N/A");
            response.setDepartment("Unassigned");
        }

        // Attendance data
        response.setAttendanceDate(
                summary.getAttendanceDate() != null ? summary.getAttendanceDate().toString() : "N/A");
        response.setPunchIn(
                summary.getEffectivePunchIn() != null ? safeConvert(summary.getEffectivePunchIn(), zoneId) : null);
        response.setPunchOut(
                summary.getEffectivePunchOut() != null ? safeConvert(summary.getEffectivePunchOut(), zoneId) : null);
        response.setWorkHours(summary.getWorkHours() != null ? summary.getWorkHours() : 0.0);

        response.setIsLate(summary.getIsLate() != null ? summary.getIsLate() : false);
        response.setIsEarlyOut(summary.getIsEarlyOut() != null ? summary.getIsEarlyOut() : false);

        response.setStatus(summary.getStatus() != null ? summary.getStatus().name() : "UNKNOWN");
        response.setRemarks(summary.getRemarks() != null ? summary.getRemarks() : "No remarks");

        return response;
    }

    private List<AttendanceSummary> filterSummariesByPermission(List<AttendanceSummary> summaries) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return Collections.emptyList();
        }
        Object princ = auth.getPrincipal();
        if (!(princ instanceof UserPrincipal)) {
            return Collections.emptyList();
        }

        UserPrincipal principal = (UserPrincipal) princ;

        // ORG_ADMIN and SUPER_ADMIN have all access implicitly
        if ("ORG_ADMIN".equals(principal.getSystemRole()) || "SUPER_ADMIN".equals(principal.getSystemRole())) {
            return summaries;
        }

        if (principal.hasAnyPermission("EMPLOYEE_VIEW_ALL")) {
            return summaries;
        } else if (principal.hasAnyPermission("EMPLOYEE_VIEW_TEAM")) {
            Long empId = principal.getEmployeeId();
            if (empId == null)
                return Collections.emptyList();

            Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(empId);
            if (subordinateIds == null || subordinateIds.isEmpty()) {
                return Collections.emptyList();
            }

            return summaries.stream()
                    .filter(s -> s.getEmployee() != null && subordinateIds.contains(s.getEmployee().getId()))
                    .collect(Collectors.toList());
        } else {
            return Collections.emptyList(); // Unauthorized to view org level data
        }
    }

private LocalDateTime safeConvert(Instant instant, ZoneId zoneId) {
    return instant != null ? LocalDateTime.ofInstant(instant, zoneId) : null;
}

    private PunchInOut.Source parsePunchSource(String value) {
        if (value == null || value.isBlank()) {
            log.warn("Punch source missing, defaulting to WEB");
            return PunchInOut.Source.WEB;
        }
        try {
            return PunchInOut.Source.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.error("Invalid punch source: {}", value);
            return PunchInOut.Source.WEB;
        }
    }

    private PunchInOut.PUNCHFROM parsePunchedFrom(String value) {
        if (value == null || value.isBlank()) {
            log.warn("PunchedFrom value missing, defaulting to WFO");
            return PunchInOut.PUNCHFROM.WFO; // or return null if you prefer optional
        }
        try {
            return PunchInOut.PUNCHFROM.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.error("Invalid punchedFrom value: {}", value);
            throw new InvalidOperationException("Invalid punchedFrom value: " + value);
        }
    }

    @Override
    public PunchRecordResponse processDevicePunch(String apiKey, DevicePunchRequest request) {
        log.info("Processing device punch for api key: {}", apiKey);

        Device device = deviceRepo.findByApiKey(apiKey)
                .orElseThrow(() -> new InvalidOperationException("Invalid API Key"));

        if (device.getStatus() != Device.Status.ACTIVE) {
            throw new InvalidOperationException("Device is inactive");
        }
        ZoneId zoneId = ZoneId.of(device.getOrganisation().getTimeZone());

        Employee employee;

        if (request.getBiometricId() != null && !request.getBiometricId().isBlank()) {
            employee = employeeRepo.findByOrganisationIdAndBiometricId(
                    device.getOrganisation().getId(),
                    request.getBiometricId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with Biometric ID: " + request.getBiometricId()));
        } else if (request.getEmployeeCode() != null && !request.getEmployeeCode().isBlank()) {
            employee = employeeRepo.findByOrganisationIdAndEmployeeCode(
                    device.getOrganisation().getId(),
                    request.getEmployeeCode())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with Code: " + request.getEmployeeCode()));
        } else {
            throw new InvalidOperationException("Either Employee Code or Biometric ID must be provided");
        }

        // Ensure strict tenant isolation (redundant with the query above but good for
        // safety)
        if (!employee.getOrganisation().getId().equals(device.getOrganisation().getId())) {
            throw new InvalidOperationException("Employee does not belong to the device's organisation");
        }

        Instant effectiveTime = request.getTimestamp() != null ? request.getTimestamp() : clock.instant();

        if ("IN".equalsIgnoreCase(request.getAction())) {
            PunchInRequest punchInRequest = new PunchInRequest();
            punchInRequest.setClientTimestamp(request.getTimestamp());
            punchInRequest.setSource(PunchInOut.Source.BIOMETRIC.name());
            punchInRequest.setLat(request.getLat());
            punchInRequest.setLng(request.getLng());
            punchInRequest.setPunchedFrom(PunchInOut.PUNCHFROM.WFO.name()); // Assume WFO for devices
            return punchIn(employee.getId(), punchInRequest, effectiveTime);
        } else if ("OUT".equalsIgnoreCase(request.getAction())) {
            PunchOutRequest punchOutRequest = new PunchOutRequest();
            punchOutRequest.setClientTimestamp(request.getTimestamp());
            return punchOut(employee.getId(), punchOutRequest, effectiveTime);
        } else {
            throw new InvalidOperationException("Invalid action: " + request.getAction());
        }
    }

}