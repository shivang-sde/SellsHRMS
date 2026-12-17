package com.sellspark.SellsHRMS.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Commit;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.Role;
import com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.RoleRepository;
import com.sellspark.SellsHRMS.repository.SuperAdminRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;
import com.sellspark.SellsHRMS.service.impl.SuperAdminServiceImpl;
import com.sellspark.SellsHRMS.service.impl.UserServiceImpl;
import com.sellspark.SellsHRMS.entity.SuperAdmin;
import com.sellspark.SellsHRMS.service.SuperAdminService;

/**
 * Phase 5.7-B2 database tests against a DISPOSABLE MySQL only.
 * Runs only when BOOTSTRAP_TEST_DB_URL is set (test mode). Uses
 * ddl-auto=create-drop on reserved tables only via full entity scan of the
 * repositories imported here; Flyway is disabled.
 * Exercises the real root-row lock with two simultaneous transactions.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${BOOTSTRAP_TEST_DB_URL}",
        "spring.datasource.username=${BOOTSTRAP_TEST_DB_USER}",
        "spring.datasource.password=${BOOTSTRAP_TEST_DB_PASSWORD}",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "app.security.bootstrap-token=${BOOTSTRAP_TEST_TOKEN:test-token-for-mysql-test-only}",
        "notification.encryption.key=${BOOTSTRAP_TEST_ENC_KEY:0123456789abcdef0123456789abcdef}"
})
@EnabledIfEnvironmentVariable(named = "BOOTSTRAP_TEST_DB_URL", matches = ".*")
@Import({ SuperAdminServiceImpl.class, UserServiceImpl.class, AesEncryptionUtil.class,
        FirstAdminBootstrapMySqlTest.BootstrapTestConfig.class })
class FirstAdminBootstrapMySqlTest {

    private static final String TOKEN = "test-token-for-mysql-test-only";

    @Autowired
    private SuperAdminService superAdminService;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private SuperAdminRepository superAdminRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    // UserServiceImpl needs a PasswordEncoder bean (normally from SecurityConfig,
    // which is not loaded in this slice test). Test classes may not declare
    // @Bean methods directly, so they live in this nested @Configuration.
    @TestConfiguration
    static class BootstrapTestConfig {
        @Bean
        PasswordEncoder bootstrapTestPasswordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    private void seedRootOrgAndRoleInternal() {
        // Fresh disposable DB per run: truncate and reset identity so root id is 1.
        transactionTemplate.execute(status -> {
            jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 0");
            jdbcTemplate.execute("TRUNCATE TABLE tbl_super_admin");
            jdbcTemplate.execute("TRUNCATE TABLE tbl_user");
            jdbcTemplate.execute("TRUNCATE TABLE tbl_role_permission");
            jdbcTemplate.execute("TRUNCATE TABLE tbl_role");
            jdbcTemplate.execute("TRUNCATE TABLE tbl_organisation");
            jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 1");
            return null;
        });
        Organisation root = transactionTemplate.execute(status -> {
            Organisation saved = organisationRepository.save(Organisation.builder()
                    .name("Root")
                    .domain("root.example.test")
                    .empPrefix("ROOT")
                    .isActive(true)
                    .build());
            Role role = Role.builder().name("SUPER_ADMIN").organisation(saved).isActive(true).build();
            roleRepository.save(role);
            return saved;
        });
        assertThat(root.getId()).isEqualTo(1L);
        ReflectionTestUtils.setField(superAdminService, "bootstrapToken", TOKEN);
    }

    @BeforeEach
    void seedRootOrgAndRole() {
        seedRootOrgAndRoleInternal();
    }

    private org.springframework.security.crypto.password.PasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }

    // 7. Two concurrent requests with different emails produce exactly one success.
    @Test
    @Commit
    void concurrentFirstCreatesProduceExactlyOneSuccess() throws Exception {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (String email : List.of("race-a@example.com", "race-b@example.com")) {
            futures.add(executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                try {
                    SuperAdmin created = superAdminService.createFirstSuperAdmin(email, "pw", TOKEN);
                    return "OK:" + created.getEmail();
                } catch (SuperAdminAlreadyExistsException e) {
                    return "EXISTS";
                }
            }));
        }
        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> f : futures) {
            results.add(f.get(60, TimeUnit.SECONDS));
        }
        executor.shutdownNow();
        TestTransaction.start();

        assertThat(results.stream().filter(r -> r.startsWith("OK:")).count()).isEqualTo(1);
        assertThat(results.stream().filter(r -> r.equals("EXISTS")).count()).isEqualTo(1);
        assertThat(superAdminRepository.count()).isEqualTo(1);
        assertThat(userRepository.count()).isEqualTo(1);
    }

    // 8. A failed creation inside the transaction rolls back user + super-admin together.
    @Test
    @Commit
    void failedCreationRollsBackTogether() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
        // Null password makes the password encoder fail after the lock is taken,
        // inside the same transaction. Nothing may remain committed.
        try {
            superAdminService.createFirstSuperAdmin("rollback@example.com", null, TOKEN);
        } catch (RuntimeException expected) {
            // any failure is acceptable here; the atomicity assertion is below
        }
        assertThat(superAdminRepository.count()).isZero();
        assertThat(userRepository.count()).isZero();
        TestTransaction.start();
        TestTransaction.flagForCommit();
        TestTransaction.end();

        // And a clean retry still works (lock was released by rollback).
        SuperAdmin created = superAdminService.createFirstSuperAdmin("retry@example.com", "pw", TOKEN);
        assertThat(created.getEmail()).isEqualTo("retry@example.com");
        TestTransaction.start();
        assertThat(superAdminRepository.count()).isEqualTo(1);
        assertThat(userRepository.count()).isEqualTo(1);
    }
}
