package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import com.sellspark.SellsHRMS.controller.api.AuthRestController;
import com.sellspark.SellsHRMS.dto.LoginRequest;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.SuperAdmin;
import com.sellspark.SellsHRMS.exception.BootstrapRequestInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenUnavailableException;
import com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.SuperAdminRepository;
import com.sellspark.SellsHRMS.service.SuperAdminService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.impl.SuperAdminServiceImpl;

/**
 * Phase 5.7-B2 unit + controller tests for the approved Option A bootstrap.
 * Database locking and rollback are covered by FirstAdminBootstrapMySqlTest
 * (runs only against a disposable MySQL supplied by environment).
 * Token values here are test-only placeholders, never real secrets.
 */
class FirstSuperAdminBootstrapTest {

    private static final String CONFIGURED = "test-configured-bootstrap-token-value";
    private static final String WRONG = "test-wrong-token-value";

    private SuperAdminServiceImpl serviceWithToken(String configuredToken,
            SuperAdminRepository superAdmins, OrganisationRepository orgs, UserService users) {
        SuperAdminServiceImpl service = new SuperAdminServiceImpl(superAdmins, orgs, users);
        ReflectionTestUtils.setField(service, "bootstrapToken", configuredToken);
        return service;
    }

    // 1. Valid token creates the first super admin (lock acquired first).
    @Test
    void validTokenCreatesFirstSuperAdmin() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        when(orgs.findByIdForUpdate(1L)).thenReturn(Optional.of(new Organisation()));
        when(superAdmins.count()).thenReturn(0L);
        when(superAdmins.save(any(SuperAdmin.class))).thenAnswer(inv -> inv.getArgument(0));

        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);
        SuperAdmin created = service.createFirstSuperAdmin("first@example.com", "pw", CONFIGURED);

        assertThat(created.getEmail()).isEqualTo("first@example.com");
        verify(orgs).findByIdForUpdate(1L);
        verify(users).createUser("first@example.com", "pw", "SUPER_ADMIN", "SUPER_ADMIN", 1L);
        verify(superAdmins).save(any(SuperAdmin.class));
    }

    // 2. Missing token is rejected before any lock or creation.
    @Test
    void missingTokenRejected() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);

        assertThatThrownBy(() -> service.createFirstSuperAdmin("a@example.com", "pw", null))
                .isInstanceOf(BootstrapTokenInvalidException.class);
        assertThatThrownBy(() -> service.createFirstSuperAdmin("a@example.com", "pw", "  "))
                .isInstanceOf(BootstrapTokenInvalidException.class);
        verify(orgs, never()).findByIdForUpdate(any());
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    // 3. Invalid token is rejected; token material is not in the message.
    @Test
    void invalidTokenRejectedWithoutLeakingToken() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);

        assertThatThrownBy(() -> service.createFirstSuperAdmin("a@example.com", "pw", WRONG))
                .isInstanceOf(BootstrapTokenInvalidException.class)
                .hasMessageNotContaining(WRONG)
                .hasMessageNotContaining(CONFIGURED);
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    // 4. Empty/missing server configuration fails closed, even with a token supplied.
    @Test
    void emptyServerConfigurationFailsClosed() {
        for (String configured : new String[] { null, "", "   " }) {
            SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
            OrganisationRepository orgs = mock(OrganisationRepository.class);
            UserService users = mock(UserService.class);
            SuperAdminServiceImpl service = serviceWithToken(configured, superAdmins, orgs, users);

            assertThatThrownBy(() -> service.createFirstSuperAdmin("a@example.com", "pw", CONFIGURED))
                    .isInstanceOf(BootstrapTokenUnavailableException.class);
            verify(users, never()).createUser(any(), any(), any(), any(), any());
        }
    }

    // 5. Second creation rejected even with a valid token.
    @Test
    void secondCreationRejectedWithValidToken() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        when(orgs.findByIdForUpdate(1L)).thenReturn(Optional.of(new Organisation()));
        when(superAdmins.count()).thenReturn(1L);

        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);
        assertThatThrownBy(() -> service.createFirstSuperAdmin("second@example.com", "pw", CONFIGURED))
                .isInstanceOf(SuperAdminAlreadyExistsException.class);
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    // 6. Second creation rejected when the token is missing (token check first).
    @Test
    void secondCreationRejectedWhenTokenMissing() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        when(superAdmins.count()).thenReturn(1L);

        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);
        assertThatThrownBy(() -> service.createFirstSuperAdmin("second@example.com", "pw", null))
                .isInstanceOf(BootstrapTokenInvalidException.class);
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    // 10. Existing internal create() behaviour: blocked once one exists,
    //     and creates normally when none exists (authorised internal flow).
    @Test
    void internalCreateKeepsB1Behaviour() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        when(superAdmins.count()).thenReturn(0L);
        when(superAdmins.save(any(SuperAdmin.class))).thenAnswer(inv -> inv.getArgument(0));

        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);
        SuperAdmin created = service.create("internal@example.com", "pw");
        assertThat(created.getEmail()).isEqualTo("internal@example.com");
        verify(users).createUser(eq("internal@example.com"), eq("pw"),
                eq("SUPER_ADMIN"), eq("SUPER_ADMIN"), eq(1L));
    }

    // Controller mapping: 401 invalid, 503 unavailable, 403 already exists,
    // and no response body contains any token value (test 9).
    @Test
    void controllerMapsErrorsSafely() {
        assertController(BootstrapTokenInvalidException.class, 401, null, WRONG);
        assertController(BootstrapTokenUnavailableException.class, 503, null, WRONG);
        assertController(SuperAdminAlreadyExistsException.class, 403, CONFIGURED, WRONG);
    }

    private void assertController(Class<? extends RuntimeException> thrown, int expectedStatus,
            String suppliedToken, String... forbiddenValues) {
        SuperAdminService superAdminService = mock(SuperAdminService.class);
        org.mockito.Mockito.when(superAdminService.createFirstSuperAdmin(any(), any(), any()))
                .thenThrow(thrown);
        AuthRestController controller = new AuthRestController(
                null, superAdminService, null, null, null, null);
        LoginRequest request = new LoginRequest();
        request.setEmail("first@example.com");
        request.setPassword("pw");

        ResponseEntity<?> response = controller.registerSuperAdmin(suppliedToken, request);

        assertThat(response.getStatusCode().value()).isEqualTo(expectedStatus);
        String body = String.valueOf(response.getBody());
        for (String forbidden : forbiddenValues) {
            assertThat(body).doesNotContain(forbidden);
        }
        assertThat(body).doesNotContain(CONFIGURED);
    }

    // Controller success body carries no token and no user object dump.
    @Test
    void controllerSuccessBodyHasNoToken() {
        SuperAdminService superAdminService = mock(SuperAdminService.class);
        SuperAdmin created = new SuperAdmin();
        created.setEmail("first@example.com");
        org.mockito.Mockito.when(superAdminService.createFirstSuperAdmin(any(), any(), any()))
                .thenReturn(created);
        AuthRestController controller = new AuthRestController(
                null, superAdminService, null, null, null, null);
        LoginRequest request = new LoginRequest();
        request.setEmail("first@example.com");
        request.setPassword("pw");

        ResponseEntity<?> response = controller.registerSuperAdmin(CONFIGURED, request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(String.valueOf(response.getBody()))
                .doesNotContain(CONFIGURED)
                .doesNotContain("passwordHash");
    }

    // 11. Public registration page: no form, no token field, no bootstrap call.
    @Test
    void registerPageIsClosedAndTokenFree() throws Exception {
        Path jsp = Path.of("src/main/webapp/WEB-INF/views/auth/register.jsp");
        String content = Files.readString(jsp);
        assertThat(content).contains("Registration Closed");
        assertThat(content).doesNotContain("<form");
        assertThat(content).doesNotContain("register-superadmin");
        assertThat(content).doesNotContain("Bootstrap-Token");
        assertThat(content).doesNotContain("type=\"password\"");
    }

    // Phase 5.7-B4-R1 regression: valid token but blank email/password must
    // be refused before any lock or creation (empty password was accepted
    // and stored as a guessable credential before this fix).
    @Test
    void blankEmailOrPasswordRejectedBeforeCreation() {
        SuperAdminRepository superAdmins = mock(SuperAdminRepository.class);
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        SuperAdminServiceImpl service = serviceWithToken(CONFIGURED, superAdmins, orgs, users);

        String[][] invalid = {
            { null, "pw" }, { "", "pw" }, { "   ", "pw" },
            { "a@example.com", null }, { "a@example.com", "" }, { "a@example.com", "   " }
        };
        for (String[] pair : invalid) {
            assertThatThrownBy(() -> service.createFirstSuperAdmin(pair[0], pair[1], CONFIGURED))
                    .isInstanceOf(BootstrapRequestInvalidException.class);
        }
        verify(orgs, never()).findByIdForUpdate(any());
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    // Controller maps the invalid-request refusal to 400 with no leakage.
    @Test
    void controllerMapsInvalidRequestTo400() {
        assertController(BootstrapRequestInvalidException.class, 400, CONFIGURED, WRONG);
    }

    // 12. No alternate public creation path: the only live HTTP caller of
    // first-admin creation is the token-guarded endpoint; check the service
    // interface keeps the unguarded-looking internal create guarded by count.
    // (Verified by source scan: SuperAdminServiceImpl.create rechecks count.)
    @Test
    void internalCreateIsGuardedInSource() throws Exception {
        Path impl = Path.of("src/main/java/com/sellspark/SellsHRMS/service/impl/SuperAdminServiceImpl.java");
        String source = Files.readString(impl);
        assertThat(source).contains("superAdminRepository.count() > 0");
        assertThat(source).contains("findByIdForUpdate");
        assertThat(source).doesNotContain("System.out.println");
    }
}
