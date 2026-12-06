package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateDefaultRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:greetingtest;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR;DB_CLOSE_DELAY=-1"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(AesEncryptionUtil.class)
@Sql(statements = {
        "ALTER TABLE tbl_greeting_deliveries ADD CONSTRAINT IF NOT EXISTS fk_test_greeting_delivery_employee_org "
                + "FOREIGN KEY (employee_id, organisation_id) REFERENCES tbl_employee(id, organisation_id)",
        "ALTER TABLE tbl_greeting_deliveries ADD CONSTRAINT IF NOT EXISTS fk_test_greeting_delivery_occurrence_org "
                + "FOREIGN KEY (occurrence_id, organisation_id) REFERENCES tbl_greeting_occurrences(id, organisation_id)"
}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class GreetingPersistenceTest {

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private GreetingOccasionRepository occasionRepository;
    @Autowired
    private GreetingOccasionCatalogRepository catalogRepository;
    @Autowired
    private GreetingTemplateDefaultRepository defaultRepository;
    @Autowired
    private GreetingTemplateOverrideRepository overrideRepository;
    @Autowired
    private GreetingOccurrenceRepository occurrenceRepository;
    @Autowired
    private GreetingDeliveryRepository deliveryRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void occasionKeysAreUniqueWithinAnOrganisationAndQueriesAreTenantScoped() {
        Organisation firstOrg = saveOrganisation("First");
        Organisation secondOrg = saveOrganisation("Second");

        GreetingOccasion first = occasion(firstOrg, "ORG_EVENT");
        GreetingOccasion second = occasion(secondOrg, "ORG_EVENT");
        occasionRepository.saveAndFlush(first);
        occasionRepository.saveAndFlush(second);

        assertEquals(List.of(first), occasionRepository
                .findAllByOrganisation_IdOrderByOccasionNameAsc(firstOrg.getId()));
        assertThrows(DataIntegrityViolationException.class,
                () -> occasionRepository.saveAndFlush(occasion(firstOrg, "ORG_EVENT")));
    }

    @Test
    void organisationOverrideSelectsAnImmutableVersionedSystemDefault() {
        Organisation org = saveOrganisation("Template tenant");
        GreetingOccasionCatalog catalog = catalogRepository.saveAndFlush(catalog("DIWALI"));
        GreetingOccasion occasion = occasion(org, "DIWALI");
        occasion.setSystemCatalog(catalog);
        occasion = occasionRepository.saveAndFlush(occasion);
        GreetingTemplateDefault v1 = defaultRepository.saveAndFlush(
                defaultTemplate(catalog, "DIWALI", 1, "Version one"));
        defaultRepository.saveAndFlush(defaultTemplate(catalog, "DIWALI", 2, "Version two"));

        GreetingTemplateOverride override = overrideRepository.saveAndFlush(GreetingTemplateOverride.builder()
                .organisation(org)
                .occasion(occasion)
                .defaultTemplate(v1)
                .templateMode(GreetingTemplateMode.DEFAULT)
                .build());

        assertEquals(v1.getId(), overrideRepository
                .findByOrganisation_IdAndOccasion_Id(org.getId(), occasion.getId())
                .get(0)
                .getDefaultTemplate()
                .getId());
        assertEquals(2, defaultRepository.findAllByOccasionKeyAndActiveTrueOrderByVersionDesc("DIWALI").size());
    }

    @Test
    void onlyOneOccurrencePerOrganisationOccasionAndYearCanBeStored() {
        Organisation org = saveOrganisation("Occurrence tenant");
        GreetingOccasion occasion = occasionRepository.saveAndFlush(occasion(org, "VARIABLE_DAY"));
        occurrenceRepository.saveAndFlush(occurrence(org, occasion, LocalDateTime.of(2027, 3, 10, 9, 0)));

        assertThrows(DataIntegrityViolationException.class,
                () -> occurrenceRepository.saveAndFlush(
                        occurrence(org, occasion, LocalDateTime.of(2027, 3, 11, 9, 0))));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentOccurrenceCreatesCannotBypassTheUniqueConstraint() throws Exception {
        Organisation org = saveOrganisation("Concurrent occurrence tenant");
        GreetingOccasion occasion = occasionRepository.saveAndFlush(occasion(org, "CONCURRENT_DAY"));
        LocalDateTime scheduledTime = LocalDateTime.of(2028, 3, 10, 9, 0);
        CyclicBarrier checked = new CyclicBarrier(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<String> first = executor.submit(() -> tryInsertOccurrence(
                    transactions, org, occasion, scheduledTime, ready, start, checked));
            Future<String> second = executor.submit(() -> tryInsertOccurrence(
                    transactions, org, occasion, scheduledTime, ready, start, checked));

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            String firstResult = first.get(10, TimeUnit.SECONDS);
            String secondResult = second.get(10, TimeUnit.SECONDS);

            assertEquals(1L, List.of(firstResult, secondResult).stream().filter("inserted"::equals).count());
            assertEquals(1, occurrenceRepository.count());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void duplicateEmployeeDeliveryIsRejected() {
        Organisation org = saveOrganisation("Delivery tenant");
        Employee employee = employeeRepository.saveAndFlush(employee(org, "E-1001"));
        GreetingOccasion occasion = occasionRepository.saveAndFlush(occasion(org, "ANNUAL_DAY"));
        GreetingOccurrence occurrence = occurrenceRepository.saveAndFlush(
                occurrence(org, occasion, LocalDateTime.of(2027, 12, 25, 9, 0)));

        deliveryRepository.saveAndFlush(delivery(org, occurrence, employee));

        assertThrows(DataIntegrityViolationException.class,
                () -> deliveryRepository.saveAndFlush(delivery(org, occurrence, employee)));
    }

    @Test
    void deliveryCannotLinkAnEmployeeFromAnotherOrganisation() {
        Organisation firstOrg = saveOrganisation("Delivery owner");
        Organisation secondOrg = saveOrganisation("Employee owner");
        Employee employee = employeeRepository.saveAndFlush(employee(secondOrg, "E-2001"));
        GreetingOccasion occasion = occasionRepository.saveAndFlush(occasion(firstOrg, "CUSTOM_DAY"));
        GreetingOccurrence occurrence = occurrenceRepository.saveAndFlush(
                occurrence(firstOrg, occasion, LocalDateTime.of(2027, 5, 1, 9, 0)));

        assertThrows(DataIntegrityViolationException.class,
                () -> deliveryRepository.saveAndFlush(delivery(firstOrg, occurrence, employee)));
    }

    @Test
    void occurrenceCannotReferenceAnUnknownOccasion() {
        Organisation org = saveOrganisation("Invalid parent tenant");
        assertThrows(PersistenceException.class, () -> entityManager.createNativeQuery("""
                INSERT INTO tbl_greeting_occurrences
                    (organisation_id, occasion_id, occurrence_year, scheduled_local_datetime, timezone,
                     scheduled_at_utc, status)
                VALUES (:organisationId, 987654, 2028, '2028-01-01 09:00:00', 'UTC',
                        '2028-01-01 09:00:00', 'PENDING')
                """)
                .setParameter("organisationId", org.getId())
                .executeUpdate());
    }

    private Organisation saveOrganisation(String name) {
        return organisationRepository.saveAndFlush(Organisation.builder()
                .name(name)
                .timeZone("UTC")
                .isActive(true)
                .build());
    }

    private GreetingOccasion occasion(Organisation org, String key) {
        return GreetingOccasion.builder()
                .organisation(org)
                .occasionKey(key)
                .occasionName(key)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("UTC")
                .build();
    }

    private GreetingTemplateDefault defaultTemplate(GreetingOccasionCatalog catalog, String key, int version,
            String subject) {
        return GreetingTemplateDefault.builder()
                .occasionCatalog(catalog)
                .occasionKey(key)
                .version(version)
                .subject(subject)
                .htmlBody("<p>Greeting</p>")
                .active(true)
                .build();
    }

    private GreetingOccasionCatalog catalog(String key) {
        return GreetingOccasionCatalog.builder()
                .occasionKey(key)
                .occasionName(key)
                .defaultRecurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .active(true)
                .build();
    }

    private GreetingOccurrence occurrence(Organisation org, GreetingOccasion occasion, LocalDateTime localDateTime) {
        return GreetingOccurrence.builder()
                .organisation(org)
                .occasion(occasion)
                .occurrenceYear(localDateTime.getYear())
                .scheduledLocalDateTime(localDateTime)
                .timezone("UTC")
                .scheduledAtUtc(localDateTime)
                .build();
    }

    private Employee employee(Organisation org, String employeeCode) {
        return Employee.builder()
                .organisation(org)
                .employeeCode(employeeCode)
                .email(employeeCode + "@example.test")
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .build();
    }

    private GreetingDelivery delivery(Organisation org, GreetingOccurrence occurrence, Employee employee) {
        return GreetingDelivery.builder()
                .organisation(org)
                .occurrence(occurrence)
                .employee(employee)
                .build();
    }

    private String tryInsertOccurrence(
            TransactionTemplate transactions,
            Organisation organisation,
            GreetingOccasion occasion,
            LocalDateTime scheduledTime,
            CountDownLatch ready,
            CountDownLatch start,
            CyclicBarrier checked) {
        try {
            return transactions.execute(status -> {
                boolean exists = occurrenceRepository.existsByOrganisation_IdAndOccasion_IdAndOccurrenceYear(
                        organisation.getId(), occasion.getId(), scheduledTime.getYear());
                ready.countDown();
                try {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to start concurrent occurrence inserts");
                    }
                    checked.await(5, TimeUnit.SECONDS);
                } catch (Exception exception) {
                    throw new IllegalStateException("Concurrent occurrence test synchronization failed", exception);
                }
                if (exists) {
                    return "existing";
                }
                occurrenceRepository.saveAndFlush(occurrence(organisation, occasion, scheduledTime));
                return "inserted";
            });
        } catch (DataIntegrityViolationException exception) {
            return "conflict";
        }
    }
}
