package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.employee.EmployeeCreateRequest;
import com.sellspark.SellsHRMS.dto.employee.EmployeeResponse;
import com.sellspark.SellsHRMS.entity.Department;
import com.sellspark.SellsHRMS.entity.Designation;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.Role;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.notification.event.NotificationEventData;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.DepartmentRepository;
import com.sellspark.SellsHRMS.repository.DesignationRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.EmployeeService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionService;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:employeecreation;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,DAY,VALUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({
        EmployeeServiceImpl.class,
        UserServiceImpl.class,
        AesEncryptionUtil.class
})
class EmployeeServiceImplCreateTest {

    @Autowired
    private EmployeeService employeeService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private DesignationRepository designationRepository;

    @MockBean
    private PasswordEncoder passwordEncoder;
    @MockBean
    private UserDetailsServiceImpl userDetailsService;
    @MockBean
    private LeaveService leaveService;
    @MockBean
    private EmployeeHierarchyUtil employeeHierarchyUtil;
    @MockBean
    private EmployeeGreetingOccasionService employeeGreetingOccasionService;
    @MockBean
    private NotificationEventPublisher notificationEventPublisher;

    @BeforeEach
    void setUpDefaults() {
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");
        when(leaveService.getCurrentLeaveYear(any(Long.class))).thenReturn("LY2026-27");
    }

    @Test
    void existingSd028WithSequence27GeneratesSd029() {
        OrgFixture fixture = seedOrganisation("SD", 3, 27, 10);
        saveEmployee(fixture, "SD028", uniqueEmail("existing"), false);

        EmployeeResponse response = employeeService.create(createRequest(fixture, uniqueEmail("new")));

        assertEquals("SD029", response.getEmployeeCode());
        assertEquals(29, organisationRepository.findById(fixture.orgId()).orElseThrow().getEmpSequence());
        assertEquals(2L, employeeRepository.countByOrganisationIdAndDeletedFalse(fixture.orgId()));
    }

    @Test
    void softDeletedEmployeeCodesAreNotReused() {
        OrgFixture fixture = seedOrganisation("SX", 3, 0, 10);
        saveEmployee(fixture, "SX001", uniqueEmail("deleted"), true);

        EmployeeResponse response = employeeService.create(createRequest(fixture, uniqueEmail("new")));

        assertEquals("SX002", response.getEmployeeCode());
        assertEquals(2, organisationRepository.findById(fixture.orgId()).orElseThrow().getEmpSequence());
        assertEquals(1L, employeeRepository.countByOrganisationIdAndDeletedFalse(fixture.orgId()));
    }

    @Test
    void differentOrganisationsCanIndependentlyUseTheSameEmployeeCode() {
        OrgFixture first = seedOrganisation("ORG", 3, 0, 10);
        OrgFixture second = seedOrganisation(null, 3, 0, 10);

        EmployeeResponse firstResponse = employeeService.create(createRequest(first, uniqueEmail("first")));
        EmployeeResponse secondResponse = employeeService.create(createRequest(second, uniqueEmail("second")));

        assertEquals("ORG001", firstResponse.getEmployeeCode());
        assertEquals("ORG001", secondResponse.getEmployeeCode());
        assertTrue(employeeRepository.findByOrganisationIdAndEmployeeCode(first.orgId(), "ORG001").isPresent());
        assertTrue(employeeRepository.findByOrganisationIdAndEmployeeCode(second.orgId(), "ORG001").isPresent());
        assertEquals(1, organisationRepository.findById(first.orgId()).orElseThrow().getEmpSequence());
        assertEquals(1, organisationRepository.findById(second.orgId()).orElseThrow().getEmpSequence());
    }

