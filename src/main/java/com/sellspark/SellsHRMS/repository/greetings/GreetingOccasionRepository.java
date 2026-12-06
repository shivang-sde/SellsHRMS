package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;

public interface GreetingOccasionRepository extends JpaRepository<GreetingOccasion, Long> {
    List<GreetingOccasion> findAllByOrganisation_IdOrderByOccasionNameAsc(Long organisationId);

    Optional<GreetingOccasion> findByIdAndOrganisation_Id(Long id, Long organisationId);

    Optional<GreetingOccasion> findByOrganisation_IdAndOccasionKey(Long organisationId, String occasionKey);

    boolean existsByOrganisation_IdAndOccasionKey(Long organisationId, String occasionKey);

    boolean existsByOrganisation_IdAndSystemCatalog_Id(Long organisationId, Long systemCatalogId);
}
