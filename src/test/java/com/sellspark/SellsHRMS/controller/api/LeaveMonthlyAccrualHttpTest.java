package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.LeaveType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.LeaveAccrualRunRepository;
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.scheduler.MonthlyLeaveAccrualScheduler;
import com.sellspark.SellsHRMS.util.LeaveYearUtil;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:accrualhttp;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.session.jdbc.initialize-schema=always",
        "greetings.delivery.enabled=false",
        "greetings.delivery.scheduler.enabled=false",
        "app.upload.base-dir=target/runtime-verify",
        "logging.structured.format.console="
})
class LeaveMonthlyAccrualHttpTest {

    private static final int LEAVE_YEAR_START_MONTH = 4;

    @LocalServerPort
    private int port;

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;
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
    private EmployeeLeaveBalanceRepository balanceRepository;
    @Autowired
    private LeaveAccrualRunRepository runRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void adminPreviewAndRunRespectSessionOrgBoundaryAndSafeErrors() throws Exception {
        YearMonth periodMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
        String period = periodMonth.toString();
        String leaveYear = LeaveYearUtil.label(LeaveYearUtil.startForDate(periodMonth.atDay(1), LEAVE_YEAR_START_MONTH));

        assertTrue(applicationContext.getBeansOfType(MonthlyLeaveAccrualScheduler.class).isEmpty(),
                "monthly accrual scheduler must be disabled by default");

        Organisation orgA = saveOrg();
        Organisation orgB = saveOrg();
        Employee employeeA = saveEmployee(orgA);
        Employee employeeB = saveEmployee(orgB);
        LeaveType typeA = saveMonthlyType(orgA);
        LeaveType typeB = saveMonthlyType(orgB);
        EmployeeLeaveBalance balanceA = saveBalance(employeeA, typeA, leaveYear);
        EmployeeLeaveBalance balanceB = saveBalance(employeeB, typeB, leaveYear);
        saveAdmin(orgA, "admin.a");
        saveAdmin(orgB, "admin.b");
        String employeeEmail = saveEmployeeUser(orgA, employeeA);

        String base = "http://localhost:" + port;
        Browser anonymous = new Browser(base);
        Browser adminA = new Browser(base);
        Browser adminB = new Browser(base);
        Browser employee = new Browser(base);

        HttpResponse<String> anonymousPreview = anonymous.get(
                "/api/admin/leave/accruals/preview?period=" + period);
        assertTrue(anonymousPreview.statusCode() == 302 || anonymousPreview.statusCode() == 401
                || anonymousPreview.statusCode() == 403,
                "anonymous access must not succeed, was " + anonymousPreview.statusCode());

        adminA.login("admin.a@example.test", "Runtime@12345");
        adminB.login("admin.b@example.test", "Runtime@12345");
        employee.login(employeeEmail, "Runtime@12345");

        HttpResponse<String> previewA = adminA.get(
                "/api/admin/leave/accruals/preview?period=" + period
                        + "&organisationId=" + orgB.getId());
        assertEquals(200, previewA.statusCode(), previewA.body());
        JsonNode previewData = objectMapper.readTree(previewA.body()).path("data");
        assertEquals(orgA.getId().longValue(), previewData.path("organisationId").asLong());
        assertEquals(period, previewData.path("period").asText());
        assertEquals(leaveYear, previewData.path("leaveYear").asText());
        assertEquals(1, previewData.path("eligibleRowCount").asInt());
        assertEquals(1.0, previewData.path("totalProposedCredit").asDouble(), 0.0001);
        assertEquals(1.0, previewData.path("rows").get(0).path("expectedCredit").asDouble(), 0.0001);
        assertEquals(0, runRepository.count());
        assertEquals(0.0, balanceRepository.findById(balanceA.getId()).orElseThrow().getAccrued(), 0.0001);

        assertSafeBadRequest(adminA.get("/api/admin/leave/accruals/preview"), 400);
        assertSafeBadRequest(adminA.get("/api/admin/leave/accruals/preview?period="
                + periodMonth.plusMonths(1)), 400);
        assertSafeBadRequest(adminA.get("/api/admin/leave/accruals/preview?period="
                + periodMonth.minusMonths(1)), 400);
        assertSafeBadRequest(adminA.get("/api/admin/leave/accruals/preview?period=2026-13"), 400);

        HttpResponse<String> employeePreview = employee.get(
                "/api/admin/leave/accruals/preview?period=" + period);
        assertEquals(403, employeePreview.statusCode());
        HttpResponse<String> employeeRun = employee.postJson(
                "/api/admin/leave/accruals/run", "{\"period\":\"" + period + "\"}");
        assertEquals(403, employeeRun.statusCode());

        HttpResponse<String> runA = adminA.postJson(
                "/api/admin/leave/accruals/run", "{\"period\":\"" + period + "\"}");
        assertEquals(200, runA.statusCode(), runA.body());
        JsonNode runResult = objectMapper.readTree(runA.body()).path("data");
        assertEquals("COMPLETED", runResult.path("outcome").asText());
        assertEquals("MANUAL", runResult.path("triggerSource").asText());
        assertEquals(orgA.getId().longValue(), runResult.path("organisationId").asLong());
        assertEquals(1, runResult.path("creditedRowCount").asInt());
        assertEquals(1.0, runResult.path("totalCredited").asDouble(), 0.0001);

        EmployeeLeaveBalance updatedA = balanceRepository.findById(balanceA.getId()).orElseThrow();
        assertEquals(1.0, updatedA.getAccrued(), 0.0001);
        assertEquals(1.0, updatedA.getClosingBalance(), 0.0001);
        EmployeeLeaveBalance untouchedB = balanceRepository.findById(balanceB.getId()).orElseThrow();
        assertEquals(0.0, untouchedB.getAccrued(), 0.0001);
        assertEquals(0.0, untouchedB.getClosingBalance(), 0.0001);

        HttpResponse<String> duplicateRunA = adminA.postJson(
                "/api/admin/leave/accruals/run", "{\"period\":\"" + period + "\"}");
        assertEquals(200, duplicateRunA.statusCode(), duplicateRunA.body());
        assertEquals("ALREADY_COMPLETED",
                objectMapper.readTree(duplicateRunA.body()).path("data").path("outcome").asText());
        assertEquals(1, runRepository.count());
        assertEquals(1.0, balanceRepository.findById(balanceA.getId()).orElseThrow().getAccrued(), 0.0001);

        HttpResponse<String> runB = adminB.postJson(
                "/api/admin/leave/accruals/run", "{\"period\":\"" + period + "\"}");
        assertEquals(200, runB.statusCode(), runB.body());
        assertEquals(orgB.getId().longValue(),
                objectMapper.readTree(runB.body()).path("data").path("organisationId").asLong());
        assertEquals(1.0, balanceRepository.findById(balanceB.getId()).orElseThrow().getAccrued(), 0.0001);
        assertEquals(1.0, balanceRepository.findById(balanceA.getId()).orElseThrow().getAccrued(), 0.0001);
    }

