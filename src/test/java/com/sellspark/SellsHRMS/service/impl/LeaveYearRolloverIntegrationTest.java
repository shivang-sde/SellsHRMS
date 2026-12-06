package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.transaction.TestTransaction;

import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearOptionDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverPlanDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverResultDTO;
import com.sellspark.SellsHRMS.dto.leave.rollover.LeaveYearRolloverRowDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.LeaveBalanceAdjustment;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveBalanceAdjustmentRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveYearRolloverService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leaveyearrollovertest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LeaveYearRolloverServiceImpl.class,
        LeaveBalanceGuard.class,
        AesEncryptionUtil.class,
        LeaveYearRolloverIntegrationTest.TestClockConfig.class
})
class LeaveYearRolloverIntegrationTest {

    /** Clock pinned so "current" is the 2026-27 leave year for an April start. */
    private static final Instant NOW = Instant.parse("2026-11-27T12:00:00Z");

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private LeaveYearRolloverService rolloverService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private OrganisationPolicyRepository organisationPolicyRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private LeaveTypeRepository leaveTypeRepository;
    @Autowired
    private EmployeeLeaveBalanceRepository balanceRepository;
    @Autowired
    private LeaveBalanceAdjustmentRepository adjustmentRepository;

    private Organisation org;
    private String currentYear;
    private String nextYear;
    private String previousYear;

    @BeforeEach
    void setUp() {
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Rollover Org " + java.util.UUID.randomUUID())
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .carryForwardEnabled(true)
                .build());

