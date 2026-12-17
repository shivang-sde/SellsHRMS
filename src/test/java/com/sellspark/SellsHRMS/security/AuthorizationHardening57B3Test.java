package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationDTO;
import com.sellspark.SellsHRMS.dto.users.AdminResetPasswordRequest;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.DepartmentRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.dto.mapper.DtoMapper;
import com.sellspark.SellsHRMS.service.OrganisationModuleService;
import com.sellspark.SellsHRMS.service.OrganisationPolicyService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.impl.OrganisationServiceImpl;
import com.sellspark.SellsHRMS.service.impl.UserServiceImpl;

/**
 * Phase 5.7-B3 authorization tests (service level, mocks).
 * Database tenant-isolation and rollback evidence is in
 * AuthorizationHardening57B3MySqlTest (disposable MySQL only).
 * Passwords below are test-only placeholders.
 */
class AuthorizationHardening57B3Test {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final String oldHash = encoder.encode("OldPass1!");
    private final String newPassword = "NewPass123!";

    private Organisation orgA;
    private Organisation orgB;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        orgA = Organisation.builder().id(10L).name("Org A").empPrefix("A10").domain("a.example.test").isActive(true).build();
        orgB = Organisation.builder().id(20L).name("Org B").empPrefix("B20").domain("b.example.test").isActive(true).build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private UserPrincipal principal(Long id, String email, String systemRole, Long orgId, String... authorities) {
        List<SimpleGrantedAuthority> auths = new java.util.ArrayList<>();
        for (String a : authorities) {
            auths.add(new SimpleGrantedAuthority(a));
        }
        return UserPrincipal.builder()
                .id(id).email(email).systemRole(systemRole).organisationId(orgId)
                .authorities(auths).permissions(Set.of(authorities)).active(true).build();
    }

