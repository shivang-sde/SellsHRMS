package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset.GreetingAssetType;

public interface GreetingAssetRepository extends JpaRepository<GreetingAsset, Long> {
    List<GreetingAsset> findByOrganisation_IdAndAssetTypeOrderByCreatedAtDesc(
            Long organisationId, GreetingAssetType assetType);

    List<GreetingAsset> findByOrganisation_IdAndOccasion_IdOrderByCreatedAtDesc(
            Long organisationId, Long occasionId);

    boolean existsByOrganisation_IdAndStorageFilename(Long organisationId, String storageFilename);
}
