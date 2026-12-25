package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.attendance.PunchInRequest;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Device;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Holiday;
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
class AttendanceServiceImplWeekOffHolidayTest {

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
    void punchInWorksOnNormalWorkdayAndSetsPresentStatus() {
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
        when(attendancePolicyService.isLate(employee, NOW)).thenReturn(false);
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> {
            PunchInOut punch = invocation.getArgument(0);
            punch.setId(55L);
            return punch;
        });
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchIn(10L, request);

        assertEquals(55L, response.getPunchId());
        assertEquals("PRESENT", response.getStatus());
        verify(summaryRepo).save(any(AttendanceSummary.class));
    }

    @Test
    void punchInWorksOnWeekOffAndSetsWeekOffWorkedStatus() {
        PunchInRequest request = new PunchInRequest();
        request.setClientTimestamp(Instant.parse("2020-01-01T00:00:00Z"));
        request.setPunchedFrom("WFO");
        request.setSource("WEB");

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        doReturn(true).when(attendancePolicyService).isWeekOff(any(LocalDate.class), any());
        when(attendancePolicyService.holiday(eq(employee), any(LocalDate.class))).thenReturn(Optional.empty());
        when(attendancePolicyService.newSummary(eq(employee), any(LocalDate.class)))
                .thenAnswer(invocation -> AttendanceSummary.builder()
                        .id(7L)
                        .employee(employee)
                        .organisation(organisation)
                        .attendanceDate(invocation.getArgument(1))
                        .status(AttendanceSummary.AttendanceStatus.PENDING)
                        .build());
        when(attendancePolicyService.isLate(employee, NOW)).thenReturn(false);
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> {
            PunchInOut punch = invocation.getArgument(0);
            punch.setId(55L);
            return punch;
        });
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchIn(10L, request);

        assertEquals(55L, response.getPunchId());
        assertEquals("WEEK_OFF_WORKED", response.getStatus());
        verify(summaryRepo).save(any(AttendanceSummary.class));
    }

    @Test
    void punchInWorksOnHolidayAndSetsHolidayWorkedStatus() {
        PunchInRequest request = new PunchInRequest();
        request.setClientTimestamp(Instant.parse("2020-01-01T00:00:00Z"));
        request.setPunchedFrom("WFO");
        request.setSource("WEB");

        when(employeeRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(employee));
        when(summaryRepo.findByEmployeeIdAndAttendanceDate(eq(10L), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        doReturn(false).when(attendancePolicyService).isWeekOff(any(LocalDate.class), any());
        when(attendancePolicyService.holiday(any(), any()))
                .thenReturn(Optional.of(Holiday.builder().id(1L).holidayName("Diwali").build()));
        when(attendancePolicyService.newSummary(eq(employee), any(LocalDate.class)))
                .thenAnswer(invocation -> AttendanceSummary.builder()
                        .id(7L)
                        .employee(employee)
                        .organisation(organisation)
                        .attendanceDate(invocation.getArgument(1))
                        .status(AttendanceSummary.AttendanceStatus.PENDING)
                        .build());
        when(attendancePolicyService.isLate(employee, NOW)).thenReturn(false);
        when(punchRepo.save(any(PunchInOut.class))).thenAnswer(invocation -> {
            PunchInOut punch = invocation.getArgument(0);
            punch.setId(55L);
            return punch;
        });
        when(summaryRepo.save(any(AttendanceSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PunchRecordResponse response = service.punchIn(10L, request);

        assertEquals(55L, response.getPunchId());
        assertEquals("HOLIDAY_WORKED", response.getStatus());
        verify(summaryRepo).save(any(AttendanceSummary.class));
    }

    @Test
    void punchInIsIdempotentWhenAlreadyPresent() {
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
    void failedDatabasePersistenceDoesNotReturnSuccess() {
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
        when(attendancePolicyService.isLate(employee, NOW)).thenReturn(false);

        // Make summary save fail with DataIntegrityViolationException
        when(summaryRepo.save(any(AttendanceSummary.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("Duplicate entry"));

        PunchInRequest request = new PunchInRequest();
        request.setClientTimestamp(Instant.parse("2020-01-01T00:00:00Z"));
        request.setPunchedFrom("WFO");
        request.setSource("WEB");

        org.springframework.dao.DataIntegrityViolationException error = assertThrows(
                org.springframework.dao.DataIntegrityViolationException.class,
                () -> service.punchIn(10L, request));

        assertNotNull(error);
    }
}