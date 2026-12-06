package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.InvariantViolation;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.ReconciliationReport;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveReconciliationAuditRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.LeaveReconciliationService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

/**
 * One deliberately corrupted row per invariant (I1-I7). Each test proves the
 * reconciliation detects the violation and that removing the corruption makes
 * the invariant pass again; the I1/I2 tests additionally prove heal repairs the
 * balance without touching anything else.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leaverecontest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LeaveYearRolloverServiceImpl.class,
        LeaveServiceImpl.class,
        AttendanceLeaveSettlementServiceImpl.class,
        AttendanceLeaveSyncServiceImpl.class,
        LeaveBalanceGuard.class,
        LeaveBalanceCalculator.class,
        LeaveReconciliationServiceImpl.class,
        AesEncryptionUtil.class
})
class LeaveReconciliationIntegrationTest {

    private static final LocalDate LEAVE_DATE = LocalDate.of(2026, 6, 1);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

    @Autowired
    private LeaveReconciliationService reconciliationService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private OrganisationPolicyRepository organisationPolicyRepository;
    @Autowired
    private OrganisationAdminRepository organisationAdminRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private LeaveTypeRepository leaveTypeRepository;
    @Autowired
    private LeaveRepository leaveRepository;
    @Autowired
    private EmployeeLeaveBalanceRepository balanceRepository;
    @Autowired
    private AttendanceSummaryRepository attendanceSummaryRepository;
    @Autowired
    private LeaveReconciliationAuditRepository auditRepository;

    @MockBean
    private NotificationEventPublisher notificationEventPublisher;
    @MockBean
    private EmployeeHierarchyUtil employeeHierarchyUtil;
    @MockBean
    private Clock clock;

    private Organisation org;
    private Employee employee;
    private User approver;
    private LeaveType casual;
    private String leaveYear;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-11-27T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);

        String testId = UUID.randomUUID().toString();
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Reconciliation Test Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());

        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-REC-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("recon." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());

        approver = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("approver.recon." + testId + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());

        casual = leaveTypeRepository.saveAndFlush(leaveType());
        leaveYear = "LY2026-27";
        balanceRepository.saveAndFlush(balance());

        UserPrincipal principal = UserPrincipal.builder()
                .id(approver.getId())
                .email(approver.getEmail())
                .systemRole("SUPER_ADMIN")
                .organisationId(org.getId())
                .employeeId(employee.getId())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void healthyOrganisationReportsNoViolations() {
        ReconciliationReport report = reconciliationService.reconcile(org.getId(), leaveYear);

        assertTrue(report.isHealthy(), () -> "Expected healthy but got " + report.getViolations());
        assertTrue(report.getViolations().isEmpty());
    }

    @Test
    void i1DetectsAvailedThatDoesNotMatchApprovedLeavesAndHealRepairsIt() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE, 1.0);
        EmployeeLeaveBalance balance = reloadBalance();
        balance.setAvailed(0.0);
        balance.setClosingBalance(12.0);
        balanceRepository.saveAndFlush(balance);

        assertFalse(violations("I1").isEmpty(), "availed=0 while 1 approved day exists");

        reconciliationService.heal(org.getId(), leaveYear, approver.getId());

        EmployeeLeaveBalance healed = reloadBalance();
        assertEquals(1.0, healed.getAvailed(), 0.0001);
        assertEquals(11.0, healed.getClosingBalance(), 0.0001);
        assertTrue(violations("I1").isEmpty(), "I1 must pass after heal");
        assertNotNull(leave.getId());
        assertEquals(1, auditRepository.findAll().size(), "heal must leave an audit row");
    }

    @Test
    void i2DetectsBrokenClosingBalanceMathAndHealRepairsIt() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE, 1.0);
        EmployeeLeaveBalance balance = reloadBalance();
        balance.setAvailed(1.0);
        balance.setClosingBalance(12.0); // should be 11
        balanceRepository.saveAndFlush(balance);

        assertFalse(violations("I2").isEmpty(), "closing=12 is inconsistent with availed=1");

        reconciliationService.heal(org.getId(), leaveYear, approver.getId());

        EmployeeLeaveBalance healed = reloadBalance();
        assertEquals(11.0, healed.getClosingBalance(), 0.0001);
        assertTrue(violations("I2").isEmpty(), "I2 must pass after heal");
        assertNotNull(leave.getId());
    }

    @Test
    void i3DetectsLeaveYearThatDoesNotMatchStartDate() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE, 1.0);
        leave.setLeaveYear("LY2020-21");
        leaveRepository.saveAndFlush(leave);

        List<InvariantViolation> violated = violations("I3");
        assertEquals(1, violated.size());
        assertEquals(leave.getId(), violated.get(0).getEntityId());

        leave.setLeaveYear(leaveYear);
        leaveRepository.saveAndFlush(leave);

        assertTrue(violations("I3").isEmpty(), "I3 must pass once leaveYear matches startDate");
    }

    @Test
    void i3DetectsNullLeaveYear() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE, 1.0);
        leave.setLeaveYear(null);
        leaveRepository.saveAndFlush(leave);

        assertEquals(1, violations("I3").size());

        leave.setLeaveYear(leaveYear);
        leaveRepository.saveAndFlush(leave);

        assertTrue(violations("I3").isEmpty());
    }

    @Test
    void i4DetectsOverlappingApprovedLeavesOfSameType() {
        Leave first = approvedLeave(LEAVE_DATE, LEAVE_DATE.plusDays(1), 2.0);
        Leave second = approvedLeave(LEAVE_DATE.plusDays(1), LEAVE_DATE.plusDays(2), 2.0);
        EmployeeLeaveBalance balance = reloadBalance();
        balance.setAvailed(4.0);
        balance.setClosingBalance(8.0);
        balanceRepository.saveAndFlush(balance);

        List<InvariantViolation> violated = violations("I4");
        assertEquals(1, violated.size());
        assertTrue(violated.get(0).getMessage().contains(first.getId() + " and " + second.getId())
                || violated.get(0).getMessage().contains(second.getId() + " and " + first.getId()));

        second.setLeaveStatus(Leave.LeaveStatus.CANCELED);
        leaveRepository.saveAndFlush(second);

        assertTrue(violations("I4").isEmpty(), "I4 must pass once the overlap is canceled");
    }

    @Test
    void i5DetectsAttendanceSummaryLinkedToLeaveOutsideItsDateRange() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE.plusDays(1), 2.0);
        EmployeeLeaveBalance balance = reloadBalance();
        balance.setAvailed(2.0);
        balance.setClosingBalance(10.0);
        balanceRepository.saveAndFlush(balance);

        AttendanceSummary summary = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(LEAVE_DATE.plusDays(5))
                .status(AttendanceSummary.AttendanceStatus.ON_LEAVE)
                .leave(leave)
                .build());

        List<InvariantViolation> violated = violations("I5");
        assertEquals(1, violated.size());
        assertEquals(summary.getId(), violated.get(0).getEntityId());

        summary.setAttendanceDate(LEAVE_DATE);
        attendanceSummaryRepository.saveAndFlush(summary);

        assertTrue(violations("I5").isEmpty(), "I5 must pass once the date is inside the leave range");
    }

    @Test
    void i6DetectsAttendanceLeaveDaysThatDoNotMatchApprovedLeaveDays() {
        approvedLeave(LEAVE_DATE, LEAVE_DATE.plusDays(1), 2.0);
        EmployeeLeaveBalance balance = reloadBalance();
        balance.setAvailed(2.0);
        balance.setClosingBalance(10.0);
        balanceRepository.saveAndFlush(balance);

        AttendanceSummary firstDay = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(LEAVE_DATE)
                .status(AttendanceSummary.AttendanceStatus.ON_LEAVE)
                .build());

        List<InvariantViolation> violated = violations("I6");
        assertEquals(1, violated.size());
        assertEquals("1.0", violated.get(0).getActual());
        assertEquals("2.0", violated.get(0).getExpected());

        attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(LEAVE_DATE.plusDays(1))
                .status(AttendanceSummary.AttendanceStatus.ON_LEAVE)
                .build());

        assertTrue(violations("I6").isEmpty(), "I6 must pass when day counts match");
        assertNotNull(firstDay.getId());
    }

    @Test
    void i7DetectsFutureAndMissingAppliedOn() {
        Leave leave = approvedLeave(LEAVE_DATE, LEAVE_DATE, 1.0);
        leave.setAppliedOn(TODAY.plusDays(1));
        leaveRepository.saveAndFlush(leave);

        assertEquals(1, violations("I7").size());

        leave.setAppliedOn(null);
        leaveRepository.saveAndFlush(leave);
        assertEquals(1, violations("I7").size());
        assertTrue(violations("I7").get(0).getMessage().contains("no applied_on"));

        leave.setAppliedOn(TODAY.minusDays(5));
        leaveRepository.saveAndFlush(leave);
        assertTrue(violations("I7").isEmpty(), "I7 must pass for a sane applied_on");
    }

    @Test
    void healIsRejectedForNonAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        UserPrincipal.builder().id(99L).systemRole("EMPLOYEE").build(), null, List.of()));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> reconciliationService.heal(org.getId(), leaveYear, 99L));
    }

    private List<InvariantViolation> violations(String type) {
        return reconciliationService.reconcile(org.getId(), leaveYear).getViolations().stream()
                .filter(violation -> type.equals(violation.getType()))
                .toList();
    }

    private Leave approvedLeave(LocalDate start, LocalDate end, double days) {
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
                .leaveYear(leaveYear)
                .appliedOn(TODAY.minusDays(10))
                .build());
    }

    private EmployeeLeaveBalance balance() {
        return EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .leaveYear(leaveYear)
                .openingBalance(12.0)
                .accrued(0.0)
                .availed(0.0)
                .closingBalance(12.0)
                .balanceStatus(EmployeeLeaveBalance.BalanceStatus.ACTIVE)
                .build();
    }

    private EmployeeLeaveBalance reloadBalance() {
        return balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(employee, casual, leaveYear).orElseThrow();
    }

    private LeaveType leaveType() {
        return LeaveType.builder()
                .organisation(org)
                .name("Casual " + UUID.randomUUID())
                .annualLimit(12)
                .accrualRate(0.0)
                .accrualMethod(LeaveType.AccrualMethod.PRO_RATA)
                .carryForwardAllowed(false)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .allowHalfDay(true)
                .requiresApproval(true)
                .availableDuringProbation(true)
                .includeHolidaysInLeave(true)
                .isActive(true)
                .build();
    }
}
