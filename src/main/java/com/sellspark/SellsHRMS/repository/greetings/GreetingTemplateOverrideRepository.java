package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateOverride;

public interface GreetingTemplateOverrideRepository extends JpaRepository<GreetingTemplateOverride, Long> {
    Optional<GreetingTemplateOverride> findByOrganisation_IdAndOccasion_IdAndAudience(
            Long organisationId, Long occasionId, GreetingTemplateAudience audience);

    Optional<GreetingTemplateOverride> findByOrganisation_IdAndOccasion_IdAndAudienceIsNull(
            Long organisationId, Long occasionId);

    List<GreetingTemplateOverride> findByOrganisation_IdAndOccasion_Id(Long organisationId, Long occasionId);

    boolean existsByOrganisation_IdAndOccasion_IdAndAudience(Long organisationId, Long occasionId,
            GreetingTemplateAudience audience);
}
