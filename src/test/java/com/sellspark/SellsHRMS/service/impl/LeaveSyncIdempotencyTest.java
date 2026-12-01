package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

/**
 * Attendance sync is link-only and idempotent: running it again for the same
 * leave must not duplicate links, change statuses, or touch another leave.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leavesyncidem;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ AttendanceLeaveSyncServiceImpl.class, AesEncryptionUtil.class })
class LeaveSyncIdempotencyTest {

    private static final LocalDate LEAVE_DATE = LocalDate.of(2026, 6, 1);

    @Autowired
    private AttendanceLeaveSyncServiceImpl syncService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private LeaveTypeRepository leaveTypeRepository;
    @Autowired
    private LeaveRepository leaveRepository;
    @Autowired
    private AttendanceSummaryRepository attendanceSummaryRepository;

    private Organisation org;
    private Employee employee;
    private LeaveType casual;
    private AttendanceSummary firstDay;
    private AttendanceSummary secondDay;

    @BeforeEach
    void setUp() {
        String testId = UUID.randomUUID().toString();
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Sync Idempotency Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());
        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-SYNC-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("sync.idem." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());
        casual = leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .organisation(org)
                .name("Casual " + testId)
                .annualLimit(12)
                .accrualRate(0.0)
                .accrualMethod(LeaveType.AccrualMethod.PRO_RATA)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .allowHalfDay(true)
                .isActive(true)
                .build());
        firstDay = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(LEAVE_DATE)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build());
        secondDay = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(LEAVE_DATE.plusDays(1))
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build());
    }

    @Test
    void syncingSameLeaveTwiceIsIdempotent() {
        Leave leave = leave(LEAVE_DATE, LEAVE_DATE.plusDays(1), 2.0);

        syncService.syncApprovedLeaveToAttendance(leave);
        syncService.syncApprovedLeaveToAttendance(leave);

        AttendanceSummary reloadedFirst = attendanceSummaryRepository.findById(firstDay.getId()).orElseThrow();
        AttendanceSummary reloadedSecond = attendanceSummaryRepository.findById(secondDay.getId()).orElseThrow();
        assertLinkedTo(reloadedFirst, leave);
        assertLinkedTo(reloadedSecond, leave);
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, reloadedFirst.getStatus());
        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, reloadedSecond.getStatus());
        assertEquals(2, attendanceSummaryRepository.findAll().size(), "sync must never duplicate summaries");
    }

    @Test
    void halfDayLeaveMarksTheSummaryAsHalfDay() {
        Leave leave = leave(LEAVE_DATE, LEAVE_DATE, 0.5);

        syncService.syncApprovedLeaveToAttendance(leave);

        AttendanceSummary reloaded = attendanceSummaryRepository.findById(firstDay.getId()).orElseThrow();
        assertLinkedTo(reloaded, leave);
        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, reloaded.getStatus());
    }

    @Test
    void syncingOverAnotherLeavesSummaryFailsInsteadOfStealingIt() {
        Leave first = leave(LEAVE_DATE, LEAVE_DATE, 1.0);
        syncService.syncApprovedLeaveToAttendance(first);

        Leave second = leave(LEAVE_DATE, LEAVE_DATE, 1.0);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> syncService.syncApprovedLeaveToAttendance(second));

        assertTrue(error.getMessage().contains("overlaps existing attendance regularization"));
        AttendanceSummary reloaded = attendanceSummaryRepository.findById(firstDay.getId()).orElseThrow();
        assertNotNull(reloaded.getLeave());
        assertEquals(first.getId(), reloaded.getLeave().getId());
    }

    private void assertLinkedTo(AttendanceSummary summary, Leave leave) {
        assertNotNull(summary.getLeave(), "summary should be linked to a leave");
        assertEquals(leave.getId(), summary.getLeave().getId());
        assertEquals(AttendanceSummary.AttendanceSource.LEAVE_SYSTEM, summary.getSource());
    }

    private Leave leave(LocalDate start, LocalDate end, double days) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .startDate(start)
                .endDate(end)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(days)
                .leaveStatus(Leave.LeaveStatus.APPROVE)
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear("LY2026-27")
                .appliedOn(LEAVE_DATE.minusDays(1))
                .build());
    }
}
