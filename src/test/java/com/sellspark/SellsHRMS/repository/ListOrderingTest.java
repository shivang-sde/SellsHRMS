package com.sellspark.SellsHRMS.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Holiday;
import com.sellspark.SellsHRMS.entity.Leave;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:listordering;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR,DAY,VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(AesEncryptionUtil.class)
class ListOrderingTest {

    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private HolidayRepository holidayRepository;
    @Autowired
    private LeaveTypeRepository leaveTypeRepository;
    @Autowired
    private LeaveRepository leaveRepository;

    @Test
    void employeeListIsNewestFirstAndTenantScoped() {
        Organisation tenant = organisation("Tenant A");
        Organisation other = organisation("Tenant B");

        Employee first = employee(tenant, "A-1");
        Employee second = employee(tenant, "A-2");
        Employee third = employee(tenant, "A-3");
        employee(other, "B-1");

        List<Long> ids = employeeRepository.findByOrganisationIdAndDeletedFalseOrderByIdDesc(tenant.getId())
                .stream().map(Employee::getId).toList();

        assertEquals(List.of(third.getId(), second.getId(), first.getId()), ids);
    }

    @Test
    void leaveHistoryOrdersByStartDateThenIdDescending() {
        Organisation tenant = organisation("Tenant A");
        Employee employee = employee(tenant, "A-1");
        LeaveType type = leaveType(tenant);

        Leave oldest = leave(tenant, employee, type, LocalDate.of(2026, 3, 10), Leave.LeaveStatus.APPROVE);
        Leave firstTie = leave(tenant, employee, type, LocalDate.of(2026, 4, 10), Leave.LeaveStatus.APPROVE);
        Leave secondTie = leave(tenant, employee, type, LocalDate.of(2026, 4, 10), Leave.LeaveStatus.APPROVE);

        List<Long> ids = leaveRepository.findByOrganisationIdOrderByStartDateDescIdDesc(tenant.getId())
                .stream().map(Leave::getId).toList();

        assertEquals(List.of(secondTie.getId(), firstTie.getId(), oldest.getId()), ids);
    }

    @Test
    void pendingLeaveQueueKeepsAscendingStartDateWithIdTieBreak() {
        Organisation tenant = organisation("Tenant A");
        Employee employee = employee(tenant, "A-1");
        LeaveType type = leaveType(tenant);

        Leave later = leave(tenant, employee, type, LocalDate.of(2026, 5, 1), Leave.LeaveStatus.PENDING);
        Leave firstTie = leave(tenant, employee, type, LocalDate.of(2026, 4, 1), Leave.LeaveStatus.PENDING);
        Leave secondTie = leave(tenant, employee, type, LocalDate.of(2026, 4, 1), Leave.LeaveStatus.PENDING);

        List<Long> ids = leaveRepository.findByOrganisationAndLeaveStatusOrderByStartDateAscIdAsc(
                tenant, Leave.LeaveStatus.PENDING).stream().map(Leave::getId).toList();

        assertEquals(List.of(firstTie.getId(), secondTie.getId(), later.getId()), ids);
    }

    @Test
    void upcomingHolidayRangeIsAscendingAndTenantScoped() {
        Organisation tenant = organisation("Tenant A");
        Organisation other = organisation("Tenant B");

        Holiday later = holiday(tenant, LocalDate.of(2026, 12, 25), "Later");
        Holiday earlier = holiday(tenant, LocalDate.of(2026, 1, 26), "Earlier");
        holiday(other, LocalDate.of(2026, 2, 1), "Foreign");

        List<Long> ids = holidayRepository
                .findByOrganisationIdAndHolidayDateBetweenOrderByHolidayDateAscIdAsc(
                        tenant.getId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))
                .stream().map(Holiday::getId).toList();

        assertEquals(List.of(earlier.getId(), later.getId()), ids);
    }

    private Organisation organisation(String name) {
        return organisationRepository.saveAndFlush(Organisation.builder()
                .name(name)
                .timeZone("UTC")
                .isActive(true)
                .build());
    }

    private Employee employee(Organisation organisation, String code) {
        return employeeRepository.saveAndFlush(Employee.builder()
                .organisation(organisation)
                .employeeCode(code)
                .firstName(code)
                .lastName("Employee")
                .email(code.toLowerCase() + "@example.test")
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .build());
    }

    private LeaveType leaveType(Organisation organisation) {
        return leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .organisation(organisation)
                .name("Casual " + organisation.getId())
                .isActive(true)
                .build());
    }

    private Leave leave(Organisation organisation, Employee employee, LeaveType type, LocalDate startDate,
            Leave.LeaveStatus status) {
        return leaveRepository.saveAndFlush(Leave.builder()
                .organisation(organisation)
                .employee(employee)
                .leaveType(type)
                .startDate(startDate)
                .endDate(startDate)
                .leaveYear("2026")
                .leaveDays(1.0)
                .leaveStatus(status)
                .build());
    }

    private Holiday holiday(Organisation organisation, LocalDate date, String name) {
        return holidayRepository.saveAndFlush(Holiday.builder()
                .organisation(organisation)
                .holidayDate(date)
                .holidayName(name)
                .holidayType(Holiday.HolidayType.PUBLIC)
                .build());
    }
}
