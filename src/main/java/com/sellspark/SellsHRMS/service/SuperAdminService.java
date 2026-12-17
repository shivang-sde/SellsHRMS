package com.sellspark.SellsHRMS.service;

import java.util.List;
import java.util.Optional;

import com.sellspark.SellsHRMS.entity.SuperAdmin;

public interface SuperAdminService {
    Optional<SuperAdmin> findByEmail(String email);

    /**
     * Internal super-admin creation. Kept for authorised internal flows only.
     * It refuses to create a record once any super admin exists (Phase 5.7-B1
     * guard kept), but it is NOT the public bootstrap path and must never be
     * exposed without the bootstrap-token guard in {@link #createFirstSuperAdmin}.
     */
    SuperAdmin create(String email, String rawPassword);

    /**
     * Phase 5.7-B2 (approved Option A): create the very first super admin.
     * Requires a valid one-time bootstrap token (supplied header value is
     * passed in, never read from URL/body). Serialises concurrent calls with
     * a database row lock on the root organisation inside this transaction,
     * then rechecks that no super admin exists before creating anything.
     *
     * @throws com.sellspark.SellsHRMS.exception.BootstrapTokenUnavailableException if no token is configured
     * @throws com.sellspark.SellsHRMS.exception.BootstrapTokenInvalidException if the supplied token is missing/wrong
     * @throws com.sellspark.SellsHRMS.exception.SuperAdminAlreadyExistsException if a super admin already exists
     */
    SuperAdmin createFirstSuperAdmin(String email, String rawPassword, String suppliedBootstrapToken);

    List<SuperAdmin> getAll();

    void delete(Long id);
}
