package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.transaction.TestTransaction;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentRequest;
import com.sellspark.SellsHRMS.dto.leave.adjustment.LeaveBalanceAdjustmentResultDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveBalanceAdjustmentRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.LeaveBalanceAdjustmentService;
import com.sellspark.SellsHRMS.service.LeaveReconciliationService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leaveadjustmenttest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LeaveBalanceAdjustmentServiceImpl.class,
        LeaveYearRolloverServiceImpl.class,
        LeaveServiceImpl.class,
        LeaveReconciliationServiceImpl.class,
        AttendanceLeaveSyncServiceImpl.class,
        LeaveBalanceGuard.class,
        LeaveBalanceCalculator.class,
        AesEncryptionUtil.class,
        LeaveBalanceAdjustmentIntegrationTest.TestClockConfig.class
})
class LeaveBalanceAdjustmentIntegrationTest {

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-27T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private LeaveBalanceAdjustmentService adjustmentService;
    @Autowired
    private LeaveService leaveService;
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
    private LeaveBalanceAdjustmentRepository adjustmentRepository;

    @MockBean
    private NotificationEventPublisher notificationEventPublisher;
    @MockBean
    private EmployeeHierarchyUtil employeeHierarchyUtil;

    private Organisation org;
    private Organisation otherOrg;
    private Employee employee;
    private Employee otherEmployee;
    private User adminUser;
    private LeaveType casual;
    private LeaveType otherCasual;
    private String leaveYear;
    private EmployeeLeaveBalance balance;

    @BeforeEach
    void setUp() {
        org = organisationRepository.saveAndFlush(org("Adjustment Org"));
        otherOrg = organisationRepository.saveAndFlush(org("Other Adjustment Org"));
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(otherOrg)
                .leaveYearStartMonth(4)
                .build());

        employee = employeeRepository.saveAndFlush(employee(org, "ADJ"));
        otherEmployee = employeeRepository.saveAndFlush(employee(otherOrg, "OTH"));
        adminUser = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("admin.adjustment." + employee.getEmployeeCode() + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());

        casual = leaveTypeRepository.saveAndFlush(leaveType(org, "Casual"));
        otherCasual = leaveTypeRepository.saveAndFlush(leaveType(otherOrg, "Casual"));

        leaveYear = leaveService.getCurrentLeaveYear(org.getId());
        balance = balanceRepository.saveAndFlush(balance(employee, casual, 5.0, 5.0));
        balanceRepository.saveAndFlush(balance(otherEmployee, otherCasual, 5.0, 5.0));

        UserPrincipal principal = UserPrincipal.builder()
                .id(adminUser.getId())
                .email(adminUser.getEmail())
                .systemRole("ORG_ADMIN")
                .organisationId(org.getId())
                .name("HR Admin")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // 1-4: credit 5 -> 8, debit 5 -> 3, set 5 -> 10, set 5 -> 2.
    @Test
    void creditDebitAndSetBalanceUseTheAdjustedComponent() {
        apply("CREDIT", 3.0, 5.0);
        assertBalance(8.0, 3.0);

        setTarget(5.0);
        assertBalance(5.0, 0.0);

        apply("DEBIT", 2.0, 5.0);
        assertBalance(3.0, -2.0);

        setTarget(10.0);
        assertBalance(10.0, 5.0);

        setTarget(2.0);
        assertBalance(2.0, -3.0);

        List<LeaveBalanceAdjustmentDTO> history = adjustmentService.historyForBalance(org.getId(), balance.getId());
        assertEquals(5, history.size());
        assertEquals("SET_BALANCE", history.get(0).getOperation());
        assertEquals(10.0, history.get(0).getPreviousClosingBalance(), 0.0001);
        assertEquals(2.0, history.get(0).getNewClosingBalance(), 0.0001);
        assertEquals(-8.0, history.get(0).getEffectiveDelta(), 0.0001);
    }

