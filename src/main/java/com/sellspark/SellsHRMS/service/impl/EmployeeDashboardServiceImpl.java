package com.sellspark.SellsHRMS.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse.MonthSummary;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Announcement;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.AttendanceMonth;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Event;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Holiday;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.LeaveApplication;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.LeaveBalance;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Payslip;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Person;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Reminder;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.Section;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse.TaskItem;
import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;
import com.sellspark.SellsHRMS.dto.leave.LeaveResponseDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Task;
import com.sellspark.SellsHRMS.entity.payroll.SalarySlip;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.TaskRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalarySlipRepository;
import com.sellspark.SellsHRMS.service.AnnouncementService;
import com.sellspark.SellsHRMS.service.EmployeeDashboardService;
import com.sellspark.SellsHRMS.service.EventService;
import com.sellspark.SellsHRMS.service.HolidayService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.attendance.AttendancePolicyService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeDashboardServiceImpl implements EmployeeDashboardService {

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final int REMINDER_DAYS_AHEAD = 3;
    private static final int HOLIDAY_DAYS_AHEAD = 60;
    private static final String DEFAULT_ZONE = "Asia/Kolkata";

    private final EmployeeRepository employeeRepository;
    private final HolidayService holidayService;
    private final EventService eventService;
    private final AnnouncementService announcementService;
    private final TaskRepository taskRepository;
    private final LeaveService leaveService;
    private final SalarySlipRepository salarySlipRepository;
    private final AttendancePolicyService attendancePolicyService;

    @Override
    public EmployeeDashboardResponse getDashboard(Long organisationId, Long employeeId) {
        Employee employee = loadEmployee(organisationId, employeeId);
        ZoneId zone = employee == null
                ? ZoneId.of(DEFAULT_ZONE)
                : attendancePolicyService.zoneId(employee);
        LocalDate today = LocalDate.now(zone);
        LocalDate weekEnd = today.plusDays(7);
        LocalDate holidayEnd = today.plusDays(HOLIDAY_DAYS_AHEAD);

        return new EmployeeDashboardResponse(
                load("birthdays", "No upcoming birthdays.",
                        () -> employeeRepository.findUpcomingBirthdays(organisationId, today, weekEnd).stream()
                                .map(e -> new Person(displayName(e), format(e.getDob(), DAY_MONTH)))
                                .toList()),
                load("anniversaries", "No upcoming work anniversaries.",
                        () -> employeeRepository.findUpcomingWorkAnniversaries(organisationId, today, weekEnd)
                                .stream()
                                .map(e -> new Person(displayName(e), format(e.getDateOfJoining(), DAY_MONTH)))
                                .toList()),
                load("holidays", "No upcoming holidays.",
                        () -> holidayService.getUpcomingHolidays(organisationId, today, holidayEnd).stream()
                                .map(h -> new Holiday(h.getHolidayName(), format(h.getHolidayDate(), FULL_DATE)))
                                .toList()),
                load("events", "No upcoming events.",
                        () -> eventService.getUpcomingEvents(organisationId).stream()
                                .map(e -> new Event(e.getTitle(), format(e.getStartDate(), FULL_DATE)))
                                .toList()),
                load("announcements", "No active announcements.",
                        () -> announcementService.getActiveAnnouncements(organisationId).stream()
                                .map(a -> new Announcement(a.getTitle(), a.getMessage()))
                                .toList()),
                loadReminders(organisationId, employeeId),
                loadAttendanceMonth(employee, today),
                loadLeaveBalances(organisationId, employee),
                loadPendingLeaves(organisationId, employee),
                loadLatestPayslip(employee),
                loadTasks(organisationId, employee));
    }

    private Employee loadEmployee(Long organisationId, Long employeeId) {
        if (employeeId == null) {
            return null;
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        if (employee.getOrganisation() == null
                || !Objects.equals(employee.getOrganisation().getId(), organisationId)) {
            throw new AccessDeniedException("Employee does not belong to this organisation");
        }
        return employee;
    }

    private Section<AttendanceMonth> loadAttendanceMonth(Employee employee, LocalDate today) {
        if (employee == null) {
            return Section.empty("No attendance data.");
        }
        return load("attendance", "No attendance data.", () -> {
            MonthSummary summary = attendancePolicyService.monthSummary(employee, today);
            return List.of(new AttendanceMonth(
                    today.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + today.getYear(),
                    summary.getPresent(),
                    summary.getHalfDay(),
                    summary.getShortDay(),
                    summary.getAbsent(),
                    summary.getLeave(),
                    summary.getHoliday(),
                    summary.getWeekOff(),
                    summary.getLateCount(),
                    summary.getEarlyOutCount(),
                    summary.getTotalHours()));
        });
    }

    private Section<LeaveBalance> loadLeaveBalances(Long organisationId, Employee employee) {
        if (employee == null) {
            return Section.empty("No leave balances available.");
        }
        return load("leave balances", "No leave balances available.", () -> {
            String leaveYear = leaveService.getCurrentLeaveYear(organisationId);
            return leaveService.getEmployeeAllBalances(employee.getId(), leaveYear).stream()
                    .map(this::toLeaveBalance)
                    .toList();
        });
    }

    private Section<LeaveApplication> loadPendingLeaves(Long organisationId, Employee employee) {
        if (employee == null) {
            return Section.empty("No pending leave requests.");
        }
        return load("pending leaves", "No pending leave requests.", () -> {
            String leaveYear = leaveService.getCurrentLeaveYear(organisationId);
            return leaveService.getEmployeeLeaves(employee.getId(), leaveYear).stream()
                    .filter(leave -> "PENDING".equalsIgnoreCase(leave.getStatus()))
                    .map(this::toLeaveApplication)
                    .toList();
        });
    }

    private Section<Payslip> loadLatestPayslip(Employee employee) {
        if (employee == null) {
            return Section.empty("No payslip available yet.");
        }
        return load("payslip", "No payslip available yet.",
                () -> salarySlipRepository
                        .findTopByEmployee_IdAndStatusNotOrderByPayRun_YearDescPayRun_MonthDesc(
                                employee.getId(), SalarySlip.SlipStatus.CANCELLED)
                        .map(slip -> List.of(toPayslip(slip)))
                        .orElseGet(List::of));
    }

    private Section<TaskItem> loadTasks(Long organisationId, Employee employee) {
        if (employee == null) {
            return Section.empty("No pending tasks.");
        }
        return load("tasks", "No pending tasks.",
                () -> taskRepository
                        .findTop5ByOrganisation_IdAndAssignee_IdAndIsActiveTrueAndStatusNotOrderByReminderAtAsc(
                                organisationId, employee.getId(), Task.TaskStatus.DONE)
                        .stream()
                        .map(task -> new TaskItem(task.getTitle(), task.getStatus().name(), task.getReminderAt()))
                        .toList());
    }

    private Section<Reminder> loadReminders(Long organisationId, Long employeeId) {
        if (employeeId == null) {
            return Section.empty("No reminders scheduled.");
        }

        return load("reminders", "No reminders in the next 3 days.", () -> {
            LocalDateTime now = LocalDateTime.now();
            List<Task> reminders = taskRepository.findUpcomingRemindersForEmployee(
                    organisationId, employeeId, now, now.plusDays(REMINDER_DAYS_AHEAD));
            return reminders.stream()
                    .map(t -> new Reminder(t.getTitle(), t.getDescription(), t.getReminderAt()))
                    .toList();
        });
    }

    private LeaveBalance toLeaveBalance(EmployeeLeaveBalanceDTO balance) {
        return new LeaveBalance(balance.getLeaveTypeName(), balance.getClosingBalance());
    }

    private LeaveApplication toLeaveApplication(LeaveResponseDTO leave) {
        return new LeaveApplication(
                leave.getLeaveTypeName(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getLeaveDays(),
                leave.getStatus());
    }

    private Payslip toPayslip(SalarySlip slip) {
        String period = null;
        if (slip.getPayRun() != null && slip.getPayRun().getMonth() != null && slip.getPayRun().getYear() != null) {
            period = Month.of(slip.getPayRun().getMonth())
                    .getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    + " " + slip.getPayRun().getYear();
        }
        return new Payslip(
                slip.getId(),
                period,
                slip.getNetPay(),
                slip.getStatus() == null ? null : slip.getStatus().name(),
                slip.getIsCredited());
    }

    private <T> Section<T> load(String name, String emptyMessage, Supplier<List<T>> supplier) {
        try {
            return Section.of(supplier.get(), emptyMessage);
        } catch (RuntimeException ex) {
            log.warn("Dashboard section '{}' failed", name, ex);
            return Section.error("Unable to load " + name + ".");
        }
    }

    private String displayName(Employee employee) {
        String first = employee.getFirstName() == null ? "" : employee.getFirstName().trim();
        String last = employee.getLastName() == null ? "" : employee.getLastName().trim();
        String name = (first + " " + last).trim();
        return name.isEmpty() ? "Employee" : name;
    }

    private String format(LocalDate date, DateTimeFormatter formatter) {
        return date == null ? null : date.format(formatter);
    }
}
