package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualPreviewDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualPreviewRowDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO;
import com.sellspark.SellsHRMS.dto.leave.accrual.LeaveAccrualRunResultDTO.Outcome;
import com.sellspark.SellsHRMS.dto.leave.adjustment.AdjustmentActor;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance.BalanceStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualDetail;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.RunStatus;
import com.sellspark.SellsHRMS.entity.LeaveAccrualRun.TriggerSource;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.LeaveType.AccrualMethod;
import com.sellspark.SellsHRMS.entity.LeaveType.ApplicableGender;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveAccrualDetailRepository;
import com.sellspark.SellsHRMS.repository.LeaveAccrualRunRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.LeaveMonthlyAccrualService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leaveaccrualtest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LeaveMonthlyAccrualServiceImpl.class,
        LeaveBalanceGuard.class,
        AesEncryptionUtil.class,
        LeaveMonthlyAccrualIntegrationTest.TestClockConfig.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LeaveMonthlyAccrualIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-11-27T12:00:00Z");
    private static final String PERIOD = "2026-10";
    private static final String LEAVE_YEAR = "LY2026-27";

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        MutableClock mutableClock() {
            return new MutableClock(NOW, ZoneOffset.UTC);
        }
    }

    static final class MutableClock extends Clock {
        private volatile Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void setInstant(Instant next) {
            this.instant = next;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @Autowired
    private LeaveMonthlyAccrualService accrualService;
    @Autowired
    private MutableClock clock;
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
    private LeaveAccrualRunRepository runRepository;
    @Autowired
    private LeaveAccrualDetailRepository detailRepository;

    private Organisation org;

    @BeforeEach
    void setUp() {
        clock.setInstant(NOW);
        detailRepository.deleteAll();
        runRepository.deleteAll();
        balanceRepository.deleteAll();
        employeeRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        organisationPolicyRepository.deleteAll();
        organisationRepository.deleteAll();
        org = saveOrg("Accrual Org", "UTC");
    }

    @Test
    void previewIsReadOnlyProratesJoiningAndExcludesFullyCappedRows() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        Employee fullMonth = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        Employee midMonth = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2026, 10, 16)));
        Employee capped = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));

        saveBalance(fullMonth, monthly, LEAVE_YEAR, 2.0, 3.0, 1.0, 0.5, 0.0, 0.0, BalanceStatus.ACTIVE);
        saveBalance(midMonth, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        saveBalance(capped, monthly, LEAVE_YEAR, 18.0, 18.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);

        LeaveAccrualPreviewDTO preview = accrualService.preview(org.getId(), PERIOD);

        assertEquals(org.getId(), preview.getOrganisationId());
        assertEquals(org.getName(), preview.getOrganisationName());
        assertEquals(LEAVE_YEAR, preview.getLeaveYear());
        assertEquals(PERIOD, preview.getPeriod());
        assertEquals(LocalDate.of(2026, 10, 1), preview.getPeriodStart());
        assertEquals(LocalDate.of(2026, 10, 31), preview.getPeriodEnd());
        assertEquals(2, preview.getEligibleRowCount());
        assertEquals(2, preview.getEligibleEmployeeCount());
        assertEquals(1, preview.getEligibleLeaveTypeCount());
        assertEquals(new BigDecimal("2.27"), preview.getTotalProposedCredit());
        assertEquals("2.3", preview.getTotalProposedCreditDisplay());

        LeaveAccrualPreviewRowDTO fullRow = preview.getRows().stream()
                .filter(r -> r.getEmployeeId().equals(fullMonth.getId())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("3.00"), fullRow.getExistingAccrued());
        assertEquals(new BigDecimal("18.00"), fullRow.getAnnualCap());
        assertEquals(new BigDecimal("15.00"), fullRow.getRemainingEntitlement());
        assertEquals(new BigDecimal("1.50"), fullRow.getExpectedCredit());
        assertEquals(new BigDecimal("4.50"), fullRow.getProjectedAccrued());
        assertEquals("1.5", fullRow.getExpectedCreditDisplay());
        assertEquals(31L, fullRow.getEligibleDays());
        assertEquals(31L, fullRow.getTotalDays());

        LeaveAccrualPreviewRowDTO midRow = preview.getRows().stream()
                .filter(r -> r.getEmployeeId().equals(midMonth.getId())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("0.77"), midRow.getExpectedCredit());
        assertEquals("0.8", midRow.getExpectedCreditDisplay());
        assertEquals(new BigDecimal("0.77"), midRow.getProjectedAccrued());
        assertEquals(16L, midRow.getEligibleDays());
        assertEquals(31L, midRow.getTotalDays());
        assertTrue(midRow.getCalculationBasis().contains("eligibleDays=16"));
        assertTrue(midRow.getCalculationBasis().contains("totalDays=31"));
        assertTrue(midRow.getCalculationBasis().contains("gross=0.77"));

        assertEquals(0, runRepository.count());
        assertEquals(0, detailRepository.count());
        assertEquals(3.0, balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(fullMonth, monthly, LEAVE_YEAR)
                .orElseThrow().getAccrued(), 0.0001);

        assertThrows(InvalidOperationException.class, () -> accrualService.preview(org.getId(), "2026-11"));
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(org.getId(), "2026-09"));
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(org.getId(), "2026-13"));
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(org.getId(), "bad"));
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(org.getId(), null));
    }

    @Test
    void manualRunCreditsOnlyEligibleActiveMonthlyRowsAndWritesAudit() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        LeaveType noneType = saveLeaveType(org, "None Type", AccrualMethod.NONE, 1.5, 18, b -> {
        });
        LeaveType annualType = saveLeaveType(org, "Annual Type", AccrualMethod.PRO_RATA, 0.0, 18, b -> {
        });
        LeaveType inactiveType = saveLeaveType(org, "Inactive Monthly", AccrualMethod.MONTHLY, 1.5, 18,
                b -> b.setIsActive(false));
        LeaveType femaleOnly = saveMonthlyType(org, 1.5, 18,
                b -> b.setApplicableGender(ApplicableGender.FEMALE));
        LeaveType probationRestricted = saveMonthlyType(org, 1.5, 18,
                b -> b.setAvailableDuringProbation(false));

        Employee eligible = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        Employee probationAllowed = saveEmployee(org, e -> {
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
            e.setServiceStage(Employee.ServiceStage.PROBATION);
            e.setProbationEndDate(LocalDate.of(2026, 10, 31));
        });
        Employee probationBlocked = saveEmployee(org, e -> {
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
            e.setServiceStage(Employee.ServiceStage.PROBATION);
            e.setProbationEndDate(LocalDate.of(2026, 10, 31));
        });
        Employee femaleMismatch = saveEmployee(org, e -> {
            e.setGender(Employee.Gender.MALE);
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
        });
        Employee joinedLate = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2026, 11, 5)));
        Employee exited = saveEmployee(org, e -> {
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
            e.setDateOfExit(LocalDate.of(2026, 9, 30));
        });
        Employee inactive = saveEmployee(org, e -> {
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
            e.setStatus(Employee.EmployeeStatus.INACTIVE);
        });
        Employee deleted = saveEmployee(org, e -> {
            e.setDateOfJoining(LocalDate.of(2020, 1, 1));
            e.setDeleted(true);
        });
        Employee locked = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        Employee archived = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));

        EmployeeLeaveBalance eligibleBalance = saveBalance(eligible, monthly, LEAVE_YEAR, 2.0, 1.0, 1.0,
                -0.5, 0.0, 0.5, BalanceStatus.ACTIVE);
        saveBalance(probationAllowed, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance noneBalance = saveBalance(eligible, noneType, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance annualBalance = saveBalance(eligible, annualType, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance inactiveTypeBalance = saveBalance(eligible, inactiveType, LEAVE_YEAR, 0.0, 0.0,
                0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance femaleBalance = saveBalance(femaleMismatch, femaleOnly, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance probationBlockedBalance = saveBalance(probationBlocked, probationRestricted,
                LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance joinedLateBalance = saveBalance(joinedLate, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance exitedBalance = saveBalance(exited, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance inactiveEmployeeBalance = saveBalance(inactive, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance deletedEmployeeBalance = saveBalance(deleted, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);
        saveBalance(locked, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.LOCKED);
        saveBalance(archived, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ARCHIVED);
        EmployeeLeaveBalance wrongYearBalance = saveBalance(eligible, monthly, "LY2025-26", 0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, BalanceStatus.ACTIVE);

        LeaveAccrualRunResultDTO result = accrualService.executeManual(org.getId(), PERIOD, adminActor());

        assertEquals(Outcome.COMPLETED, result.getOutcome());
        assertEquals(RunStatus.COMPLETED, result.getStatus());
        assertEquals(TriggerSource.MANUAL, result.getTriggerSource());
        assertEquals(2, result.getEligibleRowCount());
        assertEquals(2, result.getCreditedRowCount());
        assertEquals(new BigDecimal("3.00"), result.getTotalCredited());
        assertEquals("3.0", result.getTotalCreditedDisplay());
        assertEquals(1L, result.getInitiatedByUserId());
        assertEquals("HR Admin", result.getInitiatedByName());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());

        EmployeeLeaveBalance updated = balanceRepository.findById(eligibleBalance.getId()).orElseThrow();
        assertEquals(2.5, updated.getAccrued(), 0.0001);
        assertEquals(4.5, updated.getClosingBalance(), 0.0001);
        assertEquals(2.0, updated.getOpeningBalance(), 0.0001);
        assertEquals(1.0, updated.getCarriedForward(), 0.0001);
        assertEquals(-0.5, updated.getAdjusted(), 0.0001);
        assertEquals(0.0, updated.getAvailed(), 0.0001);
        assertEquals(0.5, updated.getEncashed(), 0.0001);
        assertInvariant(updated);

        List<LeaveAccrualDetail> details = detailRepository.findByAccrualRunIdOrderByIdAsc(result.getRunId());
        assertEquals(2, details.size());
        LeaveAccrualDetail detail = details.stream()
                .filter(d -> d.getEmployeeLeaveBalanceId().equals(eligibleBalance.getId()))
                .findFirst().orElseThrow();
        assertEquals(org.getId(), detail.getOrganisationId());
        assertEquals(eligible.getId(), detail.getEmployeeId());
        assertEquals(monthly.getId(), detail.getLeaveTypeId());
        assertEquals(LEAVE_YEAR, detail.getLeaveYear());
        assertEquals(PERIOD, detail.getPeriod());
        assertEquals(LocalDate.of(2026, 10, 1), detail.getPeriodStart());
        assertEquals(LocalDate.of(2026, 10, 31), detail.getPeriodEnd());
        assertEquals(1.0, detail.getPreviousAccrued(), 0.0001);
        assertEquals(1.5, detail.getCreditedAmount(), 0.0001);
        assertEquals(2.5, detail.getNewAccrued(), 0.0001);
        assertEquals(3.0, detail.getPreviousClosingBalance(), 0.0001);
        assertEquals(4.5, detail.getNewClosingBalance(), 0.0001);
        assertEquals(LocalDate.of(2020, 1, 1), detail.getJoiningDate());
        assertEquals(18.0, detail.getAnnualEntitlement(), 0.0001);
        assertEquals(18.0, detail.getAnnualCap(), 0.0001);
        assertNotNull(detail.getCalculatedAt());
        assertTrue(detail.getCalculationBasis().contains("MONTHLY"));
        assertTrue(detail.getCalculationBasis().contains("rate=1.50"));
        assertTrue(detail.getCalculationBasis().contains("eligibleDays=31"));
        assertTrue(detail.getCalculationBasis().contains("priorAccrued=1.00"));
        assertTrue(detail.getCalculationBasis().contains("LeaveAccrualCalculator"));

        // Every other balance stays exactly as it was.
        for (EmployeeLeaveBalance untouched : List.of(noneBalance, annualBalance, inactiveTypeBalance,
                femaleBalance, probationBlockedBalance, joinedLateBalance, exitedBalance,
                inactiveEmployeeBalance, deletedEmployeeBalance, wrongYearBalance)) {
            EmployeeLeaveBalance reloaded = balanceRepository.findById(untouched.getId()).orElseThrow();
            assertEquals(0.0, reloaded.getAccrued(), 0.0001);
            assertEquals(0.0, reloaded.getClosingBalance(), 0.0001);
        }
        for (Employee emp : List.of(inactive, deleted)) {
            // Inactive/deleted balances remain zero; detail count proves they were skipped.
            assertTrue(detailRepository.findByEmployeeLeaveBalanceIdOrderByCalculatedAtDescIdDesc(
                    balanceRepository.findByEmployeeAndLeaveYear(emp, LEAVE_YEAR).get(0).getId()).isEmpty());
        }
        assertEquals(0, detailRepository.findByAccrualRunIdOrderByIdAsc(result.getRunId()).stream()
                .filter(d -> d.getEmployeeId().equals(femaleMismatch.getId())
                        || d.getEmployeeId().equals(probationBlocked.getId())
                        || d.getEmployeeId().equals(joinedLate.getId())
                        || d.getEmployeeId().equals(exited.getId())
                        || d.getEmployeeId().equals(inactive.getId())
                        || d.getEmployeeId().equals(deleted.getId()))
                .count());
    }

    @Test
    void sequentialRunsAccumulatePriorAccruedAndNeverReCreditOpeningOrAdjustmentsOrExceedCap() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 3, b -> {
        });
        Employee employee = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance balance = saveBalance(employee, monthly, LEAVE_YEAR, 5.0, 0.0, 2.0, 3.0, 0.0,
                0.5, BalanceStatus.ACTIVE);
        assertEquals(9.5, balance.getClosingBalance(), 0.0001);

        LeaveAccrualRunResultDTO october = accrualService.executeManual(org.getId(), "2026-10", adminActor());
        assertEquals(Outcome.COMPLETED, october.getOutcome());
        assertEquals(1, october.getCreditedRowCount());
        assertEquals(new BigDecimal("1.50"), october.getTotalCredited());
        EmployeeLeaveBalance afterOctober = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(1.5, afterOctober.getAccrued(), 0.0001);
        assertEquals(11.0, afterOctober.getClosingBalance(), 0.0001);
        assertEquals(5.0, afterOctober.getOpeningBalance(), 0.0001);
        assertEquals(2.0, afterOctober.getCarriedForward(), 0.0001);
        assertEquals(3.0, afterOctober.getAdjusted(), 0.0001);
        assertInvariant(afterOctober);

        clock.setInstant(Instant.parse("2026-12-27T12:00:00Z"));
        LeaveAccrualRunResultDTO november = accrualService.executeManual(org.getId(), "2026-11", adminActor());
        assertEquals(Outcome.COMPLETED, november.getOutcome());

        clock.setInstant(Instant.parse("2026-12-27T12:00:00Z"));
        LeaveAccrualRunResultDTO secondNovember = accrualService.executeManual(org.getId(), "2026-11", adminActor());
        assertEquals(Outcome.ALREADY_COMPLETED, secondNovember.getOutcome());

        EmployeeLeaveBalance afterNovember = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(3.0, afterNovember.getAccrued(), 0.0001);
        assertEquals(12.5, afterNovember.getClosingBalance(), 0.0001);
        assertEquals(5.0, afterNovember.getOpeningBalance(), 0.0001);
        assertEquals(2.0, afterNovember.getCarriedForward(), 0.0001);
        assertEquals(3.0, afterNovember.getAdjusted(), 0.0001);
        assertInvariant(afterNovember);

        clock.setInstant(Instant.parse("2027-01-27T12:00:00Z"));
        LeaveAccrualRunResultDTO december = accrualService.executeManual(org.getId(), "2026-12", adminActor());
        assertEquals(Outcome.COMPLETED, december.getOutcome());
        assertEquals(0, december.getEligibleRowCount());
        assertEquals(0, december.getCreditedRowCount());
        assertEquals(new BigDecimal("0.00"), december.getTotalCredited());

        EmployeeLeaveBalance afterDecember = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(3.0, afterDecember.getAccrued(), 0.0001);
        assertEquals(12.5, afterDecember.getClosingBalance(), 0.0001);
        assertInvariant(afterDecember);
    }

    @Test
    void partialCreditIsClampedToRemainingAnnualCap() {
        LeaveType monthly = saveMonthlyType(org, 2.0, 12, b -> {
        });
        Employee employee = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance balance = saveBalance(employee, monthly, LEAVE_YEAR, 5.0, 11.5, 2.0, 3.0, 0.0,
                0.0, BalanceStatus.ACTIVE);

        LeaveAccrualRunResultDTO result = accrualService.executeManual(org.getId(), PERIOD, adminActor());

        assertEquals(Outcome.COMPLETED, result.getOutcome());
        assertEquals(new BigDecimal("0.50"), result.getTotalCredited());
        EmployeeLeaveBalance updated = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(12.0, updated.getAccrued(), 0.0001);
        assertEquals(22.0, updated.getClosingBalance(), 0.0001);
        assertEquals(5.0, updated.getOpeningBalance(), 0.0001);
        assertEquals(2.0, updated.getCarriedForward(), 0.0001);
        assertEquals(3.0, updated.getAdjusted(), 0.0001);
        assertInvariant(updated);
        LeaveAccrualPreviewDTO preview = accrualService.preview(org.getId(), PERIOD);
        // Preview sees the current accrued total and shows no remaining credit for a full row.
        assertEquals(0, preview.getEligibleRowCount());
    }

    @Test
    void completedRunIsIdempotentAndUniqueConstraintsAreDatabaseEnforced() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        Employee employee = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance balance = saveBalance(employee, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, BalanceStatus.ACTIVE);

        LeaveAccrualRunResultDTO first = accrualService.executeManual(org.getId(), PERIOD, adminActor());
        assertEquals(Outcome.COMPLETED, first.getOutcome());
        LeaveAccrualRunResultDTO second = accrualService.executeManual(org.getId(), PERIOD, adminActor());
        assertEquals(Outcome.ALREADY_COMPLETED, second.getOutcome());
        assertEquals(first.getRunId(), second.getRunId());
        assertEquals(first.getCompletedAt(), second.getCompletedAt());
        assertEquals(1, second.getCreditedRowCount());
        assertEquals(new BigDecimal("1.50"), second.getTotalCredited());
        assertEquals(1, runRepository.count());
        assertEquals(1, detailRepository.count());
        EmployeeLeaveBalance reloaded = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(1.5, reloaded.getAccrued(), 0.0001);
        assertEquals(1.5, reloaded.getClosingBalance(), 0.0001);

        LeaveAccrualRun duplicateRun = LeaveAccrualRun.builder()
                .organisationId(org.getId())
                .leaveYear(LEAVE_YEAR)
                .period(PERIOD)
                .periodStart(LocalDate.of(2026, 10, 1))
                .periodEnd(LocalDate.of(2026, 10, 31))
                .status(RunStatus.PROCESSING)
                .triggerSource(TriggerSource.MANUAL)
                .eligibleRowCount(0)
                .creditedRowCount(0)
                .totalCredited(0.0)
                .startedAt(LocalDateTime.of(2026, 11, 1, 0, 0))
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> runRepository.saveAndFlush(duplicateRun));

        LeaveAccrualDetail existingDetail = detailRepository.findAll().get(0);
        LeaveAccrualDetail duplicateDetail = LeaveAccrualDetail.builder()
                .accrualRunId(existingDetail.getAccrualRunId())
                .organisationId(existingDetail.getOrganisationId())
                .employeeId(existingDetail.getEmployeeId())
                .leaveTypeId(existingDetail.getLeaveTypeId())
                .employeeLeaveBalanceId(existingDetail.getEmployeeLeaveBalanceId())
                .leaveYear(existingDetail.getLeaveYear())
                .period(existingDetail.getPeriod())
                .periodStart(existingDetail.getPeriodStart())
                .periodEnd(existingDetail.getPeriodEnd())
                .previousAccrued(0.0)
                .creditedAmount(1.5)
                .newAccrued(1.5)
                .calculationBasis("duplicate")
                .annualCap(18.0)
                .previousClosingBalance(0.0)
                .newClosingBalance(1.5)
                .calculatedAt(LocalDateTime.of(2026, 11, 1, 0, 0))
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> detailRepository.saveAndFlush(duplicateDetail));
    }

    @Test
    void failedRunRollsBackEveryCreditAndCanBeRetriedOnce() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        Employee first = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        Employee second = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance firstBalance = saveBalance(first, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, BalanceStatus.ACTIVE);
        EmployeeLeaveBalance secondBalance = saveBalance(second, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, BalanceStatus.ACTIVE);
        // Corrupt the second row so it is updated after the first row and the guard fails.
        secondBalance.setClosingBalance(5.0);
        balanceRepository.saveAndFlush(secondBalance);

        LeaveAccrualRunResultDTO failed = accrualService.executeManual(org.getId(), PERIOD, adminActor());

        assertEquals(Outcome.FAILED, failed.getOutcome());
        assertEquals(RunStatus.FAILED, failed.getStatus());
        assertEquals(0, failed.getCreditedRowCount());
        assertEquals(new BigDecimal("0.00"), failed.getTotalCredited());
        assertFalse(failed.getMessage().contains("Balance math"));
        assertNotNull(failed.getRunId());

        LeaveAccrualRun failedRun = runRepository.findById(failed.getRunId()).orElseThrow();
        assertEquals(RunStatus.FAILED, failedRun.getStatus());
        assertEquals(0, failedRun.getCreditedRowCount());
        assertEquals(0.0, failedRun.getTotalCredited(), 0.0001);
        assertNotNull(failedRun.getFailureInfo());
        assertNotNull(failedRun.getCompletedAt());
        assertEquals(0, detailRepository.findByAccrualRunIdOrderByIdAsc(failedRun.getId()).size());
        assertEquals(1, runRepository.count());

        EmployeeLeaveBalance firstAfterFailure = balanceRepository.findById(firstBalance.getId()).orElseThrow();
        EmployeeLeaveBalance secondAfterFailure = balanceRepository.findById(secondBalance.getId()).orElseThrow();
        assertEquals(0.0, firstAfterFailure.getAccrued(), 0.0001);
        assertEquals(0.0, firstAfterFailure.getClosingBalance(), 0.0001);
        assertEquals(0.0, secondAfterFailure.getAccrued(), 0.0001);
        assertEquals(5.0, secondAfterFailure.getClosingBalance(), 0.0001);

        secondBalance = balanceRepository.findById(secondBalance.getId()).orElseThrow();
        secondBalance.setClosingBalance(0.0);
        balanceRepository.saveAndFlush(secondBalance);

        LeaveAccrualRunResultDTO retried = accrualService.executeManual(org.getId(), PERIOD, adminActor());
        assertEquals(Outcome.COMPLETED, retried.getOutcome());
        assertEquals(failed.getRunId(), retried.getRunId());
        assertEquals(2, retried.getCreditedRowCount());
        assertEquals(new BigDecimal("3.00"), retried.getTotalCredited());
        assertEquals(1, runRepository.count());
        assertEquals(2, detailRepository.count());
        LeaveAccrualRun completedRun = runRepository.findById(retried.getRunId()).orElseThrow();
        assertEquals(RunStatus.COMPLETED, completedRun.getStatus());
        assertNull(completedRun.getFailureInfo());
        assertNotNull(completedRun.getCompletedAt());

        for (Long balanceId : List.of(firstBalance.getId(), secondBalance.getId())) {
            EmployeeLeaveBalance reloaded = balanceRepository.findById(balanceId).orElseThrow();
            assertEquals(1.5, reloaded.getAccrued(), 0.0001);
            assertEquals(1.5, reloaded.getClosingBalance(), 0.0001);
            assertInvariant(reloaded);
        }
    }

    @Test
    void concurrentDuplicateRunsCreditExactlyOnce() throws Exception {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        Employee employee = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance balance = saveBalance(employee, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, BalanceStatus.ACTIVE);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<LeaveAccrualRunResultDTO> first = executor.submit(() -> runConcurrent(ready, start));
            Future<LeaveAccrualRunResultDTO> second = executor.submit(() -> runConcurrent(ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            List<Outcome> outcomes = new ArrayList<>();
            outcomes.add(first.get(20, TimeUnit.SECONDS).getOutcome());
            outcomes.add(second.get(20, TimeUnit.SECONDS).getOutcome());
            assertEquals(1, outcomes.stream().filter(Outcome.COMPLETED::equals).count());
            assertTrue(outcomes.stream().allMatch(o -> o == Outcome.COMPLETED
                    || o == Outcome.PROCESSING || o == Outcome.ALREADY_COMPLETED));
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        EmployeeLeaveBalance reloaded = balanceRepository.findById(balance.getId()).orElseThrow();
        assertEquals(1.5, reloaded.getAccrued(), 0.0001);
        assertEquals(1.5, reloaded.getClosingBalance(), 0.0001);
        assertEquals(1, runRepository.count());
        assertEquals(1, detailRepository.count());
        LeaveAccrualRun run = runRepository.findAll().get(0);
        assertEquals(RunStatus.COMPLETED, run.getStatus());
        assertEquals(1, run.getCreditedRowCount());
        assertEquals(1.5, run.getTotalCredited(), 0.0001);
        assertInvariant(reloaded);
    }

    @Test
    void scheduledPeriodUsesOrganisationTimeZoneAndRejectsFutureMonth() {
        clock.setInstant(Instant.parse("2026-11-01T00:30:00Z"));
        Organisation ahead = saveOrg("Ahead Org", "Pacific/Kiritimati");
        LeaveType aheadType = saveMonthlyType(ahead, 1.5, 18, b -> {
        });
        Employee aheadEmployee = saveEmployee(ahead, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance aheadBalance = saveBalance(aheadEmployee, aheadType, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);

        Organisation behind = saveOrg("Behind Org", "America/Los_Angeles");
        LeaveType behindType = saveMonthlyType(behind, 1.5, 18, b -> {
        });
        Employee behindEmployee = saveEmployee(behind, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance behindBalance = saveBalance(behindEmployee, behindType, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);

        LeaveAccrualRunResultDTO aheadResult = accrualService.executeScheduled(ahead.getId());
        assertEquals(Outcome.COMPLETED, aheadResult.getOutcome());
        assertEquals("2026-10", aheadResult.getPeriod());
        assertEquals(1.5, balanceRepository.findById(aheadBalance.getId()).orElseThrow().getAccrued(), 0.0001);

        LeaveAccrualRunResultDTO behindResult = accrualService.executeScheduled(behind.getId());
        assertEquals(Outcome.COMPLETED, behindResult.getOutcome());
        assertEquals("2026-09", behindResult.getPeriod());
        assertEquals(1.5, balanceRepository.findById(behindBalance.getId()).orElseThrow().getAccrued(), 0.0001);

        assertThrows(InvalidOperationException.class, () -> accrualService.preview(behind.getId(), "2026-10"));
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(ahead.getId(), "2026-11"));
    }

    @Test
    void crossOrganisationAuthorisationValidationAndScheduledTriggerAreIsolated() {
        LeaveType monthly = saveMonthlyType(org, 1.5, 18, b -> {
        });
        Employee employee = saveEmployee(org, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        saveBalance(employee, monthly, LEAVE_YEAR, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, BalanceStatus.ACTIVE);

        Organisation otherOrg = saveOrg("Other Accrual Org", "UTC");
        LeaveType otherType = saveMonthlyType(otherOrg, 1.5, 18, b -> {
        });
        Employee otherEmployee = saveEmployee(otherOrg, e -> e.setDateOfJoining(LocalDate.of(2020, 1, 1)));
        EmployeeLeaveBalance otherBalance = saveBalance(otherEmployee, otherType, LEAVE_YEAR, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, BalanceStatus.ACTIVE);

        assertThrows(AccessDeniedException.class, () -> accrualService.executeManual(
                org.getId(), PERIOD, new AdjustmentActor(2L, null, "Employee", "EMPLOYEE")));
        assertThrows(AccessDeniedException.class, () -> accrualService.executeManual(
                org.getId(), PERIOD, null));
        assertThrows(AccessDeniedException.class, () -> accrualService.executeManual(
                null, PERIOD, adminActor()));
        assertThrows(AccessDeniedException.class, () -> accrualService.preview(null, PERIOD));

        Organisation invalidZone = saveOrg("Invalid Zone Org", "Not/AZone");
        saveMonthlyType(invalidZone, 1.5, 18, b -> {
        });
        assertThrows(InvalidOperationException.class, () -> accrualService.preview(invalidZone.getId(), PERIOD));
        assertThrows(InvalidOperationException.class, () -> accrualService.executeManual(
                invalidZone.getId(), PERIOD, adminActor()));

        LeaveAccrualRunResultDTO scheduled = accrualService.executeScheduled(org.getId());
        assertEquals(Outcome.COMPLETED, scheduled.getOutcome());
        assertEquals(TriggerSource.SCHEDULED, scheduled.getTriggerSource());
        assertNull(scheduled.getInitiatedByUserId());
        assertNull(scheduled.getInitiatedByName());
        assertEquals(1, scheduled.getCreditedRowCount());

        EmployeeLeaveBalance otherReloaded = balanceRepository.findById(otherBalance.getId()).orElseThrow();
        assertEquals(0.0, otherReloaded.getAccrued(), 0.0001);
        assertEquals(0.0, otherReloaded.getClosingBalance(), 0.0001);
        assertEquals(0, runRepository.findByOrganisationIdAndPeriod(otherOrg.getId(), PERIOD).isPresent() ? 1 : 0);
    }

    private LeaveAccrualRunResultDTO runConcurrent(CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent accrual");
        }
        return accrualService.executeManual(org.getId(), PERIOD, adminActor());
    }

    private Organisation saveOrg(String name, String timeZone) {
        Organisation organisation = organisationRepository.saveAndFlush(Organisation.builder()
                .name(name + " " + UUID.randomUUID())
                .timeZone(timeZone)
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(organisation)
                .leaveYearStartMonth(4)
                .financialYearStartMonth(4)
                .carryForwardEnabled(true)
                .build());
        return organisation;
    }

    private Employee saveEmployee(Organisation organisation, Consumer<Employee> customizer) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Employee employee = Employee.builder()
                .organisation(organisation)
                .employeeCode("E-" + suffix)
                .firstName("Accrual")
                .lastName("Employee")
                .email("accrual." + suffix + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1))
                .build();
        customizer.accept(employee);
        return employeeRepository.saveAndFlush(employee);
    }

    private LeaveType saveMonthlyType(Organisation organisation, double rate, int annualLimit,
            Consumer<LeaveType> customizer) {
        return saveLeaveType(organisation, "Monthly-" + UUID.randomUUID().toString().substring(0, 6),
                AccrualMethod.MONTHLY, rate, annualLimit, customizer);
    }

    private LeaveType saveLeaveType(Organisation organisation, String name, AccrualMethod method, Double rate,
            Integer annualLimit, Consumer<LeaveType> customizer) {
        LeaveType type = LeaveType.builder()
                .organisation(organisation)
                .name(name + "-" + UUID.randomUUID().toString().substring(0, 6))
                .annualLimit(annualLimit)
                .accrualRate(rate)
                .accrualMethod(method)
                .carryForwardAllowed(false)
                .applicableGender(ApplicableGender.ALL)
                .allowHalfDay(true)
                .requiresApproval(true)
                .availableDuringProbation(true)
                .includeHolidaysInLeave(true)
                .isActive(true)
                .build();
        customizer.accept(type);
        return leaveTypeRepository.saveAndFlush(type);
    }

    private EmployeeLeaveBalance saveBalance(Employee employee, LeaveType type, String leaveYear, double opening,
            double accrued, double carriedForward, double adjusted, double availed, double encashed,
            BalanceStatus status) {
        double closing = BigDecimal.valueOf(opening).add(BigDecimal.valueOf(accrued))
                .add(BigDecimal.valueOf(carriedForward)).add(BigDecimal.valueOf(adjusted))
                .subtract(BigDecimal.valueOf(availed)).subtract(BigDecimal.valueOf(encashed))
                .setScale(2, RoundingMode.HALF_UP).doubleValue();
        return balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .leaveType(type)
                .leaveYear(leaveYear)
                .openingBalance(opening)
                .accrued(accrued)
                .carriedForward(carriedForward)
                .adjusted(adjusted)
                .availed(availed)
                .encashed(encashed)
                .closingBalance(closing)
                .balanceStatus(status)
                .build());
    }

    private AdjustmentActor adminActor() {
        return new AdjustmentActor(1L, null, "HR Admin", "ORG_ADMIN");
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
}