    private void assertSafeBadRequest(HttpResponse<String> response, int expectedStatus) {
        assertEquals(expectedStatus, response.statusCode(), response.body());
        assertFalse(response.body().contains("Exception"), response.body());
        assertFalse(response.body().contains("at com."), response.body());
    }

    private final class Browser {
        private final String base;
        private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        private final HttpClient http = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        private Browser(String base) {
            this.base = base;
        }

        void login(String email, String password) throws Exception {
            HttpResponse<String> login = postJson("/api/auth/login",
                    "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
            assertEquals(200, login.statusCode(), "login failed: " + login.body());
            assertFalse(login.body().contains("otpRequired"), "OTP must be disabled for the test policy");
        }

        HttpResponse<String> get(String path) throws Exception {
            return http.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> postJson(String path, String body) throws Exception {
            String token = xsrfToken();
            if (token == null) {
                get("/login");
                token = xsrfToken();
            }
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                    .header("Content-Type", "application/json");
            if (token != null) {
                request.header("X-XSRF-TOKEN", token);
            }
            return http.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        private String xsrfToken() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> "XSRF-TOKEN".equals(cookie.getName()))
                    .map(java.net.HttpCookie::getValue)
                    .findFirst().orElse(null);
        }
    }

    private Organisation saveOrg() {
        Organisation org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Accrual HTTP " + UUID.randomUUID())
                .domain("accrual-" + UUID.randomUUID())
                .timeZone("UTC")
                .isActive(true)
                .isPanVerified(true)
                .isAadharVerified(true)
                .build());
        organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(LEAVE_YEAR_START_MONTH)
                .financialYearStartMonth(LEAVE_YEAR_START_MONTH)
                .carryForwardEnabled(true)
                .otpLoginEnabled(false)
                .build());
        return org;
    }

    private Employee saveEmployee(Organisation org) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("RT-" + suffix)
                .firstName("Runtime")
                .lastName("Verifier")
                .email("runtime.employee." + UUID.randomUUID() + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1))
                .build());
    }

    private LeaveType saveMonthlyType(Organisation org) {
        return leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .organisation(org)
                .name("Monthly " + UUID.randomUUID().toString().substring(0, 6))
                .annualLimit(12)
                .accrualRate(1.0)
                .accrualMethod(LeaveType.AccrualMethod.MONTHLY)
                .carryForwardAllowed(false)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .allowHalfDay(true)
                .requiresApproval(true)
                .availableDuringProbation(true)
                .includeHolidaysInLeave(true)
                .isActive(true)
                .build());
    }

    private EmployeeLeaveBalance saveBalance(Employee employee, LeaveType type, String leaveYear) {
        return balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(employee.getOrganisation())
                .employee(employee)
                .leaveType(type)
                .leaveYear(leaveYear)
                .openingBalance(0.0)
                .accrued(0.0)
                .carriedForward(0.0)
                .adjusted(0.0)
                .encashed(0.0)
                .availed(0.0)
                .closingBalance(0.0)
                .balanceStatus(EmployeeLeaveBalance.BalanceStatus.ACTIVE)
                .build());
    }

    private void saveAdmin(Organisation org, String prefix) {
        userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email(prefix + "@example.test")
                .passwordHash(passwordEncoder.encode("Runtime@12345"))
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build());
    }

    private String saveEmployeeUser(Organisation org, Employee employee) {
        String email = "runtime.employee.user." + UUID.randomUUID() + "@example.test";
        userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .employee(employee)
                .email(email)
                .passwordHash(passwordEncoder.encode("Runtime@12345"))
                .systemRole(User.SystemRole.EMPLOYEE)
                .isActive(true)
                .build());
        return email;
    }
}
