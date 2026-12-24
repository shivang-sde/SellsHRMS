package com.sellspark.SellsHRMS.service.attendance;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse.MonthSummary;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Holiday;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.PunchInOut;
import com.sellspark.SellsHRMS.exception.AttendancePolicyException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeInactiveException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.HolidayRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.PunchInOutRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttendancePolicyService {

    private static final String DEFAULT_ZONE = "Asia/Kolkata";
    private static final LocalTime DEFAULT_START = LocalTime.of(10, 0);
    private static final LocalTime DEFAULT_CLOSED = LocalTime.of(19, 0);
    private static final int DEFAULT_LATE_GRACE = 10;
    private static final int DEFAULT_EARLY_GRACE = 10;

    private final EmployeeRepository employeeRepo;
    private final AttendanceSummaryRepository summaryRepo;
    private final HolidayRepository holidayRepo;
    private final LeaveRepository leaveRepo;
    private final OrganisationPolicyRepository policyRepo;
    private final PunchInOutRepository punchRepo;
    private final Clock clock;

    public AttendanceTodayResponse getToday(Long employeeId) {
        Employee employee = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        return buildState(employee, clock.instant());
    }

    public ZoneId zoneId(Employee employee) {
        String zone = employee.getOrganisation() == null ? null : employee.getOrganisation().getTimeZone();
        return ZoneId.of(zone == null || zone.isBlank() ? DEFAULT_ZONE : zone);
    }

    public void validatePunchIn(Employee employee, Instant at) {
        if (employee.getStatus() != Employee.EmployeeStatus.ACTIVE) {
            throw new EmployeeInactiveException(employee.getEmployeeCode());
        }
        OrganisationPolicy policy = policyFor(employee)
                .orElseThrow(() -> new AttendancePolicyException(
                        "POLICY_MISSING", "Attendance policy is not configured. Contact your administrator."));
        ZoneId zone = zoneId(employee);
        LocalDate date = LocalDate.ofInstant(at, zone);

        if (approvedLeave(employee, date).isPresent()) {
            throw new AttendancePolicyException("ON_LEAVE", "You are on approved leave today.");
        }
        // Allow punch-in on holidays and week-offs; the status will be recorded accordingly.
        // The shift-window check below still applies for normal working days.
        // Allow punch-in on holidays and week-offs; the status will be recorded accordingly.
        // The shift-window check below still applies for normal working days.
        if (!isWeekOff(date, policy) && !holiday(employee, date).isPresent()) {
            ShiftWindow window = shiftWindow(policy, LocalTime.ofInstant(at, zone));
            if (!window.within()) {
                String code = "BEFORE_SHIFT".equals(window.status()) ? "BEFORE_SHIFT" : "AFTER_SHIFT";
                String message = "BEFORE_SHIFT".equals(window.status())
                        ? "Punch-in opens at " + window.punchWindowOpen() + "."
                        : "Punch-in is closed for today.";
                throw new AttendancePolicyException(code, message);
            }
        }
    }

    public boolean isLate(Employee employee, Instant at) {
        OrganisationPolicy policy = policyFor(employee).orElse(null);
        if (policy == null || policy.getOfficeStart() == null) {
            return false;
        }
        LocalTime allowed = policy.getOfficeStart()
                .plusMinutes(value(policy.getLateGraceMinutes(), DEFAULT_LATE_GRACE));
        return LocalTime.ofInstant(at, zoneId(employee)).isAfter(allowed);
    }

    public boolean isEarlyOut(Employee employee, Instant at) {
        OrganisationPolicy policy = policyFor(employee).orElse(null);
        if (policy == null || policy.getOfficeClosed() == null) {
            return false;
        }
        LocalTime allowed = policy.getOfficeClosed()
                .minusMinutes(value(policy.getEarlyOutGraceMinutes(), DEFAULT_EARLY_GRACE));
        return LocalTime.ofInstant(at, zoneId(employee)).isBefore(allowed);
    }

    public AttendanceSummary newSummary(Employee employee, LocalDate date) {
        return AttendanceSummary.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .attendanceDate(date)
                .status(AttendanceSummary.AttendanceStatus.PENDING)
                .source(AttendanceSummary.AttendanceSource.PUNCH_SYSTEM)
                .remarks("Awaiting punch (created on demand)")
                .build();
    }

    public MonthSummary monthSummary(Employee employee, LocalDate date) {
        LocalDate start = date.withDayOfMonth(1);
        LocalDate end = date.withDayOfMonth(date.lengthOfMonth());
        List<AttendanceSummary> rows = summaryRepo
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        employee.getId(), start, end);

        int present = 0;
        int halfDay = 0;
        int shortDay = 0;
        int absent = 0;
        int leave = 0;
        int holiday = 0;
        int weekOff = 0;
        int late = 0;
        int earlyOut = 0;
        double totalHours = 0;

        for (AttendanceSummary row : rows) {
            if (row.getStatus() != null) {
                switch (row.getStatus()) {
                    case PRESENT, WFH, ON_DUTY, HOLIDAY_WORKED, WEEK_OFF_WORKED -> present++;
                    case HALF_DAY -> halfDay++;
                    case SHORT_DAY -> shortDay++;
                    case ABSENT -> absent++;
                    case ON_LEAVE -> leave++;
                    case HOLIDAY -> holiday++;
                    case WEEK_OFF -> weekOff++;
                    default -> {
                    }
                }
            }
            if (Boolean.TRUE.equals(row.getIsLate())) {
                late++;
            }
            if (Boolean.TRUE.equals(row.getIsEarlyOut())) {
                earlyOut++;
            }
            if (row.getWorkHours() != null) {
                totalHours += row.getWorkHours();
            }
        }

        return MonthSummary.builder()
                .present(present)
                .halfDay(halfDay)
                .shortDay(shortDay)
                .absent(absent)
                .leave(leave)
                .holiday(holiday)
                .weekOff(weekOff)
                .lateCount(late)
                .earlyOutCount(earlyOut)
                .totalHours(Math.round(totalHours * 100.0) / 100.0)
                .build();
    }

    public OrganisationPolicy requirePolicy(Employee employee) {
        return policyFor(employee)
                .orElseThrow(() -> new AttendancePolicyException(
                        "POLICY_MISSING", "Attendance policy is not configured. Contact your administrator."));
    }

    private AttendanceTodayResponse buildState(Employee employee, Instant now) {
        ZoneId zone = zoneId(employee);
        LocalDate date = LocalDate.ofInstant(now, zone);
        Optional<OrganisationPolicy> policyOpt = policyFor(employee);
        OrganisationPolicy policy = policyOpt.orElse(null);
        Holiday holiday = holiday(employee, date).orElse(null);
        Leave leave = approvedLeave(employee, date).orElse(null);
        AttendanceSummary summary = summaryRepo.findForRead(employee.getId(), date).orElse(null);

        // A punch opened before midnight remains the current state until closed.
        // More than one open punch is inconsistent data: fail closed instead of choosing one.
        List<PunchInOut> openPunches = punchRepo.findOpenPunchesByEmployee(employee.getId());
        boolean multipleOpenPunches = openPunches.size() > 1;
        PunchInOut activePunch = openPunches.size() == 1 ? openPunches.get(0) : null;
        if (activePunch != null && (summary == null || summary.getEffectivePunchIn() == null)) {
            LocalDate punchDate = activePunch.getAttendanceDate() != null
                    ? activePunch.getAttendanceDate()
                    : LocalDate.ofInstant(activePunch.getPunchIn(), zone);
            summary = summaryRepo.findForRead(employee.getId(), punchDate).orElse(null);
        }
        PunchInOut punch = summary == null ? null : summary.getPunchRecord();
        boolean weekOff = policy != null && isWeekOff(date, policy);
        ShiftWindow window = shiftWindow(policy, LocalTime.ofInstant(now, zone));

        String state;
        String reasonCode;
        String reason;
        boolean canPunchIn = false;
        boolean canPunchOut = false;

        boolean closed = summary != null && summary.getEffectivePunchOut() != null;
        boolean open = summary != null && summary.getEffectivePunchIn() != null && !closed;

        if (multipleOpenPunches) {
            state = "POLICY_BLOCKED";
            reasonCode = "MULTIPLE_ACTIVE_PUNCHES";
            reason = "Multiple open punch records were found for your account. Contact HR to reconcile your attendance.";
        } else if (open) {
            state = "PUNCHED_IN";
            reasonCode = "PUNCHED_IN";
            reason = "You are currently punched in.";
            canPunchOut = true;
        } else if (closed) {
            state = "PUNCHED_OUT";
            reasonCode = "PUNCHED_OUT";
            reason = "Your workday is complete.";
        } else if (holiday != null || (summary != null && summary.getStatus() == AttendanceSummary.AttendanceStatus.HOLIDAY)) {
            state = "HOLIDAY";
            reasonCode = "HOLIDAY";
            reason = holiday == null ? "Today is a holiday." : "Today is a holiday: " + holiday.getHolidayName() + ".";
            canPunchIn = true;
        } else if (leave != null || (summary != null && summary.getStatus() == AttendanceSummary.AttendanceStatus.ON_LEAVE)) {
            state = "ON_LEAVE";
            reasonCode = "ON_LEAVE";
            reason = "You are on approved leave today.";
        } else if (weekOff || (summary != null && summary.getStatus() == AttendanceSummary.AttendanceStatus.WEEK_OFF)) {
            state = "WEEK_OFF";
            reasonCode = "WEEK_OFF";
            reason = "Today is a week off.";
            canPunchIn = true;
        } else if (policy == null) {
            state = "POLICY_BLOCKED";
            reasonCode = "POLICY_MISSING";
            reason = "Attendance policy is not configured. Contact your administrator.";
        } else if (!window.within()) {
            state = "POLICY_BLOCKED";
            reasonCode = "BEFORE_SHIFT".equals(window.status()) ? "BEFORE_SHIFT" : "AFTER_SHIFT";
            reason = "BEFORE_SHIFT".equals(window.status())
                    ? "Punch-in opens at " + window.punchWindowOpen() + "."
                    : "Punch-in is closed for today.";
        } else {
            state = "NOT_STARTED";
            reasonCode = "OK";
            reason = "Ready to start your workday.";
            canPunchIn = true;
        }

        LocalTime officeStart = policy != null && policy.getOfficeStart() != null
                ? policy.getOfficeStart()
                : DEFAULT_START;
        LocalTime officeClosed = policy != null && policy.getOfficeClosed() != null
                ? policy.getOfficeClosed()
                : DEFAULT_CLOSED;

        return AttendanceTodayResponse.builder()
                .employeeId(employee.getId())
                .employeeName(employee.getFullName())
                .ProfilePicUrl(employee.getPhotoUrl() != null ? employee.getPhotoUrl() : "")
                .attendanceDate(date)
                .timeZone(zone.getId())
                .serverTime(OffsetDateTime.ofInstant(now, zone))
                .state(state)
                .reasonCode(reasonCode)
                .reason(reason)
                .canPunchIn(canPunchIn)
                .canPunchOut(canPunchOut)
                .summaryId(summary == null ? null : summary.getId())
                .punchId(punch == null ? null : punch.getId())
                .punchIn(toOffset(summary == null ? null : summary.getEffectivePunchIn(), zone))
                .punchOut(toOffset(summary == null ? null : summary.getEffectivePunchOut(), zone))
                .workHours(summary == null || summary.getWorkHours() == null ? 0.0 : summary.getWorkHours())
                .late(summary != null && Boolean.TRUE.equals(summary.getIsLate()))
                .earlyOut(summary != null && Boolean.TRUE.equals(summary.getIsEarlyOut()))
                .remarks(summary == null ? null : summary.getRemarks())
                .holiday(holiday != null)
                .holidayName(holiday == null ? null : holiday.getHolidayName())
                .holidayType(holiday == null || holiday.getHolidayType() == null
                        ? null
                        : holiday.getHolidayType().name())
                .onLeave(leave != null)
                .weekOff(weekOff)
                .weekOffDay(weekOff ? date.getDayOfWeek().name() : null)
                .officeStart(officeStart.toString())
                .officeClosed(officeClosed.toString())
                .lateGraceMinutes(value(policy == null ? null : policy.getLateGraceMinutes(), DEFAULT_LATE_GRACE))
                .earlyOutGraceMinutes(value(policy == null ? null : policy.getEarlyOutGraceMinutes(),
                        DEFAULT_EARLY_GRACE))
                .withinShiftWindow(window.within())
                .shiftStatus(window.status())
                .policyMissing(policy == null)
                .month(monthSummary(employee, date))
                .build();
    }

    private Optional<OrganisationPolicy> policyFor(Employee employee) {
        if (employee.getOrganisation() == null) {
            return Optional.empty();
        }
        return policyRepo.findByOrganisation(employee.getOrganisation());
    }

    public Optional<Holiday> holiday(Employee employee, LocalDate date) {
        if (employee.getOrganisation() == null) {
            return Optional.empty();
        }
        return holidayRepo.findByOrganisationIdAndHolidayDate(employee.getOrganisation().getId(), date);
    }

    private Optional<Leave> approvedLeave(Employee employee, LocalDate date) {
        return leaveRepo.findApprovedLeaveByEmployeeAndDate(employee.getId(), date);
    }

    public boolean isWeekOff(LocalDate date, OrganisationPolicy policy) {
        List<DayOfWeek> days = policy.getWeekOffDays();
        return days != null && days.contains(date.getDayOfWeek());
    }

    private ShiftWindow shiftWindow(OrganisationPolicy policy, LocalTime now) {
        LocalTime start = policy != null && policy.getOfficeStart() != null
                ? policy.getOfficeStart()
                : DEFAULT_START;
        LocalTime closed = policy != null && policy.getOfficeClosed() != null
                ? policy.getOfficeClosed()
                : DEFAULT_CLOSED;
        LocalTime open = start.minusMinutes(30);

        if (!closed.isAfter(start)) {
            boolean within = !now.isBefore(open) || !now.isAfter(closed);
            String status = within ? "WITHIN_SHIFT"
                    : (!now.isAfter(closed) ? "BEFORE_SHIFT" : "AFTER_SHIFT");
            return new ShiftWindow(status, within, open);
        }

        if (now.isBefore(open)) {
            return new ShiftWindow("BEFORE_SHIFT", false, open);
        }
        if (now.isAfter(closed)) {
            return new ShiftWindow("AFTER_SHIFT", false, open);
        }
        return new ShiftWindow("WITHIN_SHIFT", true, open);
    }

    private OffsetDateTime toOffset(Instant instant, ZoneId zone) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, zone);
    }

    private int value(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private record ShiftWindow(String status, boolean within, LocalTime punchWindowOpen) {
    }
}
