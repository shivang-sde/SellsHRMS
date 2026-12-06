package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingConfig;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingDateAccuracy;
import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingVerificationStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingLeapDayPolicy;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.repository.greetings.EmployeeGreetingConfigRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionProperties;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=false",
        "spring.datasource.url=jdbc:h2:mem:employeeoccasions;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR,DAY,VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ AesEncryptionUtil.class, EmployeeGreetingOccasionProperties.class,
        EmployeeGreetingOccasionService.class })
class EmployeeGreetingOccasionServiceTest {

    @MockBean
    private GreetingOrganisationContextService contextService;

    @Autowired
    private EmployeeGreetingOccasionService service;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private GreetingOccasionRepository occasionRepository;
    @Autowired
    private GreetingOccurrenceRepository occurrenceRepository;
    @Autowired
    private GreetingDeliveryRepository deliveryRepository;
    @Autowired
    private EmployeeGreetingConfigRepository configRepository;

    private Organisation organisation;
    private User administrator;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        organisation = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Greeting tenant")
                .timeZone("UTC")
                .isActive(true)
                .build());
        administrator = userRepository.saveAndFlush(User.builder()
                .organisation(organisation)
                .email("admin@example.test")
                .passwordHash("test-password-hash")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build());
        principal = UserPrincipal.builder()
                .id(administrator.getId())
                .organisationId(organisation.getId())
                .build();
        when(contextService.requireAdministrator(any()))
                .thenReturn(new GreetingAdministratorContext(administrator, organisation));
        occasion(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE);
    }

    @Test
    void configureAllCreatesOnlyMissingConfigurationsAndReportsMissingSourceDates() {
        Employee full = employee("M-1", LocalDate.of(1990, 5, 10), LocalDate.of(2020, 1, 15));
        Employee missingBirthday = employee("M-2", null, LocalDate.of(2021, 2, 20));
        Employee missingJoining = employee("M-3", LocalDate.of(1996, 2, 29), null);

        EmployeeGreetingOccasionService.ConfigurationResult first = service.configureAll(principal);

        assertEquals(3, first.employees());
        assertEquals(6, first.configurationsCreated());
        assertEquals(0, first.configurationsExisting());
        assertEquals(2, first.skippedMissingSourceDate());
        assertEquals(6, configRepository.count());
        assertEquals(full.getId(),
                configRepository.findAllByOrganisation_IdAndEmployee_Id(organisation.getId(), full.getId())
                        .get(0).getEmployee().getId());

        EmployeeGreetingOccasionService.ConfigurationResult second = service.configureAll(principal);

        assertEquals(0, second.configurationsCreated());
        assertEquals(6, second.configurationsExisting());
        assertEquals(6, configRepository.count());
        assertNotNull(missingBirthday.getId());
        assertNotNull(missingJoining.getId());
    }

    @Test
    void newEmployeeGetsConfigurationsAndDisabledEmployeesAreNotGenerated() {
        Employee employee = employee("M-4", LocalDate.of(1994, 8, 21), LocalDate.of(2022, 4, 12));

        service.syncEmployee(employee.getId());

        assertEquals(2, configRepository.findAllByOrganisation_IdAndEmployee_Id(
                organisation.getId(), employee.getId()).size());
        assertTrue(occurrenceRepository.findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
                organisation.getId(), occasion("EMPLOYEE_BIRTHDAY").getId(), employee.getId(),
                LocalDate.now().getYear()).size() >= 1);

        employee.setStatus(Employee.EmployeeStatus.INACTIVE);
        employeeRepository.saveAndFlush(employee);
        service.syncEmployee(employee.getId());

        assertTrue(occurrenceRepository
                .findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
                        organisation.getId(), occasion("EMPLOYEE_BIRTHDAY").getId(), employee.getId(),
                        LocalDate.now().getYear())
                .stream()
                .allMatch(occurrence -> occurrence.getStatus() == GreetingOccurrenceStatus.CANCELLED));
    }

    @Test
    void reactivationAndOverrideRemovalReviveCancelledFutureOccurrences() {
        Employee employee = employee("M-10", LocalDate.of(1990, 12, 15), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);
        Long birthdayId = occasion("EMPLOYEE_BIRTHDAY").getId();
        GreetingOccurrence original = occurrenceRepository
                .findByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeId(
                        organisation.getId(), birthdayId, LocalDate.now().getYear(), employee.getId())
                .orElseThrow();
        assertEquals(GreetingOccurrenceStatus.PENDING, original.getStatus());

        employee.setStatus(Employee.EmployeeStatus.INACTIVE);
        employeeRepository.saveAndFlush(employee);
        service.syncEmployee(employee.getId());
        assertEquals(GreetingOccurrenceStatus.CANCELLED,
                occurrenceRepository.findById(original.getId()).orElseThrow().getStatus());

        employee.setStatus(Employee.EmployeeStatus.ACTIVE);
        employeeRepository.saveAndFlush(employee);
        service.syncEmployee(employee.getId());

        GreetingOccurrence revived = occurrenceRepository.findById(original.getId()).orElseThrow();
        assertEquals(GreetingOccurrenceStatus.PENDING, revived.getStatus());
        assertEquals(1, occurrenceRepository
                .findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
                        organisation.getId(), birthdayId, employee.getId(), LocalDate.now().getYear())
                .stream()
                .filter(occurrence -> occurrence.getOccurrenceYear() == LocalDate.now().getYear())
                .count());

        service.setOverride(principal, employee.getId(), "EMPLOYEE_BIRTHDAY",
                LocalDate.of(1990, 6, 1), "Celebrated abroad");
        assertEquals(GreetingOccurrenceStatus.CANCELLED,
                occurrenceRepository.findById(original.getId()).orElseThrow().getStatus());

        service.removeOverride(principal, employee.getId(), "EMPLOYEE_BIRTHDAY");
        GreetingOccurrence restored = occurrenceRepository.findById(original.getId()).orElseThrow();
        assertEquals(GreetingOccurrenceStatus.PENDING, restored.getStatus());
        assertEquals(LocalDate.of(LocalDate.now().getYear(), 12, 15),
                restored.getScheduledLocalDateTime().toLocalDate());
    }

    @Test
    void activeOverrideWinsOverOfficialDateAndRemovalReturnsToTheSourceDate() {
        Employee employee = employee("M-5", LocalDate.of(1990, 5, 10), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);

        EmployeeGreetingOccasionService.ReviewRow before = review(employee, "EMPLOYEE_BIRTHDAY");
        assertEquals(LocalDate.of(1990, 5, 10), before.officialDate());
        assertEquals(LocalDate.of(1990, 5, 10), before.effectiveDate());
        assertNull(before.overrideDate());

        EmployeeGreetingOccasionService.ReviewRow overridden = service.setOverride(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", LocalDate.of(1990, 6, 1), "Celebrated abroad");

        assertEquals(LocalDate.of(1990, 5, 10), overridden.officialDate());
        assertEquals(LocalDate.of(1990, 6, 1), overridden.effectiveDate());
        assertEquals("Celebrated abroad", overridden.overrideReason());
        assertNotNull(overridden.nextOccurrenceId());
        assertEquals(LocalDate.of(1990, 5, 10), employee.getDob());

        assertThrows(IllegalArgumentException.class, () -> service.setOverride(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", LocalDate.of(1990, 7, 1), "  "));

        EmployeeGreetingOccasionService.ReviewRow restored = service.removeOverride(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY");
        assertEquals(LocalDate.of(1990, 5, 10), restored.effectiveDate());
        assertNull(restored.overrideDate());
    }

    @Test
    void officialDateCorrectionChangesOnlyTheOfficialRecordAndKeepsAnOverride() {
        Employee employee = employee("M-9", LocalDate.of(1990, 5, 10), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);
        service.setOverride(principal, employee.getId(), "EMPLOYEE_BIRTHDAY",
                LocalDate.of(1990, 6, 1), "Personal celebration");

        EmployeeGreetingOccasionService.ReviewRow corrected = service.updateOfficialDate(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", LocalDate.of(1991, 7, 4));

        assertEquals(LocalDate.of(1991, 7, 4), corrected.officialDate());
        assertEquals(LocalDate.of(1990, 6, 1), corrected.effectiveDate());
        assertEquals(LocalDate.of(1990, 6, 1), corrected.overrideDate());
        assertEquals(LocalDate.of(1991, 7, 4),
                employeeRepository.findById(employee.getId()).orElseThrow().getDob());
        assertThrows(IllegalArgumentException.class, () -> service.updateOfficialDate(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", LocalDate.now().plusDays(1)));
    }

    @Test
    void dayAndMonthOnlyBirthdayNeverInfersABirthYearAndRequiresConsistentVerification() {
        Employee employee = employee("M-6", LocalDate.of(1988, 9, 14), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);

        EmployeeGreetingOccasionService.ReviewRow configured = service.updateConfig(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", "DAY_MONTH_ONLY", "VERIFIED", true);

        assertEquals(EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY, configured.dateAccuracy());
        assertEquals(EmployeeGreetingVerificationStatus.DAY_MONTH_CONFIRMED, configured.verificationStatus());
        assertEquals(LocalDate.of(1988, 9, 14), configured.effectiveDate());

        EmployeeGreetingOccasionService.ReviewRow fullDate = service.updateConfig(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", "FULL_DATE", null, true);
        assertEquals(EmployeeGreetingVerificationStatus.UNVERIFIED, fullDate.verificationStatus());
        assertThrows(IllegalArgumentException.class, () -> service.updateConfig(
                principal, employee.getId(), "EMPLOYEE_BIRTHDAY", "FULL_DATE",
                "DAY_MONTH_CONFIRMED", true));
    }

    @Test
    void bulkPreviewValidatesAndConfirmChangesOfficialDataWithoutDroppingAnOverride() {
        Employee employee = employee("M-7", LocalDate.of(1990, 5, 10), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);
        service.setOverride(principal, employee.getId(), "EMPLOYEE_BIRTHDAY",
                LocalDate.of(1990, 6, 1), "Personal celebration");

        List<String[]> rows = List.of(
                new String[] { "M-7", "EMPLOYEE_BIRTHDAY", "1991-07-04", "OFFICIAL", "FULL_DATE", "VERIFIED", "" },
                new String[] { "M-7", "WORK_ANNIVERSARY", "2021-04-12", "CELEBRATION", "FULL_DATE", "", "Joined mid-year" },
                new String[] { "MISSING", "EMPLOYEE_BIRTHDAY", "1991-07-04", "OFFICIAL", "", "", "" },
                new String[] { "M-7", "EMPLOYEE_BIRTHDAY", "1991-07-04", "CELEBRATION", "", "", "" },
                new String[] { "M-7", "EMPLOYEE_BIRTHDAY", "1991-02-30", "OFFICIAL", "", "", "" });

        EmployeeGreetingOccasionService.BulkResult preview = service.previewBulk(principal, rows);

        assertEquals(5, preview.totalRows());
        assertEquals(2, preview.validRows());
        assertEquals(3, preview.rejectedRows());
        assertEquals(0, preview.appliedRows());
        assertEquals("VALID", preview.rows().get(0).status());
        assertEquals("VALID", preview.rows().get(1).status());
        assertEquals("REJECTED", preview.rows().get(2).status());
        assertEquals("REJECTED", preview.rows().get(3).status());
        assertEquals("REJECTED", preview.rows().get(4).status());

        EmployeeGreetingOccasionService.BulkResult applied = service.confirmBulk(principal, rows);

        assertEquals(2, applied.appliedRows());
        assertEquals(0, applied.failedRows());
        Employee refreshed = employeeRepository.findById(employee.getId()).orElseThrow();
        assertEquals(LocalDate.of(1991, 7, 4), refreshed.getDob());
        EmployeeGreetingConfig birthday = configRepository
                .findByOrganisation_IdAndEmployee_IdAndOccasionKey(
                        organisation.getId(), employee.getId(), "EMPLOYEE_BIRTHDAY")
                .orElseThrow();
        assertEquals(LocalDate.of(1990, 6, 1), birthday.getOverrideDate());
        assertEquals("Personal celebration", birthday.getOverrideReason());
        EmployeeGreetingConfig anniversary = configRepository
                .findByOrganisation_IdAndEmployee_IdAndOccasionKey(
                        organisation.getId(), employee.getId(), "WORK_ANNIVERSARY")
                .orElseThrow();
        assertEquals(LocalDate.of(2021, 4, 12), anniversary.getOverrideDate());
    }

    @Test
    void reconciliationDoesNotRewriteAnOccurrenceWithSentDeliveryHistory() {
        Employee employee = employee("M-8", LocalDate.of(1990, 12, 15), LocalDate.of(2020, 1, 15));
        service.configureAll(principal);
        GreetingOccurrence occurrence = occurrenceRepository
                .findByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeId(
                        organisation.getId(), occasion("EMPLOYEE_BIRTHDAY").getId(),
                        LocalDate.now().getYear(), employee.getId())
                .orElseThrow();
        LocalDateTime original = occurrence.getScheduledLocalDateTime();
        deliveryRepository.saveAndFlush(GreetingDelivery.builder()
                .organisation(organisation)
                .occurrence(occurrence)
                .employee(employee)
                .status(GreetingDeliveryStatus.SENT)
                .build());

        employee.setDob(LocalDate.of(1990, 12, 20));
        employeeRepository.saveAndFlush(employee);
        service.configureAll(principal);

        GreetingOccurrence unchanged = occurrenceRepository.findById(occurrence.getId()).orElseThrow();
        assertEquals(GreetingOccurrenceStatus.PENDING, unchanged.getStatus());
        assertEquals(original, unchanged.getScheduledLocalDateTime());
    }

    @Test
    void reconciliationProtectsEverySentAndInFlightDeliveryState() {
        for (GreetingDeliveryStatus status : List.of(GreetingDeliveryStatus.SENT,
                GreetingDeliveryStatus.PROCESSING, GreetingDeliveryStatus.RETRYING,
                GreetingDeliveryStatus.UNKNOWN)) {
            Employee employee = employee("M-P-" + status.name(), LocalDate.of(1990, 12, 15),
                    LocalDate.of(2020, 1, 15));
            service.configureAll(principal);
            GreetingOccurrence occurrence = occurrenceRepository
                    .findByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeId(
                            organisation.getId(), occasion("EMPLOYEE_BIRTHDAY").getId(),
                            LocalDate.now().getYear(), employee.getId())
                    .orElseThrow();
            LocalDateTime original = occurrence.getScheduledLocalDateTime();
            deliveryRepository.saveAndFlush(GreetingDelivery.builder()
                    .organisation(organisation)
                    .occurrence(occurrence)
                    .employee(employee)
                    .status(status)
                    .build());

            employee.setDob(LocalDate.of(1990, 12, 20));
            employeeRepository.saveAndFlush(employee);
            service.configureAll(principal);

            GreetingOccurrence unchanged = occurrenceRepository.findById(occurrence.getId()).orElseThrow();
            assertEquals(original, unchanged.getScheduledLocalDateTime(), status + " must block rescheduling");
            assertEquals(GreetingOccurrenceStatus.PENDING, unchanged.getStatus());
        }
    }

    @Test
    void leapDayPolicyIsExplicit() {
        LocalDate source = LocalDate.of(1992, 2, 29);

        assertEquals(LocalDate.of(2027, 2, 28), EmployeeGreetingOccasionService.resolveOccurrenceDate(
                source, EmployeeGreetingDateAccuracy.FULL_DATE, 2027, GreetingLeapDayPolicy.FEBRUARY_28));
        assertEquals(LocalDate.of(2027, 3, 1), EmployeeGreetingOccasionService.resolveOccurrenceDate(
                source, EmployeeGreetingDateAccuracy.FULL_DATE, 2027, GreetingLeapDayPolicy.MARCH_01));
        assertNull(EmployeeGreetingOccasionService.resolveOccurrenceDate(
                source, EmployeeGreetingDateAccuracy.FULL_DATE, 2027, GreetingLeapDayPolicy.SKIP));
        assertEquals(LocalDate.of(2028, 2, 29), EmployeeGreetingOccasionService.resolveOccurrenceDate(
                source, EmployeeGreetingDateAccuracy.DAY_MONTH_ONLY, 2028, GreetingLeapDayPolicy.SKIP));
    }

    private EmployeeGreetingOccasionService.ReviewRow review(Employee employee, String occasionKey) {
        return service.list(principal, occasionKey, null, null).stream()
                .filter(row -> row.employeeId().equals(employee.getId()))
                .findFirst()
                .orElseThrow();
    }

    private GreetingOccasion occasion(String key) {
        return occasionRepository.findByOrganisation_IdAndOccasionKey(organisation.getId(), key)
                .orElseThrow();
    }

    private GreetingOccasion occasion(GreetingRecurrenceType recurrenceType) {
        occasionRepository.saveAndFlush(GreetingOccasion.builder()
                .organisation(organisation)
                .occasionKey(EmployeeGreetingOccasionService.BIRTHDAY_KEY)
                .occasionName("Employee birthday")
                .enabled(true)
                .recurrenceType(recurrenceType)
                .timezone("UTC")
                .build());
        return occasionRepository.saveAndFlush(GreetingOccasion.builder()
                .organisation(organisation)
                .occasionKey(EmployeeGreetingOccasionService.ANNIVERSARY_KEY)
                .occasionName("Work anniversary")
                .enabled(true)
                .recurrenceType(recurrenceType)
                .timezone("UTC")
                .build());
    }

    private Employee employee(String code, LocalDate dob, LocalDate joiningDate) {
        return employeeRepository.saveAndFlush(Employee.builder()
                .organisation(organisation)
                .employeeCode(code)
                .firstName(code)
                .lastName("Employee")
                .email(code.toLowerCase() + "@example.test")
                .dob(dob)
                .dateOfJoining(joiningDate)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .build());
    }
}
