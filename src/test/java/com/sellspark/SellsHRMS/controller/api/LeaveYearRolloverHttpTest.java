package com.sellspark.SellsHRMS.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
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
import com.sellspark.SellsHRMS.repository.LeaveTypeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.util.LeaveYearUtil;

/**
 * Runtime verification of the leave year rollover over real HTTP: the application
 * runs on a random port against a disposable in-memory database, an org admin logs
 * in through the real authentication flow (OTP disabled on the test policy), and
 * every rollover endpoint plus the leave balances page and balance refresh API is
 * driven with the session cookie the login returned.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:rolloverhttp;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DAY,MONTH,YEAR",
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
class LeaveYearRolloverHttpTest {

    private static final int LEAVE_YEAR_START_MONTH = 4;

    @LocalServerPort
    private int port;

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
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void rolloverFlowWorksOverHttp() throws Exception {
        LocalDate currentStart = LeaveYearUtil.startForDate(LocalDate.now(), LEAVE_YEAR_START_MONTH);
        String currentYear = LeaveYearUtil.label(currentStart);
        String nextYear = LeaveYearUtil.label(currentStart.plusYears(1));
        String tooFar = LeaveYearUtil.label(currentStart.plusYears(2));

        Organisation org = organisationRepository.saveAndFlush(Organisation.builder()
                .name("Runtime Rollover " + UUID.randomUUID())
                .domain("runtime-" + UUID.randomUUID())
                .timeZone("UTC")
                .isActive(true)
                // Two verified documents satisfy the organisation access gate.
                .isPanVerified(true)
                .isAadharVerified(true)
                .build());
        OrganisationPolicy policy = organisationPolicyRepository.saveAndFlush(OrganisationPolicy.builder()
                .organisation(org)
                .leaveYearStartMonth(LEAVE_YEAR_START_MONTH)
                .financialYearStartMonth(LEAVE_YEAR_START_MONTH)
                .carryForwardEnabled(true)
                .otpLoginEnabled(false)
                .build());

        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("RT-1")
                .firstName("Runtime")
                .lastName("Verifier")
                .email("runtime.employee." + UUID.randomUUID() + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.FULLTIME)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1))
                .build());

        LeaveType annual = leaveTypeRepository.saveAndFlush(LeaveType.builder()
                .organisation(org)
                .name("Earned " + UUID.randomUUID().toString().substring(0, 6))
                .annualLimit(12)
                .accrualRate(0.0)
                .accrualMethod(LeaveType.AccrualMethod.PRO_RATA)
                .carryForwardAllowed(true)
                .carryForwardLimit(5)
                .applicableGender(LeaveType.ApplicableGender.ALL)
                .allowHalfDay(true)
                .requiresApproval(true)
                .availableDuringProbation(true)
                .includeHolidaysInLeave(true)
                .isActive(true)
                .build());
        LeaveType monthly = leaveTypeRepository.saveAndFlush(LeaveType.builder()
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

        String adminEmail = "runtime.admin." + UUID.randomUUID() + "@example.test";
        userRepository.saveAndFlush(User.builder()
                .organisation(org)
                .email(adminEmail)
                .passwordHash(passwordEncoder.encode("Runtime@12345"))
                .systemRole(User.SystemRole.ORG_ADMIN)
                .isActive(true)
                .build());

        String base = "http://localhost:" + port;
        HttpClient anonymous = client();
        HttpClient admin = client();

        // 1. Authentication: the rollover endpoints are not reachable anonymously.
        HttpResponse<String> anonymousYears = get(anonymous, base + "/api/admin/leave/rollover/years");
        assertTrue(anonymousYears.statusCode() == 302 || anonymousYears.statusCode() == 401
                || anonymousYears.statusCode() == 403,
                "anonymous access must not succeed, was " + anonymousYears.statusCode());

        HttpResponse<String> login = postJson(admin, base + "/api/auth/login",
                "{\"email\":\"" + adminEmail + "\",\"password\":\"Runtime@12345\"}");
        assertEquals(200, login.statusCode(), "login failed: " + login.body());
        assertFalse(login.body().contains("otpRequired"), "OTP must be disabled for the test policy");

        // 2. Current and immediately upcoming leave year only.
        HttpResponse<String> yearsResponse = get(admin, base + "/api/admin/leave/rollover/years");
        assertEquals(200, yearsResponse.statusCode());
        JsonNode years = objectMapper.readTree(yearsResponse.body()).path("data");
        assertEquals(2, years.size());
        assertEquals(currentYear, years.get(0).path("leaveYear").asText());
        assertEquals(nextYear, years.get(1).path("leaveYear").asText());
        assertTrue(years.get(0).path("currentYear").asBoolean());
        assertEquals(0, years.get(0).path("initializedRows").asInt());

        // The current year already holds an adjusted, partly availed annual balance.
        // Its closing balance (19.5) is the carry-forward source for the next year and
        // the row itself must survive preparation untouched.
        EmployeeLeaveBalance preserved = balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(employee)
                .leaveType(annual)
                .leaveYear(currentYear)
                .openingBalance(20.0)
                .accrued(0.0)
                .carriedForward(0.0)
                .adjusted(1.5)
                .encashed(0.0)
                .availed(2.0)
                .closingBalance(19.5)
                .build());

        // 3. Preview: carry-forward from the previous year is capped by the limit,
        //    the monthly type is not pre-credited, and nothing is written.
        HttpResponse<String> previewResponse = get(admin,
                base + "/api/admin/leave/rollover/preview?leaveYear=" + nextYear);
        assertEquals(200, previewResponse.statusCode(), previewResponse.body());
        JsonNode plan = objectMapper.readTree(previewResponse.body()).path("data");
        JsonNode annualRow = row(plan, annual.getId());
        assertEquals("READY", annualRow.path("status").asText());
        assertEquals(currentYear, annualRow.path("previousLeaveYear").asText());
        assertEquals(19.5, annualRow.path("previousClosingBalance").asDouble(), 0.0001);
        assertEquals(5.0, annualRow.path("carryForwardAmount").asDouble(), 0.0001);
        assertEquals(12.0, annualRow.path("openingBalance").asDouble(), 0.0001);
        assertEquals(17.0, annualRow.path("projectedClosingBalance").asDouble(), 0.0001);
        JsonNode monthlyRow = row(plan, monthly.getId());
        assertEquals(0.0, monthlyRow.path("openingBalance").asDouble(), 0.0001);
        assertEquals(12.0, monthlyRow.path("expectedAccrual").asDouble(), 0.0001);
        assertEquals(0.0, monthlyRow.path("projectedClosingBalance").asDouble(), 0.0001);
        assertEquals(2, plan.path("summary").path("eligibleRows").asInt());
        assertEquals(5.0, plan.path("summary").path("totalCarryForward").asDouble(), 0.0001);

        assertTrue(nextYearBalances(admin, base, org.getId(), nextYear).isEmpty(),
                "preview must not create balance rows");

        // 4. The balance screen itself renders the prepare entry point.
        HttpResponse<String> page = get(admin, base + "/org/leave-balances");
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Prepare leave year"), "prepare button missing from page");
        assertTrue(page.body().contains("id=\"prepareYear\""), "year select missing from page");
        assertTrue(page.body().contains("id=\"btnConfirmPrepare\""), "confirm button missing from page");
        assertTrue(page.body().contains("js/orgadmin/leave-balances.js"), "page script missing from page");

        // 5. Preparation over HTTP creates only the missing rows.
        HttpResponse<String> prepare = postJson(admin, base + "/api/admin/leave/rollover/prepare",
                "{\"leaveYear\":\"" + nextYear + "\"}");
        assertEquals(200, prepare.statusCode(), prepare.body());
        JsonNode result = objectMapper.readTree(prepare.body()).path("data");
        // One annual and one monthly row for the employee; the current-year row is untouched.
        assertEquals(2, result.path("createdRows").asInt());
        assertEquals(5.0, result.path("totalCarryForward").asDouble(), 0.0001);
        assertTrue(prepare.body().contains("\"success\":true"));

        // 7. Idempotent: a second preparation creates nothing.
        HttpResponse<String> secondPrepare = postJson(admin, base + "/api/admin/leave/rollover/prepare",
                "{\"leaveYear\":\"" + nextYear + "\"}");
        assertEquals(200, secondPrepare.statusCode());
        assertEquals(0, objectMapper.readTree(secondPrepare.body()).path("data").path("createdRows").asInt());

        // 8. Balance refresh API used by the screen shows the prepared row.
        JsonNode refreshed = nextYearBalances(admin, base, org.getId(), nextYear);
        JsonNode refreshedAnnual = null;
        for (JsonNode node : refreshed) {
            if (node.path("leaveTypeId").asLong() == annual.getId()) {
                refreshedAnnual = node;
            }
        }
        assertNotNull(refreshedAnnual, "prepared balance missing from the balance API: " + refreshed);
        assertEquals(5.0, refreshedAnnual.path("carriedForward").asDouble(), 0.0001);
        assertEquals(17.0, refreshedAnnual.path("closingBalance").asDouble(), 0.0001);

        EmployeeLeaveBalance preservedAfter = balanceRepository.findById(preserved.getId()).orElseThrow();
        assertEquals(1.5, preservedAfter.getAdjusted(), 0.0001);
        assertEquals(2.0, preservedAfter.getAvailed(), 0.0001);
        assertEquals(19.5, preservedAfter.getClosingBalance(), 0.0001);

        // 9. Disabled carry-forward: nothing is carried for an employee prepared afterwards.
        Employee second = employeeRepository.saveAndFlush(Employee.builder()
                .organisation(org)
                .employeeCode("RT-2")
                .firstName("Second")
                .lastName("Verifier")
                .email("runtime.second." + UUID.randomUUID() + "@example.test")
                .gender(Employee.Gender.MALE)
                .employmentType(Employee.EmploymentType.CONTRACT)
                .status(Employee.EmployeeStatus.ACTIVE)
                .serviceStage(Employee.ServiceStage.CONFIRMED)
                .dateOfJoining(LocalDate.of(2020, 1, 1))
                .build());
        balanceRepository.saveAndFlush(EmployeeLeaveBalance.builder()
                .organisation(org)
                .employee(second)
                .leaveType(annual)
                .leaveYear(currentYear)
                .openingBalance(20.0)
                .accrued(0.0)
                .carriedForward(0.0)
                .adjusted(0.0)
                .encashed(0.0)
                .availed(0.0)
                .closingBalance(20.0)
                .build());
        policy.setCarryForwardEnabled(false);
        organisationPolicyRepository.saveAndFlush(policy);

        HttpResponse<String> disabledPreview = get(admin,
                base + "/api/admin/leave/rollover/preview?leaveYear=" + nextYear);
        assertEquals(200, disabledPreview.statusCode());
        JsonNode disabledPlan = objectMapper.readTree(disabledPreview.body()).path("data");
        JsonNode secondRow = row(disabledPlan, annual.getId(), second.getId());
        assertEquals(0.0, secondRow.path("carryForwardAmount").asDouble(), 0.0001);
        assertTrue(secondRow.path("carryForwardReason").asText().contains("disabled"),
                secondRow.path("carryForwardReason").asText());
        // Employment type is not an eligibility criterion, so the contract employee is eligible.
        assertEquals("READY", secondRow.path("status").asText());

        // 10. Years beyond the upcoming one are rejected.
        HttpResponse<String> rejected = get(admin,
                base + "/api/admin/leave/rollover/preview?leaveYear=" + tooFar);
        assertTrue(rejected.statusCode() >= 400, "too-far year must be rejected, was "
                + rejected.statusCode());
        assertTrue(rejected.body().contains("current leave year")
                || rejected.body().contains("upcoming"), rejected.body());

        List<EmployeeLeaveBalance> created = balanceRepository
                .findByOrganisationIdAndLeaveYear(org.getId(), nextYear);
        assertTrue(created.stream().anyMatch(b -> b.getEmployee().getId().equals(employee.getId())
                && b.getLeaveType().getId().equals(annual.getId())));
    }

    private JsonNode row(JsonNode plan, Long leaveTypeId) {
        for (JsonNode row : plan.path("rows")) {
            if (row.path("leaveTypeId").asLong() == leaveTypeId) {
                return row;
            }
        }
        throw new AssertionError("No preview row for leave type " + leaveTypeId);
    }

    private JsonNode row(JsonNode plan, Long leaveTypeId, Long employeeId) {
        for (JsonNode row : plan.path("rows")) {
            if (row.path("leaveTypeId").asLong() == leaveTypeId
                    && row.path("employeeId").asLong() == employeeId) {
                return row;
            }
        }
        throw new AssertionError("No preview row for leave type " + leaveTypeId
                + " and employee " + employeeId);
    }

    private JsonNode nextYearBalances(HttpClient client, String base, Long orgId, String leaveYear)
            throws Exception {
        HttpResponse<String> response = get(client,
                base + "/api/leaves/org/" + orgId + "/balances?leaveYear=" + leaveYear);
        assertEquals(200, response.statusCode(), response.body());
        return objectMapper.readTree(response.body()).path("data");
    }

    private HttpClient client() {
        return HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private HttpResponse<String> get(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(HttpClient client, String url, String body) throws Exception {
        String token = xsrfToken(client);
        if (token == null) {
            URI uri = URI.create(url);
            get(client, uri.getScheme() + "://" + uri.getAuthority() + "/login");
            token = xsrfToken(client);
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("X-XSRF-TOKEN", token);
        }
        return client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static CookieManager cookieManager(HttpClient client) {
        return client.cookieHandler()
                .filter(CookieManager.class::isInstance)
                .map(CookieManager.class::cast)
                .orElse(null);
    }

    private static String xsrfToken(HttpClient client) {
        CookieManager cm = cookieManager(client);
        if (cm == null) {
            return null;
        }
        return cm.getCookieStore().getCookies().stream()
                .filter(c -> "XSRF-TOKEN".equals(c.getName()))
                .map(HttpCookie::getValue)
                .findFirst().orElse(null);
    }
}
