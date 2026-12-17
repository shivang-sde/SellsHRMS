package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.entity.SuperAdmin;
import com.sellspark.SellsHRMS.exception.BootstrapRequestInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenInvalidException;
import com.sellspark.SellsHRMS.exception.BootstrapTokenUnavailableException;
import com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.SuperAdminRepository;
import com.sellspark.SellsHRMS.service.SuperAdminService;
import com.sellspark.SellsHRMS.service.UserService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SuperAdminServiceImpl implements SuperAdminService {

    /** Root/system organisation created by RoleSeeder; its row is the bootstrap lock. */
    private static final long ROOT_ORGANISATION_ID = 1L;

    private final SuperAdminRepository superAdminRepository;
    private final OrganisationRepository organisationRepository;
    private final UserService userService;

    /**
     * Phase 5.7-B2: one-time bootstrap token from the secret store
     * (environment HRMS_BOOTSTRAP_TOKEN). Empty/missing means bootstrap is
     * unavailable (fail closed). No fallback value is ever provided.
     * This value is never logged, returned, or stored in the database.
     */
    @Value("${app.security.bootstrap-token:}")
    private String bootstrapToken;

    @Override
    public Optional<SuperAdmin> findByEmail(String email) {
        return superAdminRepository.findByEmail(email);
    }

    @Override
    @Transactional
    public SuperAdmin create(String email, String rawPassword) {
        // Internal path only (no live callers except the commented-out seeder).
        // Phase 5.7-B1 guard retained: never create a second super admin here.
        if (superAdminRepository.count() > 0) {
            throw new SuperAdminAlreadyExistsException();
        }
        return createSuperAdmin(email, rawPassword);
    }

    @Override
    @Transactional
    public SuperAdmin createFirstSuperAdmin(String email, String rawPassword,
            String suppliedBootstrapToken) {
        // 1) Token check first (fail closed). Constant-time compare of hashes.
        requireValidBootstrapToken(suppliedBootstrapToken);

        // 1b) Phase 5.7-B4-R1 defect fix: reject a blank email or password
        //     before any lock or creation. Without this check an empty
        //     password was accepted and stored as a valid (guessable)
        //     credential. Nothing is created here, so a clean retry works.
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new BootstrapRequestInvalidException();
        }

        // 2) Serialise concurrent first-creates across all app instances:
        //    lock the stable root organisation row inside THIS transaction.
        //    A second transaction blocks here until the first commits/rolls back,
        //    then re-reads and sees the created super admin.
        organisationRepository.findByIdForUpdate(ROOT_ORGANISATION_ID)
                .orElseThrow(() -> new BootstrapTokenUnavailableException());

        // 3) Under the lock, recheck: bootstrap is closed once one exists,
        //    even if the token stays configured.
        if (superAdminRepository.count() > 0) {
            throw new SuperAdminAlreadyExistsException();
        }

        // 4) Same transaction: user + super-admin record commit or roll back together.
        //    UserServiceImpl has no own transaction, so it joins this one.
        return createSuperAdmin(email, rawPassword);
    }

    private SuperAdmin createSuperAdmin(String email, String rawPassword) {
        userService.createUser(
                email,
                rawPassword,
                "SUPER_ADMIN",
                "SUPER_ADMIN",
                ROOT_ORGANISATION_ID);
        SuperAdmin superAdmin = new SuperAdmin();
        superAdmin.setEmail(email);
        superAdmin.setIsActive(true);
        return superAdminRepository.save(superAdmin);
    }

    /**
     * Validates the supplied token against the configured token.
     * Neither value (nor any hash) is logged or put in an exception message.
     */
    private void requireValidBootstrapToken(String suppliedBootstrapToken) {
        if (bootstrapToken == null || bootstrapToken.isBlank()) {
            throw new BootstrapTokenUnavailableException();
        }
        if (suppliedBootstrapToken == null || suppliedBootstrapToken.isBlank()) {
            throw new BootstrapTokenInvalidException();
        }
        byte[] expectedHash = sha256(bootstrapToken);
        byte[] suppliedHash = sha256(suppliedBootstrapToken);
        if (!MessageDigest.isEqual(expectedHash, suppliedHash)) {
            throw new BootstrapTokenInvalidException();
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed on every Java platform.
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    @Override
    public List<SuperAdmin> getAll() {
        return superAdminRepository.findAll();
    }

    @Override
    public void delete(Long id) {
        superAdminRepository.deleteById(id);
    }
}
