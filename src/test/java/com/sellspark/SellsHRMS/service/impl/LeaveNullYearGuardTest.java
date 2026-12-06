package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.sellspark.SellsHRMS.dto.leave.LeaveRequestDTO;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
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
 * Legacy rows can have a null leave_year. Every mutation that depends on the
 * year must fail loudly instead of silently guessing the current year.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leavenullyear;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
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
class LeaveNullYearGuardTest {

    private static final LocalDate LEAVE_DATE = LocalDate.of(2026, 6, 1);

    @Autowired
    private LeaveService leaveService;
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

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-11-27T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);

        String testId = UUID.randomUUID().toString();
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Null Year Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());
        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-NULL-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("null.year." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());
        approver = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("approver.nullyear." + testId + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());
        casual = leaveTypeRepository.saveAndFlush(leaveType());
        balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .leaveYear("LY2026-27")
                .openingBalance(12.0)
                .availed(0.0)
                .closingBalance(12.0)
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

    @Test
    void approvingLeaveWithNullYearFailsBeforeTouchingBalance() {
        Leave leave = leave(Leave.LeaveStatus.PENDING, null);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> leaveService.approveLeaveAndReturn(leave.getId(), approver.getId(), "ok", org.getId()));

        assertTrue(error.getMessage().contains("leaveYear"));
        assertEquals(Leave.LeaveStatus.PENDING, leaveRepository.findById(leave.getId()).orElseThrow().getLeaveStatus());
        assertEquals(0.0, reloadBalance().getAvailed(), 0.0001);
    }

    @Test
    void cancellingApprovedLeaveWithNullYearFailsBeforeRefunding() {
        Leave leave = leave(Leave.LeaveStatus.APPROVE, null);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> leaveService.cancelLeave(leave.getId(), employee.getId(), org.getId()));

        assertTrue(error.getMessage().contains("leaveYear"));
        assertEquals(Leave.LeaveStatus.APPROVE, leaveRepository.findById(leave.getId()).orElseThrow().getLeaveStatus());
        assertEquals(12.0, reloadBalance().getClosingBalance(), 0.0001);
    }

    @Test
    void editingPendingLeaveWithNullYearFailsBeforeCreatingReplacement() {
        Leave leave = leave(Leave.LeaveStatus.PENDING, null);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> leaveService.updateLeave(leave.getId(), request(), employee.getId(), org.getId()));

        assertTrue(error.getMessage().contains("leaveYear"));
        assertEquals(1, leaveRepository.findByEmployeeId(employee.getId()).size());
    }

    private Leave leave(Leave.LeaveStatus status, String leaveYear) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .startDate(LEAVE_DATE)
                .endDate(LEAVE_DATE)
                .startDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .endDayBreakdown(Leave.DayBreakdown.FULL_DAY)
                .leaveDays(1.0)
                .leaveStatus(status)
                .source(Leave.LeaveSource.HR_MANUAL)
                .leaveYear(leaveYear)
                .appliedOn(LocalDate.of(2026, 11, 20))
                .build());
    }

    private LeaveRequestDTO request() {
        return LeaveRequestDTO.builder()
                .leaveTypeId(casual.getId())
                .startDate(LEAVE_DATE.plusDays(2))
                .startDayBreakdown("FULL_DAY")
                .endDate(LEAVE_DATE.plusDays(2))
                .endDayBreakdown("FULL_DAY")
                .reason("edit")
                .isHalfDay(false)
                .build();
    }

    private EmployeeLeaveBalance reloadBalance() {
        return balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(employee, casual, "LY2026-27").orElseThrow();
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