    private void loginAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private User targetUser(Long id, String email, Organisation org) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setPasswordHash(oldHash);
        user.setOrganisation(org);
        user.setSystemRole(User.SystemRole.EMPLOYEE);
        user.setIsActive(true);
        return user;
    }

    private UserServiceImpl userService(UserRepository users) {
        return new UserServiceImpl(users, mock(EmployeeRepository.class), mock(RoleRepository.class),
                mock(OrganisationRepository.class), encoder);
    }

    // ---------- Task A: administrative password reset ----------

    @Test
    void anonymousResetRejectedAndPasswordUntouched() {
        UserRepository users = mock(UserRepository.class);
        UserServiceImpl service = userService(users);
        // No login at all.
        assertThatThrownBy(() -> service.adminResetPassword(5L, newPassword))
                .isInstanceOf(AccessDeniedException.class);
        verify(users, never()).save(any(User.class));
    }

    @Test
    void ordinaryEmployeeCannotResetAnotherUsersPassword() {
        UserRepository users = mock(UserRepository.class);
        loginAs(principal(1L, "emp@example.test", "EMPLOYEE", 10L, "EMPLOYEE"));
        UserServiceImpl service = userService(users);
        assertThatThrownBy(() -> service.adminResetPassword(5L, newPassword))
                .isInstanceOf(AccessDeniedException.class);
        verify(users, never()).save(any(User.class));
    }

    @Test
    void accountantCannotResetPassword() {
        UserRepository users = mock(UserRepository.class);
        loginAs(principal(2L, "acc@example.test", "ACCOUNTANT", 10L, "ACCOUNTANT"));
        UserServiceImpl service = userService(users);
        assertThatThrownBy(() -> service.adminResetPassword(5L, newPassword))
                .isInstanceOf(AccessDeniedException.class);
        verify(users, never()).save(any(User.class));
    }

    @Test
    void orgAdminResetsUserInOwnOrganisation() {
        UserRepository users = mock(UserRepository.class);
        User target = targetUser(5L, "target@example.test", orgA);
        when(users.findById(5L)).thenReturn(Optional.of(target));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        loginAs(principal(3L, "admin-a@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN"));

        userService(users).adminResetPassword(5L, newPassword);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo(newPassword);
        assertThat(encoder.matches(newPassword, saved.getValue().getPasswordHash())).isTrue();
        assertThat(encoder.matches("OldPass1!", saved.getValue().getPasswordHash())).isFalse();
        assertThat(saved.getValue().getChangePasswordDate()).isNotNull();
    }

    @Test
    void orgAdminCannotResetUserInAnotherOrganisation() {
        UserRepository users = mock(UserRepository.class);
        User target = targetUser(5L, "target@example.test", orgB);
        when(users.findById(5L)).thenReturn(Optional.of(target));
        loginAs(principal(3L, "admin-a@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN"));

        assertThatThrownBy(() -> userService(users).adminResetPassword(5L, newPassword))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied");
        verify(users, never()).save(any(User.class));
        assertThat(target.getPasswordHash()).isEqualTo(oldHash);
    }

    @Test
    void orgAdminGetsSameErrorForMissingTargetAsForForeignTarget() {
        // No account-existence leak: a missing id and a foreign-org id look the same.
        UserRepository users = mock(UserRepository.class);
        when(users.findById(999L)).thenReturn(Optional.empty());
        loginAs(principal(3L, "admin-a@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN"));

        assertThatThrownBy(() -> userService(users).adminResetPassword(999L, newPassword))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied");
        verify(users, never()).save(any(User.class));
    }

    @Test
    void superAdminResetsUserInAnyOrganisation() {
        UserRepository users = mock(UserRepository.class);
        User target = targetUser(5L, "target@example.test", orgB);
        when(users.findById(5L)).thenReturn(Optional.of(target));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        loginAs(principal(9L, "root@example.test", "SUPER_ADMIN", 1L, "SUPER_ADMIN"));

        userService(users).adminResetPassword(5L, newPassword);

        assertThat(encoder.matches(newPassword, target.getPasswordHash())).isTrue();
    }

    @Test
    void userAdminPermissionUserResetsOnlyOwnOrganisation() {
        // The employee-list UI already shows Reset for ORG_ADMIN or USER_ADMIN.
        UserRepository users = mock(UserRepository.class);
        User inA = targetUser(5L, "in-a@example.test", orgA);
        User inB = targetUser(6L, "in-b@example.test", orgB);
        when(users.findById(5L)).thenReturn(Optional.of(inA));
        when(users.findById(6L)).thenReturn(Optional.of(inB));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        loginAs(principal(4L, "hr@example.test", "EMPLOYEE", 10L, "EMPLOYEE", "USER_ADMIN"));

        UserServiceImpl service = userService(users);
        service.adminResetPassword(5L, newPassword);
        assertThat(encoder.matches(newPassword, inA.getPasswordHash())).isTrue();

        assertThatThrownBy(() -> service.adminResetPassword(6L, newPassword))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(inB.getPasswordHash()).isEqualTo(oldHash);
    }

    @Test
    void callerCannotSupplyOrganisationOrRoleInResetRequest() throws Exception {
        // The request DTO carries only userId + newPassword. There is no field
        // a caller can use to claim another organisation or role.
        var fields = AdminResetPasswordRequest.class.getDeclaredFields();
        assertThat(fields).extracting(java.lang.reflect.Field::getName)
                .containsExactlyInAnyOrder("userId", "newPassword");
    }

    @Test
    void deniedResetErrorDoesNotContainPassword() {
        UserRepository users = mock(UserRepository.class);
        loginAs(principal(1L, "emp@example.test", "EMPLOYEE", 10L, "EMPLOYEE"));
        assertThatThrownBy(() -> userService(users).adminResetPassword(5L, newPassword))
                .hasMessageNotContaining(newPassword);
    }

    // ---------- Task B: organisation creation ----------

    private OrganisationServiceImpl orgService(OrganisationRepository orgs, UserService users,
            OrganisationAdminRepository admins, DtoMapper mapper) {
        return new OrganisationServiceImpl(mock(OrganisationModuleService.class), orgs,
                mock(EmployeeRepository.class), mock(DepartmentRepository.class), admins, mapper,
                users, mock(OrganisationPolicyService.class));
    }

    private OrganisationDTO createDto() {
        OrganisationDTO dto = new OrganisationDTO();
        dto.setName("New Org");
        dto.setDomain("new.example.test");
        dto.setPrefix("NEW1");
        dto.setAdminEmail("new-admin@example.test");
        dto.setAdminPassword("AdminPass1!");
        dto.setAdminFullName("New Admin");
        return dto;
    }

    private void stubSuccessfulProvisioning(OrganisationRepository orgs, UserService users,
            OrganisationAdminRepository admins, DtoMapper mapper) {
        when(mapper.toOrganisationEntity(any())).thenAnswer(inv -> {
            Organisation o = new Organisation();
            o.setName("New Org");
            return o;
        });
        when(orgs.save(any(Organisation.class))).thenAnswer(inv -> {
            Organisation o = inv.getArgument(0);
            if (o.getId() == null) {
                o.setId(99L);
            }
            return o;
        });
        User created = new User();
        created.setEmail("new-admin@example.test");
        when(users.createUser(any(), any(), any(), any(), anyLong())).thenReturn(created);
        when(mapper.toAdminEntity(any())).thenAnswer(inv -> {
            OrganisationAdmin a = new OrganisationAdmin();
            a.setEmail("new-admin@example.test");
            a.setFullName("New Admin");
            return a;
        });
        when(admins.findByOrganisation_Id(99L)).thenReturn(null);
    }

    @Test
    void employeeCannotCreateOrganisation() {
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        OrganisationServiceImpl service = orgService(orgs, users,
                mock(OrganisationAdminRepository.class), mock(DtoMapper.class));
        loginAs(principal(1L, "emp@example.test", "EMPLOYEE", 10L, "EMPLOYEE"));

        assertThatThrownBy(() -> service.create(createDto()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.createBySuperAdmin(createDto()))
                .isInstanceOf(AccessDeniedException.class);
        verify(orgs, never()).save(any(Organisation.class));
        verify(users, never()).createUser(any(), any(), any(), any(), any());
    }

    @Test
    void orgAdminCannotCreateAnotherOrganisation() {
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        OrganisationServiceImpl service = orgService(orgs, users,
                mock(OrganisationAdminRepository.class), mock(DtoMapper.class));
        loginAs(principal(3L, "admin-a@example.test", "ORG_ADMIN", 10L, "ORG_ADMIN"));

        assertThatThrownBy(() -> service.create(createDto()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.createBySuperAdmin(createDto()))
                .isInstanceOf(AccessDeniedException.class);
        verify(orgs, never()).save(any(Organisation.class));
    }

    @Test
    void superAdminCreatesOrganisationWithLinkedFirstAdmin() {
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        OrganisationAdminRepository admins = mock(OrganisationAdminRepository.class);
        DtoMapper mapper = mock(DtoMapper.class);
        stubSuccessfulProvisioning(orgs, users, admins, mapper);
        OrganisationServiceImpl service = orgService(orgs, users, admins, mapper);
        loginAs(principal(9L, "root@example.test", "SUPER_ADMIN", 1L, "SUPER_ADMIN"));

        OrganisationDTO saved = service.create(createDto());

        assertThat(saved.getId()).isEqualTo(99L);
        // First admin is always created as ORG_ADMIN of the NEW organisation.
        // The DTO has no role field to override this.
        verify(users).createUser("new-admin@example.test", "AdminPass1!", "ORG_ADMIN", "ORG_ADMIN", 99L);
    }

    @Test
    void createBySuperAdminRejectsAnonymousCaller() {
        OrganisationServiceImpl service = orgService(mock(OrganisationRepository.class),
                mock(UserService.class), mock(OrganisationAdminRepository.class), mock(DtoMapper.class));
        // No login.
        assertThatThrownBy(() -> service.createBySuperAdmin(createDto()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void anonymousCreatePassesOnlyForPublicOnboardingPath() {
        // POST /api/public/onboard is the intentional anonymous entry point and
        // calls OrganisationService.create. The service therefore allows an
        // anonymous caller; the authenticated create endpoints reject
        // anonymous callers at the filter chain and with @PreAuthorize (see
        // AuthorizationHardening57B3HttpTest).
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        OrganisationAdminRepository admins = mock(OrganisationAdminRepository.class);
        DtoMapper mapper = mock(DtoMapper.class);
        stubSuccessfulProvisioning(orgs, users, admins, mapper);
        OrganisationServiceImpl service = orgService(orgs, users, admins, mapper);

        OrganisationDTO saved = service.create(createDto());
        assertThat(saved.getId()).isEqualTo(99L);
    }

    @Test
    void failedUserProvisioningStopsOrganisationCreation() {
        OrganisationRepository orgs = mock(OrganisationRepository.class);
        UserService users = mock(UserService.class);
        OrganisationAdminRepository admins = mock(OrganisationAdminRepository.class);
        DtoMapper mapper = mock(DtoMapper.class);
        when(mapper.toOrganisationEntity(any())).thenAnswer(inv -> new Organisation());
        when(orgs.save(any(Organisation.class))).thenAnswer(inv -> {
            Organisation o = inv.getArgument(0);
            o.setId(99L);
            return o;
        });
        when(users.createUser(any(), any(), any(), any(), anyLong()))
                .thenThrow(new RuntimeException("Email already registered"));
        OrganisationServiceImpl service = orgService(orgs, users, admins, mapper);
        loginAs(principal(9L, "root@example.test", "SUPER_ADMIN", 1L, "SUPER_ADMIN"));

        // The exception propagates out of the transactional service method, so
        // the surrounding transaction rolls the organisation row back too.
        // Database-level rollback evidence: AuthorizationHardening57B3MySqlTest.
        assertThatThrownBy(() -> service.createBySuperAdmin(createDto()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Email already registered");
        verify(admins, never()).save(any(OrganisationAdmin.class));
    }
}