    @Test
    void concurrentCreationInSameOrganisationProducesDistinctCodes() throws Exception {
        OrgFixture fixture = seedOrganisation("SC", 3, 0, 10);
        String firstEmail = uniqueEmail("concurrent-first");
        String secondEmail = uniqueEmail("concurrent-second");
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return employeeService.create(createRequest(fixture, firstEmail)).getEmployeeCode();
            });
            Future<String> second = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return employeeService.create(createRequest(fixture, secondEmail)).getEmployeeCode();
            });

            Set<String> codes = Set.of(
                    first.get(15, TimeUnit.SECONDS),
                    second.get(15, TimeUnit.SECONDS));

            assertEquals(Set.of("SC001", "SC002"), codes);
        } finally {
            executor.shutdownNow();
        }
        assertEquals(2L, employeeRepository.countByOrganisationIdAndDeletedFalse(fixture.orgId()));
        assertEquals(2, organisationRepository.findById(fixture.orgId()).orElseThrow().getEmpSequence());
    }

    @Test
    void linkedUserCreationFailureRollsBackEmployeeAndSequence() {
        OrgFixture fixture = seedOrganisation("SF", 3, 5, 10);
        String duplicateEmail = uniqueEmail("duplicate");
        userRepository.saveAndFlush(User.builder()
                .organisation(organisationRepository.findById(fixture.orgId()).orElseThrow())
                .email(duplicateEmail)
                .passwordHash("x")
                .systemRole(User.SystemRole.ORG_ADMIN)
                .build());

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> employeeService.create(createRequest(fixture, duplicateEmail)));

        assertTrue(error.getMessage().contains("Email already registered"));
        assertTrue(employeeRepository.findByOrganisationIdAndEmployeeCode(fixture.orgId(), "SF006").isEmpty());
        assertEquals(0L, employeeRepository.countByOrganisationIdAndDeletedFalse(fixture.orgId()));
        assertEquals(5, organisationRepository.findById(fixture.orgId()).orElseThrow().getEmpSequence());
    }

    @Test
    void employeeLimitValidationStillRejectsCreationBeforeAnyWrites() {
        OrgFixture fixture = seedOrganisation("SL", 3, 0, 1);
        saveEmployee(fixture, "SL001", uniqueEmail("existing"), false);
        String blockedEmail = uniqueEmail("blocked");

        HRMSException error = assertThrows(HRMSException.class,
                () -> employeeService.create(createRequest(fixture, blockedEmail)));

        assertEquals("ORG_EMPLOYEE_LIMIT_EXCEEDED", error.getErrorCode());
        assertEquals(1L, employeeRepository.countByOrganisationIdAndDeletedFalse(fixture.orgId()));
        assertEquals(0, organisationRepository.findById(fixture.orgId()).orElseThrow().getEmpSequence());
        assertTrue(userRepository.findByEmail(blockedEmail).isEmpty());
    }

    @Test
    void createPersistsLinkedUserAndTriggersPostCreateWorkflow() {
        OrgFixture fixture = seedOrganisation("SM", 3, 0, 10);
        String workEmail = uniqueEmail("linked");

        EmployeeResponse response = employeeService.create(createRequest(fixture, workEmail));

        assertEquals("SM001", response.getEmployeeCode());
        assertNotNull(response.getUserId());
        User user = userRepository.findById(response.getUserId()).orElseThrow();
        assertEquals(workEmail, user.getEmail());
        assertEquals("encoded-password", user.getPasswordHash());
        assertEquals(User.SystemRole.EMPLOYEE, user.getSystemRole());
        assertEquals(response.getId(), user.getEmployee().getId());
        assertEquals(fixture.orgId(), user.getOrganisation().getId());
        assertEquals(fixture.roleId(), user.getOrgRole().getId());

        verify(leaveService).initializeLeaveBalancesForEmployee(response.getId(), fixture.orgId(), "LY2026-27");
        verify(employeeGreetingOccasionService).syncEmployee(response.getId());
        verify(notificationEventPublisher).publish(any(NotificationEventData.class));
    }

    private OrgFixture seedOrganisation(String prefix, int padding, int empSequence, int maxEmployees) {
        Organisation organisation = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Employee Create Test " + UUID.randomUUID())
                .empPrefix(prefix)
                .padding(padding)
                .empSequence(empSequence)
                .maxEmployees(maxEmployees)
                .timeZone("UTC")
                .isActive(true)
                .build());
        Role role = roleRepository.saveAndFlush(Role.builder()
                .name("Employee")
                .description("Employee")
                .organisation(organisation)
                .build());
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Engineering")
                .organisation(organisation)
                .build());
        Designation designation = designationRepository.saveAndFlush(Designation.builder()
                .title("Engineer")
                .organisation(organisation)
                .department(department)
                .role(role)
                .build());
        return new OrgFixture(organisation.getId(), role.getId(), designation.getId());
    }

    private void saveEmployee(OrgFixture fixture, String code, String email, boolean deleted) {
        Organisation organisation = organisationRepository.findById(fixture.orgId()).orElseThrow();
        employeeRepository.saveAndFlush(Employee.builder()
                .organisation(organisation)
                .employeeCode(code)
                .firstName("Existing")
                .lastName("Employee")
                .email(email)
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(deleted ? Employee.EmployeeStatus.INACTIVE : Employee.EmployeeStatus.ACTIVE)
                .deleted(deleted)
                .build());
    }

    private EmployeeCreateRequest createRequest(OrgFixture fixture, String workEmail) {
        EmployeeCreateRequest request = new EmployeeCreateRequest();
        request.setOrganisationId(fixture.orgId());
        request.setDesignationId(fixture.designationId());
        request.setFirstName("New");
        request.setLastName("Hire");
        request.setGender("MALE");
        request.setEmploymentType("FULLTIME");
        request.setStatus("ACTIVE");
        request.setDateOfJoining(LocalDate.of(2026, 2, 1));
        request.setWorkEmail(workEmail);
        request.setPassword("Secret@123");
        return request;
    }

    private static String uniqueEmail(String label) {
        return label + "." + UUID.randomUUID() + "@example.test";
    }

    private record OrgFixture(Long orgId, Long roleId, Long designationId) {
    }
}
