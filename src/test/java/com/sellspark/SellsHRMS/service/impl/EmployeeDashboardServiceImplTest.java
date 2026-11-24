package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.dto.announcement.AnnouncementResponseDTO;
import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse.MonthSummary;
import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse;
import com.sellspark.SellsHRMS.dto.event.EventResponseDTO;
import com.sellspark.SellsHRMS.dto.holiday.HolidayResponse;
import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;
import com.sellspark.SellsHRMS.dto.leave.LeaveResponseDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.Task;
import com.sellspark.SellsHRMS.entity.payroll.PayRun;
import com.sellspark.SellsHRMS.entity.payroll.SalarySlip;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.TaskRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalarySlipRepository;
import com.sellspark.SellsHRMS.service.AnnouncementService;
import com.sellspark.SellsHRMS.service.EventService;
import com.sellspark.SellsHRMS.service.HolidayService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.attendance.AttendancePolicyService;

@ExtendWith(MockitoExtension.class)
class EmployeeDashboardServiceImplTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private HolidayService holidayService;

    @Mock
    private EventService eventService;

    @Mock
    private AnnouncementService announcementService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private LeaveService leaveService;

    @Mock
    private SalarySlipRepository salarySlipRepository;

    @Mock
    private AttendancePolicyService attendancePolicyService;

    @InjectMocks
    private EmployeeDashboardServiceImpl service;

    @Test
    void buildsSafeSectionsFromSessionScope() throws Exception {
        Employee employee = employee();
        Employee birthday = Employee.builder()
                .firstName("Asha")
                .lastName("Rao")
                .dob(LocalDate.of(1990, 5, 12))
                .build();
        Employee anniversary = Employee.builder()
                .firstName("Vik")
                .lastName("Shah")
                .dateOfJoining(LocalDate.of(2020, 6, 1))
                .build();

        HolidayResponse holiday = new HolidayResponse();
        holiday.setHolidayName("Founders Day");
        holiday.setHolidayDate(LocalDate.of(2026, 12, 25));

        EventResponseDTO event = EventResponseDTO.builder()
                .title("Annual Meet")
                .startDate(LocalDate.of(2026, 11, 20))
                .build();

        AnnouncementResponseDTO announcement = AnnouncementResponseDTO.builder()
                .title("Office Notice")
                .message("Please update your profile.")
                .build();

        Task reminder = Task.builder()
                .title("Submit report")
                .description("Quarterly report")
                .reminderAt(LocalDateTime.of(2026, 11, 18, 9, 30))
                .build();

        MonthSummary month = MonthSummary.builder()
                .present(18)
                .halfDay(1)
                .shortDay(2)
                .absent(1)
                .leave(2)
                .holiday(1)
                .weekOff(4)
                .lateCount(3)
                .earlyOutCount(1)
                .totalHours(142.5)
                .build();

        EmployeeLeaveBalanceDTO balance = EmployeeLeaveBalanceDTO.builder()
                .leaveTypeName("Casual Leave")
                .closingBalance(7.5)
                .build();

        LeaveResponseDTO pending = LeaveResponseDTO.builder()
                .leaveTypeName("Sick Leave")
                .startDate(LocalDate.of(2026, 11, 20))
                .endDate(LocalDate.of(2026, 11, 21))
                .leaveDays(2.0)
                .status("PENDING")
                .build();
        LeaveResponseDTO approved = LeaveResponseDTO.builder()
                .leaveTypeName("Casual Leave")
                .status("APPROVED")
                .build();

        SalarySlip slip = SalarySlip.builder()
                .id(77L)
                .payRun(PayRun.builder().month(10).year(2026).build())
                .netPay(62000.0)
                .status(SalarySlip.SlipStatus.FINALIZED)
                .isCredited(true)
                .build();

        Task assigned = Task.builder()
                .title("Close onboarding")
                .status(Task.TaskStatus.IN_PROGRESS)
                .reminderAt(LocalDateTime.of(2026, 11, 19, 15, 0))
                .build();

        when(employeeRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(attendancePolicyService.zoneId(employee)).thenReturn(ZoneId.of("Asia/Kolkata"));
        when(attendancePolicyService.monthSummary(eq(employee), any(LocalDate.class))).thenReturn(month);
        when(employeeRepository.findUpcomingBirthdays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(birthday));
        when(employeeRepository.findUpcomingWorkAnniversaries(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(anniversary));
        when(holidayService.getUpcomingHolidays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(holiday));
        when(eventService.getUpcomingEvents(1L)).thenReturn(List.of(event));
        when(announcementService.getActiveAnnouncements(1L)).thenReturn(List.of(announcement));
        when(taskRepository.findUpcomingRemindersForEmployee(eq(1L), eq(10L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of(reminder));
        when(leaveService.getCurrentLeaveYear(1L)).thenReturn("LY2026-27");
        when(leaveService.getEmployeeAllBalances(10L, "LY2026-27")).thenReturn(List.of(balance));
        when(leaveService.getEmployeeLeaves(10L, "LY2026-27")).thenReturn(List.of(pending, approved));
        when(salarySlipRepository.findTopByEmployee_IdAndStatusNotOrderByPayRun_YearDescPayRun_MonthDesc(
                10L, SalarySlip.SlipStatus.CANCELLED)).thenReturn(Optional.of(slip));
        when(taskRepository.findTop5ByOrganisation_IdAndAssignee_IdAndIsActiveTrueAndStatusNotOrderByReminderAtAsc(
                1L, 10L, Task.TaskStatus.DONE)).thenReturn(List.of(assigned));

        EmployeeDashboardResponse response = service.getDashboard(1L, 10L);

        assertEquals("ok", response.birthdays().status());
        assertEquals("Asha Rao", response.birthdays().items().get(0).name());
        assertEquals("12 May", response.birthdays().items().get(0).dateLabel());
        assertEquals("Vik Shah", response.anniversaries().items().get(0).name());
        assertEquals("Founders Day", response.holidays().items().get(0).name());
        assertEquals("25 Dec 2026", response.holidays().items().get(0).dateLabel());
        assertEquals("Annual Meet", response.events().items().get(0).title());
        assertEquals("Office Notice", response.announcements().items().get(0).title());
        assertEquals("Submit report", response.reminders().items().get(0).title());
        assertEquals("ok", response.attendanceMonth().status());
        assertEquals(18, response.attendanceMonth().items().get(0).present());
        assertEquals(142.5, response.attendanceMonth().items().get(0).totalHours());
        assertEquals("Casual Leave", response.leaveBalances().items().get(0).leaveType());
        assertEquals(7.5, response.leaveBalances().items().get(0).available());
        assertEquals(1, response.pendingLeaves().items().size());
        assertEquals("Sick Leave", response.pendingLeaves().items().get(0).leaveType());
        assertEquals("ok", response.latestPayslip().status());
        assertEquals("Oct 2026", response.latestPayslip().items().get(0).period());
        assertEquals(62000.0, response.latestPayslip().items().get(0).netPay());
        assertEquals("ok", response.tasks().status());
        assertEquals("Close onboarding", response.tasks().items().get(0).title());

        verify(taskRepository).findUpcomingRemindersForEmployee(eq(1L), eq(10L),
                any(LocalDateTime.class), any(LocalDateTime.class));

        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(response);
        assertFalse(json.contains("\"email\""));
        assertFalse(json.contains("\"phone\""));
        assertFalse(json.contains("\"dob\""));
        assertFalse(json.contains("\"organisationId\""));
        assertFalse(json.contains("\"bankAccountNumber\""));
        assertFalse(json.contains("\"panNumber\""));
    }

    @Test
    void returnsEmptySectionsWithoutFailing() {
        Employee employee = employee();
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(attendancePolicyService.zoneId(employee)).thenReturn(ZoneId.of("Asia/Kolkata"));
        when(attendancePolicyService.monthSummary(eq(employee), any(LocalDate.class)))
                .thenReturn(MonthSummary.builder().build());
        when(employeeRepository.findUpcomingBirthdays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(employeeRepository.findUpcomingWorkAnniversaries(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(holidayService.getUpcomingHolidays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(eventService.getUpcomingEvents(1L)).thenReturn(List.of());
        when(announcementService.getActiveAnnouncements(1L)).thenReturn(List.of());
        when(taskRepository.findUpcomingRemindersForEmployee(eq(1L), eq(10L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());
        when(leaveService.getCurrentLeaveYear(1L)).thenReturn("LY2026-27");
        when(leaveService.getEmployeeAllBalances(10L, "LY2026-27")).thenReturn(List.of());
        when(leaveService.getEmployeeLeaves(10L, "LY2026-27")).thenReturn(List.of());
        when(salarySlipRepository.findTopByEmployee_IdAndStatusNotOrderByPayRun_YearDescPayRun_MonthDesc(
                10L, SalarySlip.SlipStatus.CANCELLED)).thenReturn(Optional.empty());
        when(taskRepository.findTop5ByOrganisation_IdAndAssignee_IdAndIsActiveTrueAndStatusNotOrderByReminderAtAsc(
                1L, 10L, Task.TaskStatus.DONE)).thenReturn(List.of());

        EmployeeDashboardResponse response = service.getDashboard(1L, 10L);

        assertEquals("empty", response.birthdays().status());
        assertEquals("empty", response.anniversaries().status());
        assertEquals("empty", response.holidays().status());
        assertEquals("empty", response.events().status());
        assertEquals("empty", response.announcements().status());
        assertEquals("empty", response.reminders().status());
        assertEquals("empty", response.leaveBalances().status());
        assertEquals("empty", response.pendingLeaves().status());
        assertEquals("empty", response.latestPayslip().status());
        assertEquals("empty", response.tasks().status());
        assertEquals("ok", response.attendanceMonth().status());
        assertNotNull(response.birthdays().message());
        assertTrue(response.birthdays().items().isEmpty());
    }

    @Test
    void oneFailingSectionDoesNotBreakOtherSections() {
        Employee employee = employee();
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(attendancePolicyService.zoneId(employee)).thenReturn(ZoneId.of("Asia/Kolkata"));
        when(attendancePolicyService.monthSummary(eq(employee), any(LocalDate.class)))
                .thenReturn(MonthSummary.builder().present(2).build());
        when(employeeRepository.findUpcomingBirthdays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenThrow(new RuntimeException("database unavailable"));
        when(employeeRepository.findUpcomingWorkAnniversaries(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        HolidayResponse holiday = new HolidayResponse();
        holiday.setHolidayName("Founders Day");
        holiday.setHolidayDate(LocalDate.of(2026, 12, 25));
        when(holidayService.getUpcomingHolidays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(holiday));
        when(eventService.getUpcomingEvents(1L)).thenReturn(List.of());
        when(announcementService.getActiveAnnouncements(1L)).thenReturn(List.of());
        when(taskRepository.findUpcomingRemindersForEmployee(eq(1L), eq(10L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());
        when(leaveService.getCurrentLeaveYear(1L)).thenReturn("LY2026-27");
        when(leaveService.getEmployeeAllBalances(10L, "LY2026-27"))
                .thenThrow(new RuntimeException("leave unavailable"));
        when(leaveService.getEmployeeLeaves(10L, "LY2026-27")).thenReturn(List.of());
        when(salarySlipRepository.findTopByEmployee_IdAndStatusNotOrderByPayRun_YearDescPayRun_MonthDesc(
                10L, SalarySlip.SlipStatus.CANCELLED)).thenReturn(Optional.empty());
        when(taskRepository.findTop5ByOrganisation_IdAndAssignee_IdAndIsActiveTrueAndStatusNotOrderByReminderAtAsc(
                1L, 10L, Task.TaskStatus.DONE)).thenReturn(List.of());

        EmployeeDashboardResponse response = service.getDashboard(1L, 10L);

        assertEquals("error", response.birthdays().status());
        assertEquals("error", response.leaveBalances().status());
        assertEquals("ok", response.holidays().status());
        assertEquals("ok", response.attendanceMonth().status());
        assertEquals("empty", response.latestPayslip().status());
        assertFalse(response.birthdays().message().isBlank());
    }

    @Test
    void adminWithoutEmployeeProfileGetsNoReminderQuery() {
        when(employeeRepository.findUpcomingBirthdays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(employeeRepository.findUpcomingWorkAnniversaries(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(holidayService.getUpcomingHolidays(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(eventService.getUpcomingEvents(1L)).thenReturn(List.of());
        when(announcementService.getActiveAnnouncements(1L)).thenReturn(List.of());

        EmployeeDashboardResponse response = service.getDashboard(1L, null);

        assertEquals("empty", response.reminders().status());
        assertEquals("empty", response.attendanceMonth().status());
        assertEquals("empty", response.leaveBalances().status());
        assertEquals("empty", response.pendingLeaves().status());
        assertEquals("empty", response.latestPayslip().status());
        assertEquals("empty", response.tasks().status());
        verifyNoInteractions(taskRepository, leaveService, salarySlipRepository, attendancePolicyService);
    }

    @Test
    void rejectsEmployeeFromAnotherOrganisation() {
        Employee employee = employee();
        employee.setOrganisation(Organisation.builder().id(2L).build());
        when(employeeRepository.findById(10L)).thenReturn(Optional.of(employee));

        assertThrows(AccessDeniedException.class, () -> service.getDashboard(1L, 10L));
        verifyNoInteractions(holidayService, eventService, announcementService, leaveService,
                salarySlipRepository, taskRepository, attendancePolicyService);
    }

    private Employee employee() {
        return Employee.builder()
                .id(10L)
                .organisation(Organisation.builder().id(1L).timeZone("Asia/Kolkata").build())
                .firstName("Asha")
                .lastName("Rao")
                .build();
    }
}