    // 5: a legitimately negative balance can be corrected, and negative targets are valid.
    @Test
    void negativeBalancesCanBeCreditedAndSet() {
        // A legitimate negative balance: 9 opening days less 11 encashed days.
        setRawBalance(9.0, 0.0, 0.0, 11.0, 0.0, -2.0, 0.0);

        apply("CREDIT", 3.0, -2.0);
        assertBalance(1.0, 3.0);

        LeaveBalanceAdjustmentPreviewDTO preview = adjustmentService.preview(org.getId(), balance.getId(),
                request("SET_BALANCE", -1.0, null, null));
        assertEquals(-2.0, preview.getEffectiveDelta(), 0.0001);
        assertEquals(-1.0, preview.getProjectedClosingBalance(), 0.0001);
    }

    // 6: decimal days keep 2-decimal precision and the invariant still holds.
    @Test
    void decimalAdjustmentsAreRoundedConsistently() {
        apply("CREDIT", 1.25, 5.0);
        assertBalance(6.25, 1.25);

        LeaveBalanceAdjustmentResultDTO result = adjustmentService.apply(org.getId(), balance.getId(),
                request("SET_BALANCE", 2.345, "Correct to policy", 6.25), adminActor());
        assertEquals(2.35, result.getBalance().getClosingBalance(), 0.0001);
        assertEquals(-2.65, result.getBalance().getAdjusted(), 0.0001);
    }

    // 7: reconciliation keeps the adjustment and repairs only leave consumption.
    @Test
    void reconciliationPreservesAdjustments() {
        apply("CREDIT", 3.0, 5.0);
        // Simulate drift from outside the adjustment path.
        balance = balanceRepository.findById(balance.getId()).orElseThrow();
        balance.setAvailed(4.0);
        balance.setClosingBalance(4.0);
        balanceRepository.saveAndFlush(balance);

        var repairs = reconciliationService.heal(org.getId(), leaveYear, adminUser.getId());

        assertEquals(1, repairs.size());
        EmployeeLeaveBalance healed = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(0.0, healed.getAvailed(), 0.0001);
        assertEquals(8.0, healed.getClosingBalance(), 0.0001);
        assertEquals(3.0, healed.getAdjusted(), 0.0001);
        assertEquals(1, adjustmentRepository.findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(
                balance.getId()).size());
    }

    // 8: monthly accrual adds to accrued without touching the adjustment.
    @Test
    void monthlyAccrualPreservesAdjustments() {
        apply("CREDIT", 3.0, 5.0);
        casual.setAccrualRate(1.5);
        leaveTypeRepository.saveAndFlush(casual);

        leaveService.accrueMonthlyLeaves(org.getId(), leaveYear);

        EmployeeLeaveBalance accruedBalance = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(1.5, accruedBalance.getAccrued(), 0.0001);
        assertEquals(3.0, accruedBalance.getAdjusted(), 0.0001);
        assertEquals(9.5, accruedBalance.getClosingBalance(), 0.0001);
    }

    // 9: approving a leave debits availed only; the adjustment survives.
    @Test
    void leaveApprovalPreservesAdjustments() {
        apply("CREDIT", 3.0, 5.0);
        createOrgAdmin();
        Leave leave = pendingLeave(LocalDate.of(2026, 12, 1), 1.0);

        leaveService.approveLeave(leave.getId(), adminUser.getId(), "approved", org.getId());

        EmployeeLeaveBalance approvedBalance = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(1.0, approvedBalance.getAvailed(), 0.0001);
        assertEquals(3.0, approvedBalance.getAdjusted(), 0.0001);
        assertEquals(7.0, approvedBalance.getClosingBalance(), 0.0001);
    }

