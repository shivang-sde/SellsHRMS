package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.Commit;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.support.TransactionTemplate;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.organisation.OrganisationDTO;
import com.sellspark.SellsHRMS.entity.Module;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.entity.Role;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.repository.ModuleRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.service.OrganisationService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.impl.OrganisationModuleServiceImpl;
import com.sellspark.SellsHRMS.service.impl.OrganisationPolicyServiceImpl;
import com.sellspark.SellsHRMS.service.impl.OrganisationServiceImpl;
import com.sellspark.SellsHRMS.service.impl.UserServiceImpl;
import com.sellspark.SellsHRMS.dto.mapper.DtoMapper;
import com.sellspark.SellsHRMS.validator.OrganisationPolicyValidator;
import com.sellspark.SellsHRMS.repository.OrganisationPolicyRepository;
import com.sellspark.SellsHRMS.repository.OrganisationModuleRepository;
import com.sellspark.SellsHRMS.repository.PermissionRepository;
import com.sellspark.SellsHRMS.notification.repository.OrganisationEmailConfigRepository;

/**
 * Phase 5.7-B3 database tests against a DISPOSABLE MySQL only. Runs only
 * when AUTHZ_TEST_DB_URL is set. Uses ddl-auto=create-drop on reserved
 * tables only; Flyway is disabled. Proves real tenant isolation for
 * admin-reset-password and real rollback for organisation creation.
 * The disposable container is created and removed by the operator; the
 * shared local database is never used.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${AUTHZ_TEST_DB_URL}",
        "spring.datasource.username=${AUTHZ_TEST_DB_USER}",
        "spring.datasource.password=${AUTHZ_TEST_DB_PASSWORD}",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "notification.encryption.key=${AUTHZ_TEST_ENC_KEY:0123456789abcdef0123456789abcdef}"
})
@EnabledIfEnvironmentVariable(named = "AUTHZ_TEST_DB_URL", matches = ".*")
@Import({ OrganisationServiceImpl.class, OrganisationModuleServiceImpl.class,
        OrganisationPolicyServiceImpl.class, UserServiceImpl.class, DtoMapper.class, AesEncryptionUtil.class,
        OrganisationPolicyValidator.class,
        AuthorizationHardening57B3MySqlTest.AuthzTestConfig.class })
class AuthorizationHardening57B3MySqlTest {

    @TestConfiguration
    static class AuthzTestConfig {
        @Bean
        PasswordEncoder authzTestPasswordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Autowired
    private OrganisationService organisationService;
    @Autowired
    private UserService userService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private OrganisationAdminRepository orgAdminRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private ModuleRepository moduleRepository;
    @Autowired
    private OrganisationModuleRepository organisationModuleRepository;
    @Autowired
    private OrganisationPolicyRepository organisationPolicyRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PermissionRepository permissionRepository;
    @Autowired
    private OrganisationEmailConfigRepository emailConfigRepository;

    private Organisation rootOrg;
    private Organisation orgA;
    private Organisation orgB;
    private User rootUser;
    private User adminA;
    private User targetB;
    private String oldHash;

    @BeforeEach
    void seed() {
        SecurityContextHolder.clearContext();
        jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 0");
        transactionTemplate.execute(status -> {
            for (String table : List.of("tbl_organisation_policy", "tbl_organisation_module", "tbl_org_admin",
                    "tbl_user", "tbl_employee", "tbl_role_permission", "tbl_role", "tbl_permission",
                    "tbl_module", "tbl_organisation")) {
                try {
                    jdbcTemplate.execute("TRUNCATE TABLE " + table);
                } catch (RuntimeException ignored) {
                    // table may not exist on a fresh create-drop; skipped
                }
            }
            return null;
        });
        jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 1");

        oldHash = passwordEncoder.encode("OldPass1!");

        rootOrg = transactionTemplate.execute(status -> {
            Organisation root = organisationRepository.save(Organisation.builder()
                    .name("Root Organisation").empPrefix("ROOT").domain("root.localtest").isActive(true).build());
            // RoleSeeder normally creates the SUPER_ADMIN and ORG_ADMIN roles on
            // the root org; UserServiceImpl looks ORG_ADMIN up there.
            roleRepository.save(Role.builder().name("SUPER_ADMIN").organisation(root).isActive(true).build());
            roleRepository.save(Role.builder().name("ORG_ADMIN").organisation(root).isActive(true).build());
            return root;
        });
        assertThat(rootOrg.getId()).isEqualTo(1L);

        orgA = transactionTemplate.execute(status -> organisationRepository.save(Organisation.builder()
                .name("Org A").empPrefix("ORGA").domain("a.localtest").isActive(true).build()));
        orgB = transactionTemplate.execute(status -> organisationRepository.save(Organisation.builder()
                .name("Org B").empPrefix("ORGB").domain("b.localtest").isActive(true).build()));

        moduleRepository.save(Module.builder().code("EMPLOYEE").name("Employee").build());

        rootUser = transactionTemplate.execute(status -> {
            User u = new User();
            u.setEmail("root@example.test");
            u.setPasswordHash(oldHash);
            u.setSystemRole(User.SystemRole.SUPER_ADMIN);
            u.setOrganisation(rootOrg);
            u.setIsActive(true);
            return userRepository.save(u);
        });

        adminA = transactionTemplate.execute(status -> {
            User u = new User();
            u.setEmail("admin-a@example.test");
            u.setPasswordHash(oldHash);
            u.setSystemRole(User.SystemRole.ORG_ADMIN);
            u.setOrganisation(orgA);
            u.setIsActive(true);
            return userRepository.save(u);
        });

        targetB = transactionTemplate.execute(status -> {
            User u = new User();
            u.setEmail("target-b@example.test");
            u.setPasswordHash(oldHash);
            u.setSystemRole(User.SystemRole.EMPLOYEE);
            u.setOrganisation(orgB);
            u.setIsActive(true);
            return userRepository.save(u);
        });
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private UserPrincipal principal(User user, String... authorities) {
        List<SimpleGrantedAuthority> auths = new java.util.ArrayList<>();
        for (String a : authorities) {
            auths.add(new SimpleGrantedAuthority(a));
        }
        return UserPrincipal.builder()
                .id(user.getId()).email(user.getEmail())
                .systemRole(user.getSystemRole().name())
                .organisationId(user.getOrganisation().getId())
                .authorities(auths).permissions(Set.of(authorities)).active(true).build();
    }

    private void loginAs(UserPrincipal p) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    // 1) ORG_ADMIN of org A cannot reset a user in org B. Password unchanged.
    @Test
    @Commit
    void orgAdminCannotResetForeignOrgUserInDatabase() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        loginAs(principal(adminA, "ORG_ADMIN"));

        assertThatThrownBy(() -> userService.adminResetPassword(targetB.getId(), "NewPass123!"))
                .isInstanceOf(AccessDeniedException.class);
        clear();

        User after = userRepository.findById(targetB.getId()).orElseThrow();
        assertThat(after.getPasswordHash()).isEqualTo(oldHash);
        TestTransaction.start();
    }

    // 2) SUPER_ADMIN can reset a user in any organisation. Password encoded.
    @Test
    @Commit
    void superAdminResetInDatabase() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        loginAs(principal(rootUser, "SUPER_ADMIN"));

        userService.adminResetPassword(targetB.getId(), "NewPass123!");
        clear();

        User after = userRepository.findById(targetB.getId()).orElseThrow();
        assertThat(after.getPasswordHash()).isNotEqualTo("NewPass123!");
        assertThat(passwordEncoder.matches("NewPass123!", after.getPasswordHash())).isTrue();
        assertThat(after.getChangePasswordDate()).isNotNull();
        TestTransaction.start();
    }

    // 3) Super-admin organisation creation links org + first admin + policy.
    @Test
    @Commit
    void superAdminOrganisationCreationInDatabase() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        loginAs(principal(rootUser, "SUPER_ADMIN"));

        long orgsBefore = organisationRepository.count();
        long usersBefore = userRepository.count();

        OrganisationDTO dto = new OrganisationDTO();
        dto.setName("Created Org");
        dto.setDomain("created.localtest");
        dto.setPrefix("CRT1");
        dto.setAdminEmail("created-admin@example.test");
        dto.setAdminPassword("AdminPass1!");
        dto.setAdminFullName("Created Admin");

        OrganisationDTO saved = organisationService.createBySuperAdmin(dto);
        clear();

        assertThat(organisationRepository.count()).isEqualTo(orgsBefore + 1);
        assertThat(userRepository.count()).isEqualTo(usersBefore + 1);
        Organisation created = organisationRepository.findById(saved.getId()).orElseThrow();
        assertThat(created.getName()).isEqualTo("Created Org");
        OrganisationAdmin admin = orgAdminRepository.findByOrganisation_Id(created.getId());
        assertThat(admin).isNotNull();
        assertThat(admin.getEmail()).isEqualTo("created-admin@example.test");
        User firstAdmin = userRepository.findByEmail("created-admin@example.test").orElseThrow();
        assertThat(firstAdmin.getSystemRole()).isEqualTo(User.SystemRole.ORG_ADMIN);
        assertThat(firstAdmin.getOrganisation().getId()).isEqualTo(created.getId());
        assertThat(passwordEncoder.matches("AdminPass1!", firstAdmin.getPasswordHash())).isTrue();
        assertThat(organisationPolicyRepository.findByOrganisation(created)).isPresent();
        TestTransaction.start();
    }

    // 4) Duplicate admin email fails provisioning and rolls back the org row.
    @Test
    @Commit
    void failedOrganisationCreationRollsBackInDatabase() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        loginAs(principal(rootUser, "SUPER_ADMIN"));

        long orgsBefore = organisationRepository.count();
        long usersBefore = userRepository.count();
        long adminsBefore = orgAdminRepository.count();

        OrganisationDTO dto = new OrganisationDTO();
        dto.setName("Rollback Org");
        dto.setDomain("rollback.localtest");
        dto.setPrefix("RBK1");
        dto.setAdminEmail("root@example.test"); // duplicate email: user creation fails
        dto.setAdminPassword("AdminPass1!");
        dto.setAdminFullName("Duplicate Admin");

        assertThatThrownBy(() -> organisationService.createBySuperAdmin(dto))
                .isInstanceOf(RuntimeException.class);
        clear();

        assertThat(organisationRepository.count()).isEqualTo(orgsBefore);
        assertThat(userRepository.count()).isEqualTo(usersBefore);
        assertThat(orgAdminRepository.count()).isEqualTo(adminsBefore);
        assertThat(organisationRepository.findByDomain("rollback.localtest")).isEmpty();
        TestTransaction.start();
    }

    // 5) A logged-in ORG_ADMIN cannot create an organisation (service guard).
    @Test
    @Commit
    void orgAdminCreateRejectedInDatabase() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        loginAs(principal(adminA, "ORG_ADMIN"));

        long orgsBefore = organisationRepository.count();
        OrganisationDTO dto = new OrganisationDTO();
        dto.setName("Sneaky Org");
        dto.setDomain("sneaky.localtest");
        dto.setPrefix("SNK1");

        assertThatThrownBy(() -> organisationService.create(dto))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> organisationService.createBySuperAdmin(dto))
                .isInstanceOf(AccessDeniedException.class);
        clear();
        assertThat(organisationRepository.count()).isEqualTo(orgsBefore);
        TestTransaction.start();
    }
}
