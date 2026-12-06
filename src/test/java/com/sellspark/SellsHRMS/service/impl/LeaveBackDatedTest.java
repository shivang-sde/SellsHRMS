package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import com.sellspark.SellsHRMS.dto.attendance.PunchRecordResponse;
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
import com.sellspark.SellsHRMS.repository.LeaveRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.AttendanceLeaveSettlementService;
import com.sellspark.SellsHRMS.service.leave.LeaveBalanceGuard;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;
import com.sellspark.SellsHRMS.util.LeaveBalanceCalculator;

/**
 * Back-dated regularization is legitimate: appliedOn (today) is naturally after
 * the leave start date, and the leave must be charged to the balance of the
 * date's own leave year, not the year the approval happened in.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:leavebackdated;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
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
class LeaveBackDatedTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);
    private static final LocalDate BACKDATED_DATE = LocalDate.of(2026, 3, 31);
    private static final String OLD_YEAR = "LY2025-26";
    private static final String CURRENT_YEAR = "LY2026-27";

    @Autowired
    private AttendanceLeaveSettlementService settlementService;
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
    private AttendanceSummaryRepository attendanceSummaryRepository;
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
    private AttendanceSummary summary;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-11-27T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);

        String testId = UUID.randomUUID().toString();
        org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Backdated Leave Org " + testId)
                .timeZone("UTC")
                .isActive(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(4)
                .build());
        employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("E-BACK-" + testId)
                .firstName("Test")
                .lastName("Employee")
                .email("backdated." + testId + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .build());
        approver = userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email("approver.backdated." + testId + "@example.test")
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());
        casual = leaveTypeRepository.saveAndFlush(leaveType());
        balanceRepository.saveAndFlush(balance(OLD_YEAR));
        balanceRepository.saveAndFlush(balance(CURRENT_YEAR));

        summary = attendanceSummaryRepository.saveAndFlush(AttendanceSummary.builder()
                .organisation(org)
                .employee(employee)
                .attendanceDate(BACKDATED_DATE)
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

    @Test
    void backdatedRegularizationChargesTheDatesOwnLeaveYearAndAcceptsTodaysAppliedOn() {
        summary.setStatus(AttendanceSummary.AttendanceStatus.ON_LEAVE);
        PunchRecordResponse request = new PunchRecordResponse();
        request.setSummaryId(summary.getId());
        request.setStatus("ON_LEAVE");
        request.setLeaveTypeId(casual.getId());
        request.setAutoApproveLeave(true);
        request.setLeaveReason("Backdated regularization");

        settlementService.processLeaveForAttendance(summary, request);
        attendanceSummaryRepository.saveAndFlush(summary);

        assertNotNull(summary.getLeave(), "regularization must create and link a leave");
        Leave leave = leaveRepository.findById(summary.getLeave().getId()).orElseThrow();
        assertEquals(OLD_YEAR, leave.getLeaveYear());
        assertEquals(Leave.LeaveStatus.APPROVE, leave.getLeaveStatus());
        assertEquals(TODAY, leave.getAppliedOn());
        assertTrue(leave.getAppliedOn().isAfter(leave.getStartDate()),
                "a back-dated leave is applied after it started; I7 must not compare to start date");

        EmployeeLeaveBalance oldYear = reloadBalance(OLD_YEAR);
        assertEquals(1.0, oldYear.getAvailed(), 0.0001);
        assertEquals(11.0, oldYear.getClosingBalance(), 0.0001);

        EmployeeLeaveBalance currentYear = reloadBalance(CURRENT_YEAR);
        assertEquals(0.0, currentYear.getAvailed(), 0.0001);
        assertEquals(12.0, currentYear.getClosingBalance(), 0.0001);
    }

    private EmployeeLeaveBalance reloadBalance(String year) {
        return balanceRepository.findByEmployeeAndLeaveTypeAndLeaveYear(employee, casual, year).orElseThrow();
    }

    private EmployeeLeaveBalance balance(String year) {
        return EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(casual)
                .leaveYear(year)
                .openingBalance(12.0)
                .accrued(0.0)
                .availed(0.0)
                .closingBalance(12.0)
                .build();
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