    // 10: cancelling reverses only the leave consumption, never the adjustment.
    @Test
    void leaveCancellationReversesOnlyLeaveConsumption() {
        apply("CREDIT", 3.0, 5.0);
        createOrgAdmin();
        Leave leave = pendingLeave(LocalDate.of(2026, 12, 1), 1.0);
        leaveService.approveLeave(leave.getId(), adminUser.getId(), "approved", org.getId());

        leaveService.cancelLeave(leave.getId(), employee.getId(), org.getId());

        EmployeeLeaveBalance cancelledBalance = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(0.0, cancelledBalance.getAvailed(), 0.0001);
        assertEquals(3.0, cancelledBalance.getAdjusted(), 0.0001);
        assertEquals(8.0, cancelledBalance.getClosingBalance(), 0.0001);
    }

    // 11: carry-forward is a component and remains intact after an adjustment.
    @Test
    void carryForwardAndEncashmentRemainCorrectWithAdjustments() {
        balance = balanceRepository.findById(balance.getId()).orElseThrow();
        balance.setOpeningBalance(2.0);
        balance.setCarriedForward(2.0);
        balance.setEncashed(1.0);
        balance.setClosingBalance(3.0);
        balanceRepository.saveAndFlush(balance);

        apply("CREDIT", 1.0, 3.0);

        EmployeeLeaveBalance adjustedBalance = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(4.0, adjustedBalance.getClosingBalance(), 0.0001);
        assertEquals(2.0, adjustedBalance.getCarriedForward(), 0.0001);
        assertEquals(1.0, adjustedBalance.getEncashed(), 0.0001);
        assertEquals(1.0, adjustedBalance.getAdjusted(), 0.0001);
    }

    // 12-14: organisation ownership and role checks.
    @Test
    void crossOrganisationAdjustmentIsRejected() {
        EmployeeLeaveBalance foreignBalance = balanceRepository
                .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(otherEmployee.getId(), otherCasual.getId(), leaveYear)
                .orElseThrow();

        assertThrows(AccessDeniedException.class,
                () -> adjustmentService.apply(org.getId(), foreignBalance.getId(),
                        request("CREDIT", 1.0, "wrong org", 5.0), adminActor()));
        assertThrows(AccessDeniedException.class,
                () -> adjustmentService.getBalance(org.getId(), foreignBalance.getId()));
    }

