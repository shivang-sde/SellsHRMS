package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.attendance.PunchInRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchOutRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Device;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.PunchInOut;
import com.sellspark.SellsHRMS.exception.AttendancePolicyException;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.repository.AttendanceAuditRepository;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.DeviceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.HolidayRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.PunchInOutRepository;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSettlementService;
import com.sellspark.SellsHRMS.service.attendance.AttendancePolicyService;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceImplPunchTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Instant NOW = Instant.parse("2026-11-17T04:35:00Z"); // 10:05 IST

    @Mock
    private PunchInOutRepository punchRepo;
    @Mock
    private AttendanceSummaryRepository summaryRepo;
    @Mock
    private EmployeeRepository employeeRepo;
    @Mock
    private EmployeeHierarchyUtil employeeHierarchyUtil;
    @Mock
    private LeaveRepository leaveRepo;
    @Mock
    private HolidayRepository holidayRepo;
    @Mock
    private OrganisationPolicyRepository policyRepo;
    @Mock
    private DeviceRepository deviceRepo;
    @Mock
    private AttendanceLeaveSettlementService settlementService;
    @Mock
    private AttendancePolicyService attendancePolicyService;
    @Mock
    private NotificationEventPublisher notificationEventPublisher;
    @Mock
    private AttendanceAuditRepository auditRepo;
    @Mock
    private Clock clock;

    private AttendanceServiceImpl service;
    private Employee employee;
    private Organisation organisation;
    private OrganisationPolicy policy;

    @BeforeEach
    void setUp() {
        service = new AttendanceServiceImpl(punchRepo, summaryRepo, auditRepo, employeeRepo, employeeHierarchyUtil, leaveRepo,
                holidayRepo, policyRepo, deviceRepo, settlementService, attendancePolicyService, clock,
                notificationEventPublisher);

        organisation = Organisation.builder()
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
        policy = OrganisationPolicy.builder().standardDailyHours(8.0).build();

        when(clock.instant()).thenReturn(NOW);
        when(attendancePolicyService.zoneId(employee)).thenReturn(ZONE);
    }

    @Test
    void punchInUsesServerTimeAndCreatesMissingSummary() {
        PunchInRequest request = new PunchInRequest();
        request.setClientTimestamp(Instant.parse("2020-01-01T00:00:00Z"));
        request.setPunchedFrom("WFO");
        request.setSource("WEB");

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(attendancePolicyService.newSummary(eq(employee), any(LocalDate.class)))
                .thenAnswer(invocation -> AttendanceSummary.builder()
                        .id(7L)
                        .employee(employee)
                        .organisation(organisation)
                        .attendanceDate(invocation.getArgument(1))
                        .status(AttendanceSummary.AttendanceStatus.PENDING)
                        .build());
        when(attendancePolicyService.isLate(employee, NOW)).thenReturn(true);
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> {
            PunchInOut punch = invocation.getArgument(0);
            punch.setId(55L);
            return punch;
        });
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchIn(10L, request);

        assertEquals(55L, response.getPunchId());
        assertEquals(NOW.atZone(ZONE).toLocalDateTime(), response.getPunchIn());
        assertTrue(response.getIsLate());
        verify(attendancePolicyService).validatePunchIn(employee, NOW);
        verify(summaryRepo).save(any(AttendanceSummary.class));
    }

    @Test
    void repeatedPunchInIsIdempotentAndDoesNotCreateASecondPunch() {
        AttendanceSummary existing = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(NOW)
                .punchRecord(PunchInOut.builder().id(55L).employee(employee).build())
                .build();

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.of(existing));

        PunchRecordResponse response = service.punchIn(10L, new PunchInRequest());

        assertEquals(55L, response.getPunchId());
        verify(attendancePolicyService, never()).validatePunchIn(any(), any());
        verify(punchRepo, never()).save(any());
    }

    @Test
    void punchInReturnsOpenOvernightPunchInsteadOfStartingASecondOne() {
        PunchInOut openPunch = PunchInOut.builder()
                .id(55L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 16))
                .punchIn(Instant.parse("2026-11-16T18:00:00Z"))
                .build();
        AttendanceSummary previousSummary = AttendanceSummary.builder()
                .id(6L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 16))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(openPunch.getPunchIn())
                .punchRecord(openPunch)
                .build();

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of(openPunch));
        when(summaryRepo.findForRead(10L, LocalDate.of(2026, 11, 16)))
                .thenReturn(Optional.of(previousSummary));

        PunchRecordResponse response = service.punchIn(10L, new PunchInRequest());

        assertEquals(55L, response.getPunchId());
        assertEquals("PRESENT", response.getStatus());
        verify(punchRepo, never()).save(any());
        verify(attendancePolicyService, never()).validatePunchIn(any(), any());
    }

    @Test
    void punchOutUsesPunchAttendanceDateAcrossMidnight() {
        Instant punchIn = Instant.parse("2026-11-17T18:00:00Z"); // 23:30 IST
        Instant punchOut = Instant.parse("2026-11-18T01:00:00Z"); // 06:30 IST next day
        PunchInOut punch = PunchInOut.builder()
                .id(55L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .punchIn(punchIn)
                .build();
        AttendanceSummary summary = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(punchIn)
                .punchRecord(punch)
                .build();

        when(clock.instant()).thenReturn(punchOut);
        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of(punch));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(10L, LocalDate.of(2026, 11, 17)))
                .thenReturn(Optional.of(summary));
        when(policyRepo.findByOrganisation(organisation)).thenReturn(Optional.of(policy));
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchOut(10L, new PunchOutRequest());

        assertEquals(punchOut.atZone(ZONE).toLocalDateTime(), response.getPunchOut());
        assertEquals(LocalDate.of(2026, 11, 17), summary.getAttendanceDate());
        assertEquals(7.0, response.getWorkHours());
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, summary.getStatus());
        // Punching out on the next calendar day is not an early exit from the shift.
        assertFalse(Boolean.TRUE.equals(summary.getIsEarlyOut()));
        verify(attendancePolicyService, never()).isEarlyOut(any(), any());
    }

    @Test
    void punchOutWithoutOpenPunchIsTyped() {
        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.empty());

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.punchOut(10L, new PunchOutRequest()));

        assertEquals("ATTENDANCE_NO_OPEN_PUNCH", error.getErrorCode());
    }

    @Test
    void repeatedPunchOutReturnsClosedState() {
        AttendanceSummary summary = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(NOW.minusSeconds(3600))
                .effectivePunchOut(NOW)
                .workHours(1.0)
                .build();

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of());
        when(summaryRepo.findForRead(eq(10L), any(LocalDate.class))).thenReturn(Optional.of(summary));

        PunchRecordResponse response = service.punchOut(10L, new PunchOutRequest());

        assertNotNull(response);
        assertEquals("PRESENT", response.getStatus());
        verify(punchRepo, never()).save(any());
    }

    @Test
    void punchInFailsClosedWhenMultiplePunchesAreOpen() {
        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of(
                PunchInOut.builder().id(55L).employee(employee).build(),
                PunchInOut.builder().id(56L).employee(employee).build()));

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.punchIn(10L, new PunchInRequest()));

        assertEquals("ATTENDANCE_MULTIPLE_ACTIVE_PUNCHES", error.getErrorCode());
        verify(punchRepo, never()).save(any());
    }

    @Test
    void oneOpenPunchConstraintViolationRemainsATypedAttendanceError() {
        preparePunchInWithNoExistingPunch();
        when(punchRepo.save(any(PunchInOut.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate entry for uk_one_open_punch_per_employee"));

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.punchIn(10L, new PunchInRequest()));

        assertEquals("ATTENDANCE_MULTIPLE_ACTIVE_PUNCHES", error.getErrorCode());
    }

    @Test
    void unrelatedIntegrityViolationIsNotTranslatedToAlreadyMarked() {
        preparePunchInWithNoExistingPunch();
        DataIntegrityViolationException databaseError =
                new DataIntegrityViolationException("Foreign key constraint failed");
        when(punchRepo.save(any(PunchInOut.class))).thenThrow(databaseError);

        DataIntegrityViolationException thrown = assertThrows(DataIntegrityViolationException.class,
                () -> service.punchIn(10L, new PunchInRequest()));

        assertSame(databaseError, thrown);
    }

    private void preparePunchInWithNoExistingPunch() {
        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of());
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());
    }

    @Test
    void punchOutRefusesToChooseBetweenOpenPunches() {
        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of(
                PunchInOut.builder().id(55L).employee(employee).build(),
                PunchInOut.builder().id(56L).employee(employee).build()));

        AttendancePolicyException error = assertThrows(AttendancePolicyException.class,
                () -> service.punchOut(10L, new PunchOutRequest()));

        assertEquals("ATTENDANCE_MULTIPLE_ACTIVE_PUNCHES", error.getErrorCode());
        verify(punchRepo, never()).save(any());
    }

    @Test
    void punchOutOnLegacyPunchWithoutAttendanceDateUsesPunchInDate() {
        Instant punchIn = Instant.parse("2026-11-17T04:00:00Z"); // 09:30 IST
        PunchInOut punch = PunchInOut.builder()
                .id(55L)
                .employee(employee)
                .organisation(organisation)
                .punchIn(punchIn)
                .build();
        AttendanceSummary summary = AttendanceSummary.builder()
                .id(7L)
                .employee(employee)
                .organisation(organisation)
                .attendanceDate(LocalDate.of(2026, 11, 17))
                .status(AttendanceSummary.AttendanceStatus.PRESENT)
                .effectivePunchIn(punchIn)
                .punchRecord(punch)
                .build();

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(punchRepo.findOpenPunchesByEmployeeForUpdate(10L)).thenReturn(List.of(punch));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(10L, LocalDate.of(2026, 11, 17)))
                .thenReturn(Optional.of(summary));
        when(policyRepo.findByOrganisation(organisation)).thenReturn(Optional.of(policy));
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchOut(10L, new PunchOutRequest());

        assertEquals(LocalDate.of(2026, 11, 17), punch.getAttendanceDate());
        assertNotNull(response.getPunchOut());
    }
}
