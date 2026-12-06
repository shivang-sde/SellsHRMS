package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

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
import org.springframework.test.context.transaction.TestTransaction;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
import com.sellspark.SellsHRMS.dto.leave.EmployeeLeaveBalanceDTO;
import com.sellspark.SellsHRMS.dto.leave.LeaveRequestDTO;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.leave.InsufficientLeaveBalanceException;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.AttendanceSummaryRepository;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSettlementService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

/**
 * Exercises attendance regularization end-to-end against an H2 database:
 * settlement -> leave create/cancel -> balance update.
 *
 * The regularize() helper mirrors the status-transition block in
 * AttendanceServiceImpl.updateAttendance() so the tested path matches production
 * without booting the full attendance service graph.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:attendanceleavetest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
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
        // Required by the SmtpPasswordConverter JPA @Converter discovered during
        // entity scanning; the DataJpaTest slice does not pick up @Components.
        AesEncryptionUtil.class
})
class AttendanceLeaveIntegrationTest {

    private static final LocalDate ATTENDANCE_DATE = LocalDate.of(2026, 6, 1);

    @Autowired
    private LeaveService leaveService;
    @Autowired
    private AttendanceLeaveSettlementService settlementService;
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
    private LeaveBalanceCalculator leaveBalanceCalculator;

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
    private LeaveType earned;
    private AttendanceSummary summary;
    private String leaveYear;
    private AtomicReference<Instant> testInstant;

    @BeforeEach
    void setUp() {
        testInstant = new AtomicReference<>(Instant.parse("2026-11-27T12:00:00Z"));
        when(clock.instant()).thenAnswer(invocation -> testInstant.get());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);

        String testId = java.util.UUID.randomUUID().toString();
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Attendance Leave Test Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());

        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());

        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-ATT-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("attendance.leave.test." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());

        approver = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("approver.attendance.test." + testId + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());

        casual = leaveTypeRepository.saveAndFlush(leaveType("Casual"));
        earned = leaveTypeRepository.saveAndFlush(leaveType("Earned"));

        leaveYear = leaveService.getCurrentLeaveYear(org.getId());
        balanceRepository.saveAndFlush(balance(employee, casual));
        balanceRepository.saveAndFlush(balance(employee, earned));

        summary = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(ATTENDANCE_DATE)
                .status(AttendanceSummary.AttendanceStatus.ABSENT)
                .build());

        UserPrincipal principal = UserPrincipal.builder()
                .id(approver.getId())
                .email(approver.getEmail())
                .systemRole("ORG_ADMIN")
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

    // Scenario 1: ABSENT -> ON_LEAVE with auto-approve ON.
    @Test
    void regularizeAbsentToOnLeaveWithAutoApproveDeductsOnce() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        assertEquals(AttendanceSummary.AttendanceStatus.ON_LEAVE, summary.getStatus());
        assertNotNull(summary.getLeave());
        assertNotNull(summary.getLeave().getId());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.APPROVE).size());
        assertBalance(casual, 1.0, 11.0);
        assertBalance(earned, 0.0, 12.0);
    }

    // Scenario 2: ABSENT -> ON_LEAVE with auto-approve OFF.
    @Test
    void regularizeAbsentToOnLeaveWithoutAutoApproveCreatesPendingLeaveOnly() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);

        assertNotNull(summary.getLeave());
        assertEquals(Leave.LeaveStatus.PENDING, summary.getLeave().getLeaveStatus());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.PENDING).size());
        assertBalance(casual, 0.0, 12.0);
    }

    // Scenario 3: ON_LEAVE -> PRESENT reverses the linked approved leave.
    @Test
    void regularizeOnLeaveToPresentReversesBalanceAndCancelsLeave() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        regularize(AttendanceSummary.AttendanceStatus.PRESENT, casual, true, null);

        assertNull(summary.getLeave());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.CANCELED).size());
        assertEquals(0, leavesInStatus(Leave.LeaveStatus.APPROVE).size());
        assertBalance(casual, 0.0, 12.0);
    }

    // Scenario 4: ON_LEAVE -> ON_LEAVE (same type/day) is idempotent.
    @Test
    void regularizeOnLeaveToSameOnLeaveIsIdempotent() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);
        Long firstLeaveId = summary.getLeave().getId();

        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        assertEquals(firstLeaveId, summary.getLeave().getId());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.APPROVE).size());
        assertEquals(0, leavesInStatus(Leave.LeaveStatus.CANCELED).size());
        assertBalance(casual, 1.0, 11.0);
    }

    @Test
    void regularizeOnLeaveWithSamePendingLeaveIsIdempotent() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);
        Long firstLeaveId = summary.getLeave().getId();

        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);

        assertEquals(firstLeaveId, summary.getLeave().getId());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.PENDING).size());
        assertEquals(0, leavesInStatus(Leave.LeaveStatus.CANCELED).size());
        assertBalance(casual, 0.0, 12.0);
    }

    // Scenario 5: ON_LEAVE (Casual) -> ON_LEAVE (Earned) swaps the deduction.
    @Test
    void regularizeOnLeaveToDifferentLeaveTypeMovesBalance() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, earned, true, null);

        assertEquals(1, leavesInStatus(Leave.LeaveStatus.CANCELED).size());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.APPROVE).size());
        assertEquals(earned.getId(), summary.getLeave().getLeaveType().getId());
        assertBalance(casual, 0.0, 12.0);
        assertBalance(earned, 1.0, 11.0);
    }

    // Scenario 6: ON_LEAVE -> HALF_DAY cancels the 1-day leave and creates 0.5.
    @Test
    void regularizeOnLeaveToHalfDayRefundsHalfDay() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        regularize(AttendanceSummary.AttendanceStatus.HALF_DAY, casual, true, "FIRST_HALF");

        assertEquals(AttendanceSummary.AttendanceStatus.HALF_DAY, summary.getStatus());
        assertEquals(0.5, summary.getLeave().getLeaveDays(), 0.0001);
        assertBalance(casual, 0.5, 11.5);
    }

    // Scenario 7: HALF_DAY -> ON_LEAVE charges the extra half day.
    @Test
    void regularizeHalfDayToOnLeaveDeductsExtraHalfDay() {
        regularize(AttendanceSummary.AttendanceStatus.HALF_DAY, casual, true, "SECOND_HALF");
        assertBalance(casual, 0.5, 11.5);

        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);

        assertEquals(1.0, summary.getLeave().getLeaveDays(), 0.0001);
        assertBalance(casual, 1.0, 11.0);
    }

    // Scenario 8: PRESENT -> PRESENT performs no leave or balance work.
    @Test
    void regularizePresentToPresentDoesNothing() {
        regularize(AttendanceSummary.AttendanceStatus.PRESENT, casual, true, null);
        regularize(AttendanceSummary.AttendanceStatus.PRESENT, casual, true, null);

        assertEquals(0, leaveRepository.findByEmployeeId(employee.getId()).size());
        assertNull(summary.getLeave());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void editingPendingLeaveDatesCancelsOldAndCreatesNewPendingWithoutBalanceChange() {
        LocalDate oldDate = LocalDate.now(clock).plusDays(10);
        Leave oldLeave = pendingLeave(casual, oldDate);
        LeaveRequestDTO edit = LeaveRequestDTO.builder()
                .startDate(oldDate.plusDays(2))
                .endDate(oldDate.plusDays(2))
                .startDayBreakdown("FULL_DAY")
                .endDayBreakdown("FULL_DAY")
                .reason("Updated date")
                .build();

        var response = leaveService.updateLeave(oldLeave.getId(), edit, employee.getId(), org.getId());

        Leave replacement = leaveRepository.findById(response.getId()).orElseThrow();
        assertNotEquals(oldLeave.getId(), replacement.getId());
        assertEquals(Leave.LeaveStatus.CANCELED,
                leaveRepository.findById(oldLeave.getId()).orElseThrow().getLeaveStatus());
        assertEquals(Leave.LeaveStatus.PENDING, replacement.getLeaveStatus());
        assertEquals(oldDate.plusDays(2), replacement.getStartDate());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void editingBackdatedLeavePreservesItsLeaveYearAndApprovalUsesThatBalance() {
        String oldLeaveYear = "LY2025-26";
        LocalDate backdatedDate = LocalDate.of(2026, 3, 31);
        balanceRepository.saveAndFlush(balance(employee, casual, oldLeaveYear));
        OrganisationAdmin orgAdmin = organisationAdminRepository.saveAndFlush(OrganisationAdmin.builder()
                .organisation(org)
                .email("admin.leave.test." + employee.getId() + "@example.test")
                .fullName("Leave Test Admin")
                .build());
        org.setOrgAdmin(orgAdmin);

        testInstant.set(Instant.parse("2026-03-31T12:00:00Z"));
        LeaveRequestDTO application = leaveRequest(casual, backdatedDate);
        var applied = leaveService.applyLeave(org.getId(), employee.getId(), application);
        Leave original = leaveRepository.findById(applied.getId()).orElseThrow();
        assertEquals(oldLeaveYear, original.getLeaveYear());

        testInstant.set(Instant.parse("2026-04-15T12:00:00Z"));
        var updated = leaveService.updateLeave(
                original.getId(), leaveRequest(casual, backdatedDate), employee.getId(), org.getId());
        Leave replacement = leaveRepository.findById(updated.getId()).orElseThrow();

        assertEquals(oldLeaveYear, replacement.getLeaveYear());
        assertEquals(Leave.LeaveStatus.CANCELED,
                leaveRepository.findById(original.getId()).orElseThrow().getLeaveStatus());
        leaveService.approveLeaveAndReturn(replacement.getId(), approver.getId(), "approved", org.getId());
        assertBalance(casual, oldLeaveYear, 1.0, 11.0);
        assertBalance(casual, leaveYear, 0.0, 12.0);
    }

    @Test
    void concurrentUpdatesOfSamePendingLeaveCreateOnlyOneReplacement() throws Exception {
        LocalDate oldDate = LocalDate.now(clock).plusDays(10);
        Leave oldLeave = pendingLeave(casual, oldDate);
        LeaveRequestDTO edit = leaveRequest(casual, oldDate.plusDays(2));
        Long leaveId = oldLeave.getId();

        TestTransaction.flagForCommit();
        TestTransaction.end();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(() -> updateAfterStart(ready, start, leaveId, edit));
            Future<String> second = executor.submit(() -> updateAfterStart(ready, start, leaveId, edit));
            assertTrue(ready.await(5, TimeUnit.SECONDS), "Both edits should be ready before starting");
            start.countDown();

            List<String> outcomes = List.of(
                    first.get(10, TimeUnit.SECONDS),
                    second.get(10, TimeUnit.SECONDS));
            assertEquals(1L, outcomes.stream().filter("UPDATED"::equals).count());
            assertEquals(1L, outcomes.stream()
                    .filter("This leave was modified concurrently. Please refresh and try again."::equals)
                    .count());
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertEquals(1, leavesInStatus(Leave.LeaveStatus.PENDING).size());
        assertEquals(1, leavesInStatus(Leave.LeaveStatus.CANCELED).size());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void backdatedAttendanceLeaveApprovedAfterBoundaryUsesItsRecordedLeaveYear() {
        String oldLeaveYear = "LY2025-26";
        LocalDate backdatedDate = LocalDate.of(2026, 3, 31);
        balanceRepository.saveAndFlush(balance(employee, casual, oldLeaveYear));
        summary.setAttendanceDate(backdatedDate);
        attendanceSummaryRepository.saveAndFlush(summary);

        testInstant.set(Instant.parse("2026-03-31T12:00:00Z"));
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);
        Leave pending = summary.getLeave();
        assertEquals(oldLeaveYear, pending.getLeaveYear());
        assertEquals(Leave.LeaveStatus.PENDING, pending.getLeaveStatus());

        testInstant.set(Instant.parse("2026-04-15T12:00:00Z"));
        leaveService.approveLeaveAndReturn(pending.getId(), approver.getId(), "approved", org.getId());

        assertBalance(casual, oldLeaveYear, 1.0, 11.0);
        assertBalance(casual, leaveYear, 0.0, 12.0);
    }

    @Test
    void cancelAlreadyCanceledLeaveDoesNotReverseBalanceAgain() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null);
        Leave leave = summary.getLeave();
        leaveService.cancelLeave(leave.getId(), employee.getId(), org.getId());

        leaveService.cancelLeave(leave.getId(), employee.getId(), org.getId());

        assertEquals(Leave.LeaveStatus.CANCELED,
                leaveRepository.findById(leave.getId()).orElseThrow().getLeaveStatus());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void regularizeWithoutBalanceRowFailsWithNotFound() {
        EmployeeLeaveBalance balance = balanceRepository
                .findByEmployeeAndLeaveTypeAndLeaveYear(employee, casual, leaveYear)
                .orElseThrow();
        balanceRepository.delete(balance);
        balanceRepository.flush();

        assertThrows(ResourceNotFoundException.class,
                () -> regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null));
        assertEquals(0, leaveRepository.findByEmployeeId(employee.getId()).size());
    }

    @Test
    void regularizeWithInsufficientBalanceDoesNotCreateOrDeductLeave() {
        // The balance row is the source of truth: an exhausted row (12 allocated,
        // 12 already availed) must block a new leave even when the leave type still
        // advertises an annual limit.
        setBalance(casual, 12.0, 0.0, 0.0, 0.0, 12.0, 0.0);

        assertThrows(InsufficientLeaveBalanceException.class,
                () -> regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, true, null));
        assertEquals(0, leaveRepository.findByEmployeeId(employee.getId()).size());
        assertBalance(casual, 12.0, 0.0);
    }

    // ===== Balance source-of-truth scenarios (apply -> validation -> balance API) =====

    @Test
    void negativeActualBalanceRejectsOneDayApplicationAndMatchesBalanceApi() {
        setBalance(casual, 9.0, 0.0, 0.0, 0.0, 11.0, -2.0);

        InsufficientLeaveBalanceException exception = assertThrows(InsufficientLeaveBalanceException.class,
                () -> leaveService.applyLeave(org.getId(), employee.getId(),
                        leaveRequest(casual, LocalDate.of(2026, 12, 1))));
        assertEquals("Insufficient leave balance. Requested: 1.00 days, Available: -2.00 days",
                exception.getMessage());
        assertEquals(0, leaveRepository.findByEmployeeId(employee.getId()).size());

        // The balance API reports the same number validation used.
        EmployeeLeaveBalanceDTO apiBalance = orgBalance(casual);
        assertEquals(-2.0, apiBalance.getClosingBalance(), 0.0001);
        assertEquals(11.0, apiBalance.getAvailed(), 0.0001);
        assertEquals(9.0, apiBalance.getOpeningBalance(), 0.0001);
    }

    @Test
    void oneRemainingDayAllowsOneDayApplicationAndRejectsTwoDays() {
        setBalance(casual, 9.0, 0.0, 0.0, 0.0, 8.0, 1.0);
        createOrgAdmin();

        var applied = leaveService.applyLeave(org.getId(), employee.getId(),
                leaveRequest(casual, LocalDate.of(2026, 12, 1)));
        assertEquals(1.0, applied.getLeaveDays(), 0.0001);
        assertEquals("PENDING", applied.getStatus());

        assertThrows(InsufficientLeaveBalanceException.class,
                () -> leaveService.applyLeave(org.getId(), employee.getId(),
                        leaveRequest(casual, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11))));
        assertEquals(1, leaveRepository.findByEmployeeId(employee.getId()).size());
        assertBalance(casual, 8.0, 1.0);
    }

    @Test
    void monthlyAccrualIsAppliedOnceAndIncreasesAvailableBalance() {
        setBalance(earned, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        earned.setAccrualRate(1.5);
        leaveTypeRepository.saveAndFlush(earned);

        leaveService.accrueMonthlyLeaves(org.getId(), leaveYear);
        assertBalance(earned, 0.0, 1.5);

        createOrgAdmin();
        var applied = leaveService.applyLeave(org.getId(), employee.getId(),
                leaveRequest(earned, LocalDate.of(2026, 12, 1)));
        assertEquals(1.0, applied.getLeaveDays(), 0.0001);
        assertBalance(earned, 0.0, 1.5);

        assertThrows(InsufficientLeaveBalanceException.class,
                () -> leaveService.applyLeave(org.getId(), employee.getId(),
                        leaveRequest(earned, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11))));
    }

    @Test
    void carryForwardIsIncludedOnceInValidation() {
        setBalance(casual, 3.0, 0.0, 2.0, 0.0, 0.0, 5.0);

        leaveBalanceCalculator.validateLeaveRequest(employee, casual, 5.0, leaveYear,
                LocalDate.of(2026, 4, 1));
        assertThrows(InsufficientLeaveBalanceException.class,
                () -> leaveBalanceCalculator.validateLeaveRequest(employee, casual, 5.5, leaveYear,
                        LocalDate.of(2026, 4, 1)));
    }

    @Test
    void annualAllocationIsRespectedInsteadOfBeingReProrated() {
        casual.setAccrualMethod(LeaveType.AccrualMethod.ANNUAL);
        casual.setAnnualLimit(12);
        leaveTypeRepository.saveAndFlush(casual);
        // Mid-year: the old formula would invent 12/12*monthsElapsed; the allocated
        // opening balance of 9 must remain authoritative.
        setBalance(casual, 9.0, 0.0, 0.0, 0.0, 0.0, 9.0);

        assertEquals(9.0, leaveBalanceCalculator.calculateAvailableBalance(
                employee, casual, leaveYear, LocalDate.of(2026, 4, 1)), 0.0001);
        leaveBalanceCalculator.validateLeaveRequest(employee, casual, 9.0, leaveYear,
                LocalDate.of(2026, 4, 1));
        assertThrows(InsufficientLeaveBalanceException.class,
                () -> leaveBalanceCalculator.validateLeaveRequest(employee, casual, 9.5, leaveYear,
                        LocalDate.of(2026, 4, 1)));
    }

    @Test
    void negativeAndPositiveAdjustmentsAreReflectedInValidation() {
        setBalance(casual, 9.0, 0.0, 0.0, 2.0, 0.0, 7.0);
        assertEquals(7.0, leaveBalanceCalculator.calculateAvailableBalance(
                employee, casual, leaveYear, LocalDate.of(2026, 4, 1)), 0.0001);

        setBalance(casual, 9.0, 5.0, 0.0, 0.0, 0.0, 14.0);
        assertEquals(14.0, leaveBalanceCalculator.calculateAvailableBalance(
                employee, casual, leaveYear, LocalDate.of(2026, 4, 1)), 0.0001);
    }

    @Test
    void failedApprovalNotificationRollsBackLeaveAndBalance() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);
        Long leaveId = summary.getLeave().getId();
        organisationAdminRepository.saveAndFlush(OrganisationAdmin.builder()
                .organisation(org)
                .email("admin.attendance.test." + employee.getId() + "@example.test")
                .build());
        TestTransaction.flagForCommit();
        TestTransaction.end();
        TestTransaction.start();
        doThrow(new IllegalStateException("notification unavailable"))
                .when(notificationEventPublisher).publish(any());

        assertThrows(IllegalStateException.class,
                () -> leaveService.approveLeave(leaveId, approver.getId(), "approved", org.getId()));

        TestTransaction.end();
        TestTransaction.start();
        assertEquals(Leave.LeaveStatus.PENDING, leaveRepository.findById(leaveId).orElseThrow().getLeaveStatus());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void approvingTheSameLeaveTwiceRejectsTheSecondApproval() {
        regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null);
        Long leaveId = summary.getLeave().getId();
        organisationAdminRepository.saveAndFlush(OrganisationAdmin.builder()
                .organisation(org)
                .email("admin.attendance.test." + employee.getId() + "@example.test")
                .build());
        leaveService.approveLeave(leaveId, approver.getId(), "approved", org.getId());

        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> leaveService.approveLeave(leaveId, approver.getId(), "approved again", org.getId()));

        assertEquals("Only pending leaves can be approved.", exception.getMessage());
        assertBalance(casual, 1.0, 11.0);
    }

    @Test
    void halfDayWithoutHalfDayTypeFailsBeforeCreatingLeave() {
        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> regularize(AttendanceSummary.AttendanceStatus.HALF_DAY, casual, true, null));

        assertEquals("Half Day Type (FIRST_HALF / SECOND_HALF) is required for HALF_DAY status.",
                exception.getMessage());
        assertEquals(0, leaveRepository.findByEmployeeId(employee.getId()).size());
        assertBalance(casual, 0.0, 12.0);
    }

    @Test
    void multipleLegacyOverlappingLeavesAreLeftForHrToResolve() {
        Leave first = pendingLeave(casual, ATTENDANCE_DATE);
        Leave second = pendingLeave(earned, ATTENDANCE_DATE);

        assertThrows(InvalidOperationException.class,
                () -> regularize(AttendanceSummary.AttendanceStatus.ON_LEAVE, casual, false, null));

        assertEquals(Leave.LeaveStatus.PENDING, leaveRepository.findById(first.getId()).orElseThrow().getLeaveStatus());
        assertEquals(Leave.LeaveStatus.PENDING, leaveRepository.findById(second.getId()).orElseThrow().getLeaveStatus());
        assertEquals(2, leaveRepository.findByEmployeeId(employee.getId()).size());
    }

    private void regularize(AttendanceSummary.AttendanceStatus newStatus, LeaveType type,
            boolean autoApprove, String halfDayType) {
        PunchRecordResponse request = new PunchRecordResponse();
        request.setSummaryId(summary.getId());
        request.setStatus(newStatus.name());
        request.setLeaveTypeId(type.getId());
        request.setAutoApproveLeave(autoApprove);
        request.setHalfDayType(halfDayType);
        request.setLeaveReason("Integration test regularization");

        // Mirrors the status-transition block in AttendanceServiceImpl.updateAttendance.
        AttendanceSummary.AttendanceStatus oldStatus = summary.getStatus();
        summary.setStatus(newStatus);
        boolean wasOnLeave = oldStatus == AttendanceSummary.AttendanceStatus.ON_LEAVE
                || oldStatus == AttendanceSummary.AttendanceStatus.HALF_DAY;
        boolean isOnLeave = newStatus == AttendanceSummary.AttendanceStatus.ON_LEAVE
                || newStatus == AttendanceSummary.AttendanceStatus.HALF_DAY;
        if (isOnLeave) {
            settlementService.processLeaveForAttendance(summary, request);
        } else if (wasOnLeave && summary.getLeave() != null) {
            settlementService.reverseLeaveForAttendance(summary);
        }
        attendanceSummaryRepository.saveAndFlush(summary);
    }

    private LeaveType leaveType(String name) {
        return LeaveType.builder()
                .organisation(org)
                .name(name)
                .annualLimit(12)
                .accrualRate(0.0)
                // PRO_RATA makes the full annual limit available at any point in the
                // leave year, so balance assertions do not depend on the test run month.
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

    private Leave pendingLeave(LeaveType type, LocalDate date) {
        return pendingLeave(type, date, leaveYear);
    }

    private Leave pendingLeave(LeaveType type, LocalDate date, String year) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(type)
                .startDate(date)
                .endDate(date)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.0)
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear(year)
                .build());
    }

    private EmployeeLeaveBalance balance(Employee employee, LeaveType type) {
        return balance(employee, type, leaveYear);
    }

    private EmployeeLeaveBalance balance(Employee employee, LeaveType type, String year) {
        return EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(type)
                .leaveYear(year)
                .openingBalance(12.0)
                .accrued(0.0)
                .availed(0.0)
                .closingBalance(12.0)
                .build();
    }

    private List<Leave> leavesInStatus(Leave.LeaveStatus status) {
        return leaveRepository.findByEmployeeId(employee.getId()).stream()
                .filter(leave -> leave.getLeaveStatus() == status)
                .toList();
    }

    private void assertBalance(LeaveType type, double expectedAvailed, double expectedClosing) {
        assertBalance(type, leaveYear, expectedAvailed, expectedClosing);
    }

    private void setBalance(LeaveType type, double opening, double accrued, double carriedForward,
            double encashed, double availed, double closing) {
        EmployeeLeaveBalance balance = balanceRepository
                .findByEmployeeAndLeaveTypeAndLeaveYear(employee, type, leaveYear)
                .orElseGet(() -> balance(employee, type));
        balance.setOpeningBalance(opening);
        balance.setAccrued(accrued);
        balance.setCarriedForward(carriedForward);
        balance.setEncashed(encashed);
        balance.setAvailed(availed);
        balance.setClosingBalance(closing);
        balanceRepository.saveAndFlush(balance);
    }

    private EmployeeLeaveBalanceDTO orgBalance(LeaveType type) {
        return leaveService.getOrgEmployeeLeaveBalances(org.getId(), leaveYear).stream()
                .filter(b -> employee.getId().equals(b.getEmployeeId())
                        && type.getId().equals(b.getLeaveTypeId()))
                .findFirst()
                .orElseThrow();
    }

    private void createOrgAdmin() {
        OrganisationAdmin admin = organisationAdminRepository.saveAndFlush(OrganisationAdmin.builder()
                .organisation(org)
                .email("admin.balance.test." + employee.getId() + "@example.test")
                .fullName("Balance Test Admin")
                .build());
        org.setOrgAdmin(admin);
        organisationRepository.saveAndFlush(org);
    }

    private LeaveRequestDTO leaveRequest(LeaveType type, LocalDate start, LocalDate end) {
        return LeaveRequestDTO.builder()
                .leaveTypeId(type.getId())
                .startDate(start)
                .startDayBreakdown("FULL_DAY")
                .endDate(end)
                .endDayBreakdown("FULL_DAY")
                .reason("Integration test leave")
                .isHalfDay(false)
                .build();
    }

    private void assertBalance(LeaveType type, String year, double expectedAvailed, double expectedClosing) {
        EmployeeLeaveBalance balance = balanceRepository
                .findByEmployeeAndLeaveTypeAndLeaveYear(employee, type, year)
                .orElseThrow();
        assertEquals(expectedAvailed, balance.getAvailed(), 0.0001, "availed for " + type.getName());
        assertEquals(expectedClosing, balance.getClosingBalance(), 0.0001, "closing for " + type.getName());
        assertTrue(balance.getClosingBalance() >= 0, "closing balance must not be negative");
    }

    private LeaveRequestDTO leaveRequest(LeaveType type, LocalDate date) {
        return LeaveRequestDTO.builder()
                .leaveTypeId(type.getId())
                .startDate(date)
                .startDayBreakdown("FULL_DAY")
                .endDate(date)
                .endDayBreakdown("FULL_DAY")
                .reason("Integration test leave")
                .isHalfDay(false)
                .build();
    }

    private String updateAfterStart(
            CountDownLatch ready, CountDownLatch start, Long leaveId, LeaveRequestDTO edit) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent leave edit");
        }
        try {
            leaveService.updateLeave(leaveId, edit, employee.getId(), org.getId());
            return "UPDATED";
        } catch (InvalidOperationException exception) {
            return exception.getMessage();
        }
    }
}
