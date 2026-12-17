package com.sellspark.SellsHRMS.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;

@Repository
public interface HrmsDirectoryReadCredentialRepository
        extends JpaRepository<HrmsDirectoryReadCredential, Long> {

    Optional<HrmsDirectoryReadCredential> findByKeyHashAndIsActiveTrue(String keyHash);

    List<HrmsDirectoryReadCredential> findByKeyPrefixAndIsActiveTrue(String keyPrefix);

    List<HrmsDirectoryReadCredential> findByOrganisationId(Long organisationId);

    List<HrmsDirectoryReadCredential> findByOrganisationIdAndIsActiveTrue(Long organisationId);

    List<HrmsDirectoryReadCredential> findByOrganisationIdAndScopeAndIsActiveTrue(Long organisationId, String scope);

    Optional<HrmsDirectoryReadCredential> findByIdAndOrganisationId(Long id, Long organisationId);
}