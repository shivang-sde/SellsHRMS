package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.transaction.TestTransaction;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

/**
 * Two real database transactions racing on the same leave/balance rows. The
 * pessimistic locks must prevent double deduction and lost updates.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leaveconcurrency;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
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
        AesEncryptionUtil.class
})
class LeaveConcurrentAccessTest {

    @Autowired
    private LeaveService leaveService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private OrganisationPolicyRepository organisationPolicyRepository;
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
    private OrganisationAdminRepository organisationAdminRepository;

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
                .name("Concurrent Leave Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());
        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-CON-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("concurrent." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());
        approver = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("approver.concurrent." + testId + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());
        casual = leaveTypeRepository.saveAndFlush(leaveType());
        leaveYear = "LY2026-27";
        balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .leaveYear(leaveYear)
                .openingBalance(12.0)
                .accrued(0.0)
                .availed(0.0)
                .closingBalance(12.0)
                .build());
    }

    @Test
    void concurrentApprovalOfTheSameLeaveDeductsOnce() throws Exception {
        Leave leave = pendingLeave(LocalDate.of(2026, 6, 1));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        List<String> outcomes = runConcurrently(
                () -> approve(leave.getId()),
                () -> approve(leave.getId()));

        assertEquals(1L, outcomes.stream().filter("APPROVED"::equals).count(),
                () -> "Expected exactly one approval but got " + outcomes);
        assertEquals(1L, outcomes.stream().filter("Only pending leaves can be approved."::equals).count(),
                () -> "Expected one rejected duplicate but got " + outcomes);

        EmployeeLeaveBalance balance = reloadBalance();
        assertEquals(1.0, balance.getAvailed(), 0.0001);
        assertEquals(11.0, balance.getClosingBalance(), 0.0001);
    }

    @Test
    void concurrentApprovalOfDifferentLeavesDoesNotLoseBalanceUpdates() throws Exception {
        Leave first = pendingLeave(LocalDate.of(2026, 6, 1));
        Leave second = pendingLeave(LocalDate.of(2026, 6, 2));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        List<String> outcomes = runConcurrently(
                () -> approve(first.getId()),
                () -> approve(second.getId()));

        assertEquals(2L, outcomes.stream().filter("APPROVED"::equals).count(),
                () -> "Both approvals should succeed but got " + outcomes);

        EmployeeLeaveBalance balance = reloadBalance();
        assertEquals(2.0, balance.getAvailed(), 0.0001, "both deductions must be visible");
        assertEquals(10.0, balance.getClosingBalance(), 0.0001);
    }

    private List<String> runConcurrently(ThrowingSupplier first, ThrowingSupplier second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> firstResult = executor.submit(() -> afterStart(ready, start, first));
            Future<String> secondResult = executor.submit(() -> afterStart(ready, start, second));
            assertTrue(ready.await(5, TimeUnit.SECONDS), "Both actions should be ready before starting");
            start.countDown();
            return List.of(
                    firstResult.get(15, TimeUnit.SECONDS),
                    secondResult.get(15, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private String afterStart(CountDownLatch ready, CountDownLatch start, ThrowingSupplier action) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent approval");
        }
        try {
            action.run();
            return "APPROVED";
        } catch (InvalidOperationException exception) {
            return exception.getMessage();
        } catch (Exception exception) {
            return exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
    }

    private void approve(Long leaveId) {
        leaveService.approveLeaveAndReturn(leaveId, approver.getId(), "concurrent approval", org.getId());
    }

    private EmployeeLeaveBalance reloadBalance() {
        return balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(employee, casual, leaveYear).orElseThrow();
    }

    private Leave pendingLeave(LocalDate date) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .startDate(date)
                .endDate(date)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.0)
                .leaveStatus(Leave.LeaveStatus.PENDING)
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear(leaveYear)
                .appliedOn(LocalDate.of(2026, 11, 20))
                .build());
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

    @FunctionalInterface
    private interface ThrowingSupplier {
        void run() throws Exception;
    }
}