        currentYear = "LY2026-27";
        nextYear = "LY2027-28";
        previousYear = "LY2025-26";
    }

    // 1. Normal next-year initialization.
    @Test
    void nextYearInitializationCreatesOnlyMissingRows() {
        Employee employee = saveEmployee("ROLL-1", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> {
        });

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);

        assertEquals(1, plan.getRows().size());
        LeaveYearRolloverRowDTO row = plan.getRows().get(0);
        assertEquals(LeaveYearRolloverRowDTO.Status.READY, row.getStatus());
        assertEquals(12.0, row.getOpeningBalance(), 0.0001);
        assertEquals(0.0, row.getCarryForwardAmount(), 0.0001);
        assertEquals(12.0, row.getProjectedClosingBalance(), 0.0001);
        assertEquals(1, plan.getSummary().getEligibleRows());

        LeaveYearRolloverResultDTO result = prepare(nextYear);

        assertEquals(1, result.getCreatedRows());
        EmployeeLeaveBalance balance = balanceFor(employee, type, nextYear);
        assertEquals(12.0, balance.getOpeningBalance(), 0.0001);
        assertEquals(0.0, balance.getCarriedForward(), 0.0001);
        assertEquals(0.0, balance.getAccrued(), 0.0001);
        assertEquals(0.0, balance.getAdjusted(), 0.0001);
        assertEquals(0.0, balance.getAvailed(), 0.0001);
        assertEquals(0.0, balance.getEncashed(), 0.0001);
        assertEquals(12.0, balance.getClosingBalance(), 0.0001);
        assertInvariant(balance);
    }

    // 2. Previous year positive closing balance is carried forward within the limit.
    @Test
    void previousYearPositiveClosingBalanceIsCarriedForward() {
        Employee employee = saveEmployee("ROLL-2", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(5));
        saveBalance(employee, type, currentYear, 12.0, 0.0, 0.0, 0.0, 0.0, 0.0, 12.0);
        // Consumed 6 days, so the persisted closing balance is 6.
        EmployeeLeaveBalance previous = balanceFor(employee, type, currentYear);
        previous.setAvailed(6.0);
        previous.setClosingBalance(6.0);
        balanceRepository.saveAndFlush(previous);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);
        assertEquals(6.0, row.getPreviousClosingBalance(), 0.0001);
        assertEquals(5.0, row.getCarryForwardAmount(), 0.0001);
        assertEquals(17.0, row.getProjectedClosingBalance(), 0.0001);

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(5.0, created.getCarriedForward(), 0.0001);
        assertEquals(12.0, created.getOpeningBalance(), 0.0001);
        assertEquals(17.0, created.getClosingBalance(), 0.0001);
        assertInvariant(created);
    }

    // 3. Carry-forward disabled on the leave type.
    @Test
    void carryForwardDisabledOnLeaveTypeProducesZero() {
        Employee employee = saveEmployee("ROLL-3", builder -> {
        });
        LeaveType type = saveLeaveType("Casual", builder -> builder
                .carryForwardAllowed(false)
                .carryForwardLimit(10));
        saveBalance(employee, type, currentYear, 9.0, 0.0, 0.0, 0.0, 0.0, 0.0, 9.0);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);

        assertEquals(0.0, row.getCarryForwardAmount(), 0.0001);
        assertTrue(row.getCarryForwardReason().contains("not allowed"));

        prepare(nextYear);

        assertEquals(0.0, balanceFor(employee, type, nextYear).getCarriedForward(), 0.0001);
    }

    // 4. Carry-forward disabled by organisation policy.
    @Test
    void carryForwardDisabledByOrganisationPolicyProducesZero() {
        OrganisationPolicy policy = organisationPolicyRepository.findByOrganisation(org).orElseThrow();
        policy.setCarryForwardEnabled(false);
        organisationPolicyRepository.saveAndFlush(policy);

        Employee employee = saveEmployee("ROLL-4", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));
        saveBalance(employee, type, currentYear, 8.0, 0.0, 0.0, 0.0, 0.0, 0.0, 8.0);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);

        assertEquals(0.0, row.getCarryForwardAmount(), 0.0001);
        assertTrue(row.getCarryForwardReason().contains("organisation policy"));
    }

    // 5. Carry-forward limit applied.
    @Test
    void carryForwardIsCappedByTheConfiguredLimit() {
        Employee employee = saveEmployee("ROLL-5", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(4));
        saveBalance(employee, type, currentYear, 10.0, 0.0, 0.0, 0.0, 0.0, 0.0, 10.0);

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(4.0, created.getCarriedForward(), 0.0001);
        assertEquals(16.0, created.getClosingBalance(), 0.0001);
    }

    // 6. Previous year negative closing balance is never carried forward.
    @Test
    void negativePreviousClosingBalanceIsNotCarriedForward() {
        Employee employee = saveEmployee("ROLL-6", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));
        // Legitimately negative row: 9 opening days less 11 encashed days.
        saveBalance(employee, type, currentYear, 9.0, 0.0, 0.0, 0.0, 11.0, 0.0, -2.0);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);

        assertEquals(0.0, row.getCarryForwardAmount(), 0.0001);
        assertTrue(row.getCarryForwardReason().contains("not positive"));

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(0.0, created.getCarriedForward(), 0.0001);
        assertEquals(12.0, created.getClosingBalance(), 0.0001);
    }

    // 7. Previous year balance containing adjustments.
    @Test
    void previousYearAdjustmentsAreReflectedOnlyThroughClosingBalance() {
        Employee employee = saveEmployee("ROLL-7", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));
        saveBalance(employee, type, currentYear, 5.0, 0.0, 0.0, 3.0, 0.0, 0.0, 8.0);

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(8.0, created.getCarriedForward(), 0.0001);
        assertEquals(0.0, created.getAdjusted(), 0.0001);
        assertEquals(20.0, created.getClosingBalance(), 0.0001);
        assertInvariant(created);

        // The previous year row is untouched.
        EmployeeLeaveBalance previous = balanceFor(employee, type, currentYear);
        assertEquals(3.0, previous.getAdjusted(), 0.0001);
        assertEquals(8.0, previous.getClosingBalance(), 0.0001);
    }

    // 8. Previous year balance containing accrued and availed leave.
    @Test
    void previousYearAccruedAndAvailedAreNotTransferredSeparately() {
        Employee employee = saveEmployee("ROLL-8", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(20)
                .accrualMethod(LeaveType.AccrualMethod.ANNUAL)
                .annualLimit(12));
        // opening 12 + accrued 3 - availed 4 = 11
        saveBalance(employee, type, currentYear, 12.0, 3.0, 0.0, 0.0, 0.0, 4.0, 11.0);

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(11.0, created.getCarriedForward(), 0.0001);
        assertEquals(0.0, created.getAccrued(), 0.0001);
        assertEquals(0.0, created.getAvailed(), 0.0001);
        assertEquals(12.0, created.getOpeningBalance(), 0.0001);
        assertEquals(23.0, created.getClosingBalance(), 0.0001);
    }

    // 9. No previous-year balance: nothing is invented.
    @Test
    void missingPreviousYearBalanceCreatesNoCarryForward() {
        Employee employee = saveEmployee("ROLL-9", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);

        assertEquals(0.0, row.getCarryForwardAmount(), 0.0001);
        assertTrue(row.getCarryForwardReason().contains("No previous-year balance"));
        assertEquals(12.0, row.getOpeningBalance(), 0.0001);
    }

    // 10. Monthly accrual leave type is not pre-credited.
    @Test
    void monthlyAccrualLeaveTypeIsNotPreCredited() {
        Employee employee = saveEmployee("ROLL-10", builder -> {
        });
        LeaveType type = saveLeaveType("Flexi", builder -> builder
                .accrualMethod(LeaveType.AccrualMethod.MONTHLY)
                .accrualRate(1.5)
                .annualLimit(18)
                .carryForwardAllowed(true)
                .carryForwardLimit(2));
        saveBalance(employee, type, currentYear, 0.0, 2.0, 0.0, 0.0, 0.0, 0.0, 2.0);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);

        assertEquals(0.0, row.getOpeningBalance(), 0.0001);
        assertEquals(18.0, row.getExpectedAccrual(), 0.0001);
        assertEquals(2.0, row.getCarryForwardAmount(), 0.0001);
        assertEquals(2.0, row.getProjectedClosingBalance(), 0.0001);

        prepare(nextYear);

        EmployeeLeaveBalance created = balanceFor(employee, type, nextYear);
        assertEquals(0.0, created.getOpeningBalance(), 0.0001);
        assertEquals(0.0, created.getAccrued(), 0.0001);
        assertEquals(2.0, created.getCarriedForward(), 0.0001);
        assertEquals(2.0, created.getClosingBalance(), 0.0001);
        assertInvariant(created);
    }

    // 11. Inactive employee is skipped with a reason.
    @Test
    void inactiveEmployeeIsSkipped() {
        Employee employee = saveEmployee("ROLL-11", builder -> builder
                .status(Employee.EmployeeStatus.INACTIVE));
        LeaveType type = saveLeaveType("Earned", builder -> {
        });

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);

        assertTrue(plan.getRows().isEmpty());
        assertEquals(1, plan.getSkippedEmployees().size());
        assertEquals(1, plan.getSummary().getSkippedEmployees());
        assertTrue(plan.getSkippedEmployees().get(0).getReason().contains("not active"));

        LeaveYearRolloverResultDTO result = prepare(nextYear);
        assertEquals(0, result.getCreatedRows());
        assertEquals(1, result.getSkippedEmployees());
        assertTrue(balanceRepository.findByEmployeeAndLeaveYear(employee, nextYear).isEmpty());
        assertNotNull(type);
    }

    // 12. Inactive leave type is skipped with a warning.
    @Test
    void inactiveLeaveTypeIsSkipped() {
        Employee employee = saveEmployee("ROLL-12", builder -> {
        });
        saveLeaveType("Legacy", builder -> builder.isActive(false));

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);

        assertTrue(plan.getRows().isEmpty());
        assertEquals(1, plan.getSummary().getSkippedLeaveTypes());
        assertTrue(plan.getLeaveTypeWarnings().get(0).contains("inactive"));

        prepare(nextYear);
        assertTrue(balanceRepository.findByEmployeeAndLeaveYear(employee, nextYear).isEmpty());
    }

    // 13. No employment type is excluded, so every employee's leave stays approvable.
    @Test
    void everyEmploymentTypeReceivesBalances() {
        Employee consultant = saveEmployee("ROLL-13", builder -> builder
                .employmentType(Employee.EmploymentType.CONSULTANT));
        saveLeaveType("Earned", builder -> {
        });

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);

        assertEquals(1, plan.getRows().size());
        assertEquals(LeaveYearRolloverRowDTO.Status.READY, plan.getRows().get(0).getStatus());
        assertEquals(0, plan.getSummary().getSkippedEmployees());

        prepare(nextYear);
        assertEquals(1, balanceRepository.findByEmployeeAndLeaveYear(consultant, nextYear).size());
    }

    // 14. Probation eligibility.
    @Test
    void probationRestrictedLeaveTypeIsSkippedButAvailableOneIsPrepared() {
        Employee probationer = saveEmployee("ROLL-14", builder -> builder
                .serviceStage(Employee.ServiceStage.PROBATION)
                .probationEndDate(LocalDate.of(2027, 10, 31)));
        LeaveType restricted = saveLeaveType("Earned", builder -> builder
                .availableDuringProbation(false));
        LeaveType allowed = saveLeaveType("Sick", builder -> builder
                .availableDuringProbation(true));

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);

        LeaveYearRolloverRowDTO restrictedRow = plan.getRows().stream()
                .filter(row -> restricted.getId().equals(row.getLeaveTypeId()))
                .findFirst().orElseThrow();
        LeaveYearRolloverRowDTO allowedRow = plan.getRows().stream()
                .filter(row -> allowed.getId().equals(row.getLeaveTypeId()))
                .findFirst().orElseThrow();
        assertEquals(LeaveYearRolloverRowDTO.Status.SKIPPED, restrictedRow.getStatus());
        assertTrue(restrictedRow.getReason().contains("probation"));
        assertEquals(LeaveYearRolloverRowDTO.Status.READY, allowedRow.getStatus());

        prepare(nextYear);

        assertTrue(balanceRepository
                .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(probationer.getId(), restricted.getId(), nextYear)
                .isEmpty());
        assertTrue(balanceRepository
                .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(probationer.getId(), allowed.getId(), nextYear)
                .isPresent());
    }

    // 15. Employee joining after the next year was prepared receives a row through the lifecycle hook.
    @Test
    void employeeJoiningAfterPreparationGetsABalanceThroughLifecycleHook() {
        saveLeaveType("Earned", builder -> {
        });
        prepare(nextYear);

        Employee joiner = saveEmployee("ROLL-15", builder -> builder
                .dateOfJoining(LocalDate.of(2027, 6, 15)));

        int created = rolloverService.initializeEmployee(org.getId(), joiner.getId(), nextYear);

        assertEquals(1, created);
        EmployeeLeaveBalance balance = balanceRepository
                .findByEmployeeAndLeaveYear(joiner, nextYear).get(0);
        // 10 of 12 months remain in the leave year from a mid-June joining.
        assertEquals(10.0, balance.getOpeningBalance(), 0.0001);
        assertEquals(10.0, balance.getClosingBalance(), 0.0001);

        // Running it again creates nothing and keeps a single row.
        assertEquals(0, rolloverService.initializeEmployee(org.getId(), joiner.getId(), nextYear));
        assertEquals(1, balanceRepository.findByEmployeeAndLeaveYear(joiner, nextYear).size());
    }

    // 16. Repeated preparation is idempotent.
    @Test
    void repeatedPreparationCreatesNothingNew() {
        saveEmployee("ROLL-16", builder -> {
        });
        saveLeaveType("Earned", builder -> {
        });

        LeaveYearRolloverResultDTO first = prepare(nextYear);
        LeaveYearRolloverResultDTO second = prepare(nextYear);

        assertEquals(1, first.getCreatedRows());
        assertEquals(0, second.getCreatedRows());
        assertEquals(1, second.getAlreadyInitializedRows());
        assertEquals(1, balanceRepository.findByOrganisationIdAndLeaveYear(org.getId(), nextYear).size());
    }

    // 17. Existing next-year balance is preserved exactly.
    @Test
    void existingNextYearBalanceIsNeverOverwritten() {
        Employee employee = saveEmployee("ROLL-17", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));
        saveBalance(employee, type, nextYear, 3.0, 1.0, 4.0, -2.0, 0.0, 1.0, 5.0);

        LeaveYearRolloverRowDTO row = planRow(nextYear, employee, type);
        assertEquals(LeaveYearRolloverRowDTO.Status.ALREADY_INITIALIZED, row.getStatus());
        assertEquals(5.0, row.getProjectedClosingBalance(), 0.0001);

        LeaveYearRolloverResultDTO result = prepare(nextYear);
        assertEquals(0, result.getCreatedRows());
        assertEquals(1, result.getAlreadyInitializedRows());

        EmployeeLeaveBalance untouched = balanceFor(employee, type, nextYear);
        assertEquals(3.0, untouched.getOpeningBalance(), 0.0001);
        assertEquals(1.0, untouched.getAccrued(), 0.0001);
        assertEquals(4.0, untouched.getCarriedForward(), 0.0001);
        assertEquals(-2.0, untouched.getAdjusted(), 0.0001);
        assertEquals(1.0, untouched.getAvailed(), 0.0001);
        assertEquals(5.0, untouched.getClosingBalance(), 0.0001);
    }

    // 18. Existing adjustment history and previous-year rows survive preparation.
    @Test
    void preparationPreservesPreviousYearRowsAndAdjustmentHistory() {
        Employee employee = saveEmployee("ROLL-18", builder -> {
        });
        LeaveType type = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(10));
        saveBalance(employee, type, currentYear, 12.0, 0.0, 0.0, -2.0, 0.0, 0.0, 10.0);
        EmployeeLeaveBalance previous = balanceFor(employee, type, currentYear);

        LeaveBalanceAdjustment audit = adjustmentRepository.saveAndFlush(LeaveBalanceAdjustment.builder()
                .organisationId(org.getId())
                .employeeId(employee.getId())
                .employeeLeaveBalanceId(previous.getId())
                .leaveTypeId(type.getId())
                .leaveYear(currentYear)
                .operation(LeaveBalanceAdjustment.Operation.SET_BALANCE)
                .requestedAmount(10.0)
                .effectiveDelta(-2.0)
                .previousClosingBalance(12.0)
                .newClosingBalance(10.0)
                .reason("Policy correction")
                .performedByName("HR Admin")
                .performedAt(LocalDateTime.of(2026, 6, 1, 9, 0))
                .build());

        prepare(nextYear);

        assertEquals(1, adjustmentRepository.findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(
                previous.getId()).size());
        assertEquals("Policy correction",
                adjustmentRepository.findById(audit.getId()).orElseThrow().getReason());
        EmployeeLeaveBalance previousAfter = balanceRepository.findById(previous.getId()).orElseThrow();
        assertEquals(12.0, previousAfter.getOpeningBalance(), 0.0001);
        assertEquals(-2.0, previousAfter.getAdjusted(), 0.0001);
        assertEquals(10.0, previousAfter.getClosingBalance(), 0.0001);
        assertEquals(10.0, balanceFor(employee, type, nextYear).getCarriedForward(), 0.0001);
    }

    // 19. Concurrent preparation requests create the rows exactly once.
    @Test
    void concurrentPreparationCreatesRowsExactlyOnce() throws Exception {
        saveEmployee("ROLL-19", builder -> {
        });
        saveLeaveType("Earned", builder -> {
        });

        TestTransaction.flagForCommit();
        TestTransaction.end();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Long> first = executor.submit(() -> prepareAfterStart(ready, start));
            Future<Long> second = executor.submit(() -> prepareAfterStart(ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            long total = first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS);
            assertEquals(1L, total);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        TestTransaction.start();
        assertEquals(1, balanceRepository.findByOrganisationIdAndLeaveYear(org.getId(), nextYear).size());
    }

    // 20. Organisation isolation.
    @Test
    void preparationIsScopedToTheRequestedOrganisation() {
        Organisation other = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Other Rollover Org " + java.util.UUID.randomUUID())
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(other)
                .leaveYearStartMonth(4)
                .carryForwardEnabled(true)
                .build());
        Employee otherEmployee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(other)
                .employeeCode("OTH-1-" + java.util.UUID.randomUUID())
                .firstName("Other")
                .lastName("Employee")
                .email("other." + java.util.UUID.randomUUID() + "@example.test")
                .gender(Employee.Gender.FEMALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1))
                .build());
        leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .organisation(other)
                .name("Other Earned")
                .annualLimit(10)
                .accrualRate(0.0)
                .accrualMethod(LeaveType.AccrualMethod.PRO_RATA)
                .carryForwardAllowed(false)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .availableDuringProbation(true)
                .isActive(true)
                .build());

        saveEmployee("ROLL-20", builder -> {
        });
        saveLeaveType("Earned", builder -> {
        });

        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), nextYear);
        assertEquals(1, plan.getSummary().getTotalEmployees());

        prepare(nextYear);

        assertEquals(1, balanceRepository.findByOrganisationIdAndLeaveYear(org.getId(), nextYear).size());
        assertTrue(balanceRepository.findByEmployeeAndLeaveYear(otherEmployee, nextYear).isEmpty());
    }

    // 21. Only the current and next leave year can be prepared.
    @Test
    void onlyCurrentAndUpcomingLeaveYearsCanBePrepared() {
        saveLeaveType("Earned", builder -> {
        });

        List<LeaveYearOptionDTO> years = rolloverService.availableYears(org.getId());
        assertEquals(2, years.size());
        assertEquals(currentYear, years.get(0).getLeaveYear());
        assertEquals(nextYear, years.get(1).getLeaveYear());
        assertTrue(years.get(0).isCurrentYear());

        InvalidOperationException beyondNext = assertThrows(InvalidOperationException.class,
                () -> rolloverService.preview(org.getId(), "LY2028-29"));
        assertTrue(beyondNext.getMessage().contains("current leave year"));

        assertThrows(InvalidOperationException.class,
                () -> rolloverService.prepare(org.getId(), previousYear, adminActor()));
    }

    // 22. Role enforcement.
    @Test
    void employeeRoleCannotPrepareBalances() {
        saveLeaveType("Earned", builder -> {
        });

        assertThrows(AccessDeniedException.class, () -> rolloverService.prepare(org.getId(), nextYear,
                new AdjustmentActor(1L, null, "Employee", "EMPLOYEE")));
        assertThrows(AccessDeniedException.class,
                () -> rolloverService.prepare(org.getId(), nextYear, null));
    }

    // 23. Preview never mutates; the invariant holds for every created row.
    @Test
    void previewIsReadOnlyAndEveryCreatedRowKeepsTheInvariant() {
        Employee first = saveEmployee("ROLL-23A", builder -> {
        });
        Employee second = saveEmployee("ROLL-23B", builder -> {
        });
        LeaveType earned = saveLeaveType("Earned", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(30));
        LeaveType sick = saveLeaveType("Sick", builder -> builder
                .accrualMethod(LeaveType.AccrualMethod.MONTHLY)
                .accrualRate(1.0)
                .annualLimit(12));
        saveBalance(first, earned, currentYear, 12.0, 0.0, 0.0, 0.0, 0.0, 2.0, 10.0);

        rolloverService.preview(org.getId(), nextYear);
        rolloverService.preview(org.getId(), nextYear);
        assertTrue(balanceRepository.findByOrganisationIdAndLeaveYear(org.getId(), nextYear).isEmpty());

        prepare(nextYear);

        List<EmployeeLeaveBalance> created = balanceRepository
                .findByOrganisationIdAndLeaveYear(org.getId(), nextYear);
        assertEquals(4, created.size());
        created.forEach(this::assertInvariant);
        assertEquals(0, adjustmentRepository.count());
        assertNotNull(sick);
        assertNotNull(second);
    }

    // 24. A leave type added during an initialized year follows the rollover rules.
    @Test
    void newLeaveTypeAddedMidYearUsesRolloverRules() {
        Employee employee = saveEmployee("ROLL-24", builder -> {
        });
        LeaveType existingType = saveLeaveType("Earned", builder -> {
        });
        saveBalance(employee, existingType, currentYear, 12.0, 0.0, 4.0, 1.0, 0.0, 0.0, 17.0);

        LeaveType newType = saveLeaveType("New Annual", builder -> builder
                .carryForwardAllowed(true)
                .carryForwardLimit(5));
        saveBalance(employee, newType, previousYear, 20.0, 0.0, 0.0, 0.0, 0.0, 0.0, 20.0);

        int created = rolloverService.initializeLeaveType(org.getId(), newType.getId(), currentYear);

        assertEquals(1, created);
        EmployeeLeaveBalance balance = balanceFor(employee, newType, currentYear);
        assertEquals(12.0, balance.getOpeningBalance(), 0.0001);
        assertEquals(5.0, balance.getCarriedForward(), 0.0001);
        assertEquals(0.0, balance.getAccrued(), 0.0001);
        assertEquals(0.0, balance.getAdjusted(), 0.0001);
        assertEquals(17.0, balance.getClosingBalance(), 0.0001);
        assertInvariant(balance);

        // The pre-existing row for another type is untouched.
        EmployeeLeaveBalance untouched = balanceFor(employee, existingType, currentYear);
        assertEquals(12.0, untouched.getOpeningBalance(), 0.0001);
        assertEquals(4.0, untouched.getCarriedForward(), 0.0001);
        assertEquals(1.0, untouched.getAdjusted(), 0.0001);
        assertEquals(17.0, untouched.getClosingBalance(), 0.0001);

        // Re-running creates nothing: idempotent, no duplicate carry-forward.
        assertEquals(0, rolloverService.initializeLeaveType(org.getId(), newType.getId(), currentYear));
        assertEquals(5.0, balanceFor(employee, newType, currentYear).getCarriedForward(), 0.0001);
    }

    // 25. A monthly leave type added mid-year is not pre-credited and skips ineligible employees.
    @Test
    void newMonthlyLeaveTypeIsNotPreCreditedAndSkipsIneligibleEmployees() {
        Employee active = saveEmployee("ROLL-25A", builder -> {
        });
        saveEmployee("ROLL-25B", builder -> builder.status(Employee.EmployeeStatus.INACTIVE));

        LeaveType monthly = saveLeaveType("New Monthly", builder -> builder
                .accrualMethod(LeaveType.AccrualMethod.MONTHLY)
                .accrualRate(1.0)
                .annualLimit(12));

        assertEquals(1, rolloverService.initializeLeaveType(org.getId(), monthly.getId(), currentYear));

        EmployeeLeaveBalance balance = balanceFor(active, monthly, currentYear);
        assertEquals(0.0, balance.getOpeningBalance(), 0.0001);
        assertEquals(0.0, balance.getCarriedForward(), 0.0001);
        assertEquals(0.0, balance.getAccrued(), 0.0001);
        assertEquals(0.0, balance.getClosingBalance(), 0.0001);
        assertInvariant(balance);
        assertEquals(1, balanceRepository.findByOrganisationIdAndLeaveYear(org.getId(), currentYear).size());
    }

    // 26. An existing row for the new type (with its adjustments) is left exactly as it is.
    @Test
    void newLeaveTypeNeverOverwritesAnExistingRow() {
        Employee employee = saveEmployee("ROLL-26", builder -> {
        });
        LeaveType type = saveLeaveType("Adjusted", builder -> {
        });
        saveBalance(employee, type, currentYear, 12.0, 0.0, 0.0, -2.5, 1.0, 3.5, 5.0);
        long adjustmentsBefore = adjustmentRepository.count();

        assertEquals(0, rolloverService.initializeLeaveType(org.getId(), type.getId(), currentYear));

        EmployeeLeaveBalance balance = balanceFor(employee, type, currentYear);
        assertEquals(12.0, balance.getOpeningBalance(), 0.0001);
        assertEquals(-2.5, balance.getAdjusted(), 0.0001);
        assertEquals(1.0, balance.getEncashed(), 0.0001);
        assertEquals(3.5, balance.getAvailed(), 0.0001);
        assertEquals(5.0, balance.getClosingBalance(), 0.0001);
        assertEquals(adjustmentsBefore, adjustmentRepository.count());
    }

    // 27. Applicability rules are honoured for a newly added leave type.
    @Test
    void newLeaveTypeHonoursApplicabilityAndConfiguration() {
        Employee male = saveEmployee("ROLL-27", builder -> {
        });
        LeaveType femaleOnly = saveLeaveType("Maternity", builder -> builder
                .applicableGender(LeaveType.ApplicableGender.FEMALE));
        LeaveType misconfigured = saveLeaveType("Broken", builder -> builder
                .accrualMethod(LeaveType.AccrualMethod.MONTHLY)
                .accrualRate(0.0)
                .annualLimit(null));

        assertEquals(0, rolloverService.initializeLeaveType(org.getId(), femaleOnly.getId(), currentYear));
        assertEquals(0, rolloverService.initializeLeaveType(org.getId(), misconfigured.getId(), currentYear));
        assertTrue(balanceRepository.findByEmployeeAndLeaveYear(male, currentYear).isEmpty());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private LeaveYearRolloverResultDTO prepare(String leaveYear) {
        return rolloverService.prepare(org.getId(), leaveYear, adminActor());
    }

    private long prepareAfterStart(CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent preparation");
        }
        return rolloverService.prepare(org.getId(), nextYear, adminActor()).getCreatedRows();
    }

    private AdjustmentActor adminActor() {
        return new AdjustmentActor(1L, null, "HR Admin", "ORG_ADMIN");
    }

    private LeaveYearRolloverRowDTO planRow(String leaveYear, Employee employee, LeaveType type) {
        LeaveYearRolloverPlanDTO plan = rolloverService.preview(org.getId(), leaveYear);
        return plan.getRows().stream()
                .filter(row -> employee.getId().equals(row.getEmployeeId())
                        && type.getId().equals(row.getLeaveTypeId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No preview row for " + employee.getEmployeeCode()));
    }

    private EmployeeLeaveBalance balanceFor(Employee employee, LeaveType type, String leaveYear) {
        return balanceRepository
                .findByEmployeeIdAndLeaveTypeIdAndLeaveYear(employee.getId(), type.getId(), leaveYear)
                .orElseThrow(() -> new AssertionError("No balance row for " + employee.getEmployeeCode()
                        + " / " + type.getName() + " / " + leaveYear));
    }

    private void assertInvariant(EmployeeLeaveBalance balance) {
        double expected = nz(balance.getOpeningBalance()) + nz(balance.getAccrued())
                + nz(balance.getCarriedForward()) + nz(balance.getAdjusted())
                - nz(balance.getEncashed()) - nz(balance.getAvailed());
        assertEquals(expected, nz(balance.getClosingBalance()), 0.0001);
    }

    private double nz(Double value) {
        return value == null ? 0.0 : value;
    }

    private Employee saveEmployee(String code, Consumer<Employee.EmployeeBuilder> custom) {
        Employee.EmployeeBuilder builder = Employee.builder()
                .organisation(org)
                .employeeCode(code + "-" + java.util.UUID.randomUUID())
                .firstName("Rollover")
                .lastName("Employee")
                .email(code.toLowerCase() + "." + java.util.UUID.randomUUID() + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1));
        custom.accept(builder);
        return employeeRepository.saveAndFlush(builder.build());
    }

    private LeaveType saveLeaveType(String name, Consumer<LeaveType.LeaveTypeBuilder> custom) {
        LeaveType.LeaveTypeBuilder builder = LeaveType.builder()
                .organisation(org)
                .name(name + " " + java.util.UUID.randomUUID().toString().substring(0, 6))
                .annualLimit(12)
                .accrualRate(0.0)
                .accrualMethod(LeaveType.AccrualMethod.PRO_RATA)
                .carryForwardAllowed(false)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .allowHalfDay(true)
                .requiresApproval(true)
                .availableDuringProbation(true)
                .includeHolidaysInLeave(true)
                .isActive(true);
        custom.accept(builder);
        return leaveTypeRepository.saveAndFlush(builder.build());
    }

    private EmployeeLeaveBalance saveBalance(Employee employee, LeaveType type, String leaveYear,
            double opening, double accrued, double carriedForward, double adjusted,
            double encashed, double availed, double closing) {
        return balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .leaveType(type)
                .leaveYear(leaveYear)
                .openingBalance(opening)
                .accrued(accrued)
                .carriedForward(carriedForward)
                .adjusted(adjusted)
                .encashed(encashed)
                .availed(availed)
                .closingBalance(closing)
                .build());
    }
}
