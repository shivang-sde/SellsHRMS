package com.sellspark.SellsHRMS.service.attendance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.attendance.AttendanceTodayResponse;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Holiday;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.PunchInOut;
import com.sellspark.SellsHRMS.exception.AttendancePolicyException;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.HolidayRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.PunchInOutRepository;

@ExtendWith(MockitoExtension.class)
class AttendancePolicyServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Instant AT = Instant.parse("2026-11-17T04:35:00Z"); // 10:05 IST

    @Mock
    private EmployeeRepository employeeRepo;
    @Mock
    private AttendanceSummaryRepository summaryRepo;
    @Mock
    private HolidayRepository holidayRepo;
    @Mock
    private LeaveRepository leaveRepo;
    @Mock
    private OrganisationPolicyRepository policyRepo;
    @Mock
    private PunchInOutRepository punchRepo;

    private AttendancePolicyService service;
    private Employee employee;
    private OrganisationPolicy policy;

    @BeforeEach
    void setUp() {
        service = new AttendancePolicyService(employeeRepo, summaryRepo, holidayRepo, leaveRepo, policyRepo,
                punchRepo, Clock.fixed(AT, ZoneOffset.UTC));

        Organisation organisation = Organisation.builder()
                .id(1L)
                .name("Acme")
                .timeZone("Asia/Kolkata")
                .build();
        employee = Employee.builder()
                .id(10L)
                .firstName("Asha")
                .lastName("Rao")
                .employeeCode("EMP-10")
                .status(Employee.EmployeeStatus.ACTIVE)
                .organisation(organisation)
                .build();
        policy = OrganisationPolicy.builder()
                .officeStart(LocalTime.of(10, 0))
                .officeClosed(LocalTime.of(19, 0))
                .lateGraceMinutes(10)
                .earlyOutGraceMinutes(10)
                .build();
    }

    @Test
    void returnsNotStartedWhenNoSummaryExistsButPolicyAllowsPunch() {
        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("NOT_STARTED", state.getState());
        assertEquals("OK", state.getReasonCode());
        assertTrue(state.isCanPunchIn());
        assertFalse(state.isCanPunchOut());
        assertEquals(LocalDate.of(2026, 11, 17), state.getAttendanceDate());
    }

    @Test
    void approvedLeaveBlocksPunchIn() {
        Leave leave = Leave.builder().build();
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.of(leave));

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.validatePunchIn(employee, AT));

        assertEquals("ATTENDANCE_ON_LEAVE", error.getErrorCode());
    }

    @Test
    void weekOffBlocksPunchIn() {
        service = new AttendancePolicyService(employeeRepo, summaryRepo, holidayRepo, leaveRepo, policyRepo,
                punchRepo, Clock.fixed(Instant.parse("2026-11-21T04:35:00Z"), ZoneOffset.UTC)); // Saturday 10:05 IST
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.validatePunchIn(employee, Instant.parse("2026-11-21T04:35:00Z")));

        assertEquals("ATTENDANCE_WEEK_OFF", error.getErrorCode());
    }

    @Test
    void holidayBlocksPunchIn() {
        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.of(Holiday.builder().holidayName("Founders Day").build()));
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("HOLIDAY", state.getState());
        assertEquals("HOLIDAY", state.getReasonCode());
        assertFalse(state.isCanPunchIn());
        assertTrue(state.isHoliday());
    }

    @Test
    void beforeShiftBlocksPunchIn() {
        service = new AttendancePolicyService(employeeRepo, summaryRepo, holidayRepo, leaveRepo, policyRepo,
                punchRepo, Clock.fixed(Instant.parse("2026-11-17T00:30:00Z"), ZoneOffset.UTC)); // 06:00 IST
        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("POLICY_BLOCKED", state.getState());
        assertEquals("BEFORE_SHIFT", state.getReasonCode());
        assertFalse(state.isCanPunchIn());
    }

    @Test
    void openPunchReturnsPunchedInAndAllowsPunchOut() {
        AttendanceSummary summary = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(Instant.parse("2026-11-17T04:40:00Z"))
                .build();

        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.of(summary));

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("PUNCHED_IN", state.getState());
        assertTrue(state.isCanPunchOut());
        assertFalse(state.isCanPunchIn());
    }

    @Test
    void activePunchFromPreviousDateKeepsHeroPunchedInAfterMidnight() {
        PunchInOut activePunch = PunchInOut.builder()
                .id(55L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 16))
                .punchIn(Instant.parse("2026-11-16T18:00:00Z"))
                .build();
        AttendanceSummary previousSummary = AttendanceSummary.builder()
                .id(6L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 16))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(activePunch.getPunchIn())
                .punchRecord(activePunch)
                .build();
        AttendanceSummary todaySummary = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build();

        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(10L, LocalDate.of(2026, 11, 17))).thenReturn(Optional.of(todaySummary));
        when(summaryRepo.findForRead(10L, LocalDate.of(2026, 11, 16))).thenReturn(Optional.of(previousSummary));
        when(punchRepo.findOpenPunchesByEmployee(10L)).thenReturn(List.of(activePunch));

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("PUNCHED_IN", state.getState());
        assertTrue(state.isCanPunchOut());
        assertEquals(55L, state.getPunchId());
    }

    @Test
    void multipleOpenPunchesFailClosedInsteadOfThrowing() {
        PunchInOut first = PunchInOut.builder()
                .id(55L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 16))
                .punchIn(Instant.parse("2026-11-16T18:00:00Z"))
                .build();
        PunchInOut second = PunchInOut.builder()
                .id(56L)
                .employee(employee)
                .organisation(employee.getOrganisation())
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .punchIn(Instant.parse("2026-11-17T04:00:00Z"))
                .build();

        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());
        when(punchRepo.findOpenPunchesByEmployee(10L)).thenReturn(List.of(second, first));

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("POLICY_BLOCKED", state.getState());
        assertEquals("MULTIPLE_ACTIVE_PUNCHES", state.getReasonCode());
        assertFalse(state.isCanPunchIn());
        assertFalse(state.isCanPunchOut());
    }

    @Test
    void monthlySummaryCountsCanonicalStatuses() {
        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(leaveRepo.findApprovedLeaveByEmployeeAndDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());
        when(summaryRepo.findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                eq(10L), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(
                        row(AttendanceSummary.AttendanceStatus.PRESENT, 8.0, true),
                        row(AttendanceSummary.AttendanceStatus.HALF_DAY, 4.0, false),
                        row(AttendanceSummary.AttendanceStatus.ON_LEAVE, null, false),
                        row(AttendanceSummary.AttendanceStatus.ABSENT, null, false)));

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals(1, state.getMonth().getPresent());
        assertEquals(1, state.getMonth().getHalfDay());
        assertEquals(1, state.getMonth().getLeave());
        assertEquals(1, state.getMonth().getAbsent());
        assertEquals(1, state.getMonth().getLateCount());
        assertEquals(12.0, state.getMonth().getTotalHours());
    }

    @Test
    void validatePunchInRejectsHolidayWithTypedReason() {
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.of(policy));
        when(holidayRepo.findByOrganisationIdAndHolidayDate(eq(1L), any(LocalDate.class)))
                .thenReturn(Optional.of(Holiday.builder().holidayName("Founders Day").build()));

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.validatePunchIn(employee, AT));

        assertEquals("ATTENDANCE_HOLIDAY", error.getErrorCode());
    }

    @Test
    void missingPolicyIsTypedAndFailsClosed() {
        when(employeeRepo.findById(10L)).thenReturn(Optional.of(employee));
        when(policyRepo.findByOrganisation(employee.getOrganisation())).thenReturn(Optional.empty());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());

        AttendanceTodayResponse state = service.getToday(10L);

        assertEquals("POLICY_BLOCKED", state.getState());
        assertEquals("POLICY_MISSING", state.getReasonCode());
        assertTrue(state.isPolicyMissing());
        assertFalse(state.isCanPunchIn());
    }

    private AttendanceSummary row(AttendanceSummary.AttendanceStatus status, Double hours, boolean late) {
        return AttendanceSummary.builder()
                .status(status)
                .workHours(hours)
                .isLate(late)
                .build();
    }
}