    @Test
    void employeeCannotAdjustTheirOwnBalance() {
        AdjustmentActor self = new AdjustmentActor(adminUser.getId(), employee.getId(), "Self Admin", "ORG_ADMIN");

        assertThrows(AccessDeniedException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(),
                        request("CREDIT", 1.0, "self", 5.0), self));
        assertBalance(5.0, 0.0);
    }

    @Test
    void unauthorisedRoleCannotAdjustBalances() {
        AdjustmentActor employeeActor = new AdjustmentActor(adminUser.getId(), null, "Employee", "EMPLOYEE");

        assertThrows(AccessDeniedException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(),
                        request("CREDIT", 1.0, "not allowed", 5.0), employeeActor));
        assertBalance(5.0, 0.0);
    }

    // 15-16: a stale preview or a duplicate submit never applies twice.
    @Test
    void duplicateSubmissionWithStalePreviewIsRejected() {
        LeaveBalanceAdjustmentRequest request = request("CREDIT", 3.0, "Duplicate submit", 5.0);

        adjustmentService.apply(org.getId(), balance.getId(), request, adminActor());
        assertBalance(8.0, 3.0);

        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(), request, adminActor()));
        assertTrue(exception.getMessage().contains("changed by another action"));

        assertBalance(8.0, 3.0);
        assertEquals(1, adjustmentRepository.findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(
                balance.getId()).size());
    }

    @Test
    void concurrentDuplicateAdjustmentsApplyExactlyOnce() throws Exception {
        Long balanceId = balance.getId();
        LeaveBalanceAdjustmentRequest request = request("CREDIT", 3.0, "Concurrent submit", 5.0);

        TestTransaction.flagForCommit();
        TestTransaction.end();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(() -> applyAfterStart(ready, start, balanceId, request));
            Future<String> second = executor.submit(() -> applyAfterStart(ready, start, balanceId, request));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            List<String> outcomes = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(1L, outcomes.stream().filter("APPLIED"::equals).count());
            assertEquals(1L, outcomes.stream().filter("STALE"::equals).count());
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        TestTransaction.start();
        EmployeeLeaveBalance concurrentBalance = balanceRepository.findById(balanceId).orElseThrow();
        assertEquals(8.0, concurrentBalance.getClosingBalance(), 0.0001);
        assertEquals(3.0, concurrentBalance.getAdjusted(), 0.0001);
        assertEquals(1, adjustmentRepository.findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(balanceId).size());
    }

    // 18-19: history before/after values and input validation.
    @Test
    void historyRecordsBeforeAfterAndFiltersByScope() {
        apply("CREDIT", 3.0, 5.0);
        apply("DEBIT", 2.0, 8.0);

        List<LeaveBalanceAdjustmentDTO> all = adjustmentService.history(org.getId(), null, null, null);
        assertEquals(2, all.size());

        List<LeaveBalanceAdjustmentDTO> filtered = adjustmentService.history(
                org.getId(), employee.getId(), casual.getId(), leaveYear);
        assertEquals(2, filtered.size());
        assertEquals("HR Admin", filtered.get(0).getPerformedByName());
        assertEquals(8.0, filtered.get(0).getPreviousClosingBalance(), 0.0001);
        assertEquals(6.0, filtered.get(0).getNewClosingBalance(), 0.0001);
        assertEquals(-2.0, filtered.get(0).getEffectiveDelta(), 0.0001);
        assertEquals("DEBIT", filtered.get(0).getOperation());
        assertNotNull(filtered.get(0).getPerformedAt());

        assertEquals(0, adjustmentService.history(org.getId(), otherEmployee.getId(), null, null).size());
    }

    @Test
    void invalidAmountsAndMissingReasonsAreRejected() {
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.preview(org.getId(), balance.getId(),
                        request("CREDIT", 0.0, null, null)));
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.preview(org.getId(), balance.getId(),
                        request("DEBIT", -1.0, null, null)));
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.preview(org.getId(), balance.getId(),
                        request("CREDIT", Double.NaN, null, null)));
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(),
                        request("CREDIT", 1.0, "   ", 5.0), adminActor()));
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(),
                        request("SET_BALANCE", 5.0, "No change", 5.0), adminActor()));
        assertThrows(InvalidOperationException.class,
                () -> adjustmentService.apply(org.getId(), balance.getId(),
                        request("SURPLUS", 1.0, "bad op", 5.0), adminActor()));

        assertBalance(5.0, 0.0);
    }

    @Test
    void balanceApiReflectsTheAdjustmentImmediately() {
        apply("CREDIT", 3.0, 5.0);

        EmployeeLeaveBalance apiBalance = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(8.0, apiBalance.getClosingBalance(), 0.0001);
        assertEquals(3.0, apiBalance.getAdjusted(), 0.0001);

        var employeeApi = leaveService.getEmployeeAllBalances(employee.getId(), leaveYear).stream()
                .filter(item -> casual.getId().equals(item.getLeaveTypeId()))
                .findFirst()
                .orElseThrow();
        assertEquals(8.0, employeeApi.getClosingBalance(), 0.0001);
        assertEquals(3.0, employeeApi.getAdjusted(), 0.0001);

        var orgApi = leaveService.getOrgEmployeeLeaveBalances(org.getId(), leaveYear).stream()
                .filter(item -> casual.getId().equals(item.getLeaveTypeId()))
                .findFirst()
                .orElseThrow();
        assertEquals(8.0, orgApi.getClosingBalance(), 0.0001);
        assertEquals(3.0, orgApi.getAdjusted(), 0.0001);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void apply(String operation, double amount, double expectedClosing) {
        adjustmentService.apply(org.getId(), balance.getId(),
                request(operation, amount, operation + " adjustment", expectedClosing), adminActor());
    }

    private void setTarget(double target) {
        adjustmentService.apply(org.getId(), balance.getId(),
                request("SET_BALANCE", target, "Set balance to " + target, currentClosing()), adminActor());
    }

    private double currentClosing() {
        return balanceRepository.findById(balance.getId()).orElseThrow().getClosingBalance();
    }

    private void setRawBalance(double opening, double accrued, double carriedForward, double encashed,
            double availed, double closing, double adjusted) {
        EmployeeLeaveBalance row = balanceRepository.findById(balance.getId()).orElseThrow();
        row.setOpeningBalance(opening);
        row.setAccrued(accrued);
        row.setCarriedForward(carriedForward);
        row.setEncashed(encashed);
        row.setAvailed(availed);
        row.setClosingBalance(closing);
        row.setAdjusted(adjusted);
        balanceRepository.saveAndFlush(row);
    }

    private void assertBalance(double expectedClosing, double expectedAdjusted) {
        EmployeeLeaveBalance row = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(expectedClosing, row.getClosingBalance(), 0.0001);
        assertEquals(expectedAdjusted, row.getAdjusted(), 0.0001);
        double invariant = nz(row.getOpeningBalance()) + nz(row.getAccrued()) + nz(row.getCarriedForward())
                + nz(row.getAdjusted()) - nz(row.getEncashed()) - nz(row.getAvailed());
        assertEquals(invariant, row.getClosingBalance(), 0.0001);
    }

    private LeaveBalanceAdjustmentRequest request(String operation, Double amount, String reason,
            Double expectedClosing) {
        return LeaveBalanceAdjustmentRequest.builder()
                .operation(operation)
                .amount(amount)
                .reason(reason)
                .expectedClosingBalance(expectedClosing)
                .build();
    }

    private AdjustmentActor adminActor() {
        return new AdjustmentActor(adminUser.getId(), null, "HR Admin", "ORG_ADMIN");
    }

    private String applyAfterStart(CountDownLatch ready, CountDownLatch start, Long balanceId,
            LeaveBalanceAdjustmentRequest request) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent adjustment");
        }
        try {
            adjustmentService.apply(org.getId(), balanceId, request,
                    new AdjustmentActor(adminUser.getId(), null, "HR Admin", "ORG_ADMIN"));
            return "APPLIED";
        } catch (InvalidOperationException exception) {
            return "STALE";
        }
    }

    private void createOrgAdmin() {
        OrganisationAdmin admin = organisationAdminRepository.saveAndFlush(OrganisationAdmin.builder()
                .organisation(org)
                .email("orgadmin.adjustment." + employee.getEmployeeCode() + "@example.test")
                .fullName("Adjustment Org Admin")
                .build());
        org.setOrgAdmin(admin);
        organisationRepository.saveAndFlush(org);
    }

    private Leave pendingLeave(LocalDate date, double days) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .startDate(date)
                .endDate(date)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(days)
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear(leaveYear)
                .build());
    }

    private Organisation org(String name) {
        return Organisation.builder()
                .name(name + " " + java.util.UUID.randomUUID())
                .timeZone("UTC")
                .isActive(true)
                .build();
    }

    private Employee employee(Organisation organisation, String prefix) {
        String testId = java.util.UUID.randomUUID().toString();
        return Employee.builder()
                .organisation(organisation)
                .employeeCode("E-" + prefix + "-" + testId)
                .firstName("Adjustment")
                .lastName("Employee")
                .email("adjustment." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build();
    }

    private LeaveType leaveType(Organisation organisation, String name) {
        return LeaveType.builder()
                .organisation(organisation)
                .name(name)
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

    private EmployeeLeaveBalance balance(Employee employee, LeaveType type, double opening, double closing) {
        return EmployeeLeaveBalance.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .leaveType(type)
                .leaveYear(leaveYear)
                .openingBalance(opening)
                .accrued(0.0)
                .availed(0.0)
                .carriedForward(0.0)
                .adjusted(0.0)
                .encashed(0.0)
                .closingBalance(closing)
                .build();
    }

    private double nz(Double value) {
        return value == null ? 0.0 : value;
    }
}
