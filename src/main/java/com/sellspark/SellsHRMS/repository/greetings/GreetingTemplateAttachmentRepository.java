package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAttachment;

public interface GreetingTemplateAttachmentRepository extends JpaRepository<GreetingTemplateAttachment, Long> {

    List<GreetingTemplateAttachment> findByOrganisation_IdAndTemplateOverride_IdOrderByDisplayOrderAscIdAsc(
            Long organisationId, Long templateOverrideId);

    boolean existsByTemplateOverride_IdAndAsset_Id(Long templateOverrideId, Long assetId);

    /**
     * Resolves attachment assets for a delivery using the occurrence's audience-specific
     * template override at send time.
     */
    @Query("""
            select a.id
            from GreetingTemplateAttachment a
            where a.organisation.id = :organisationId
              and a.templateOverride.occasion.occasionKey = :occasionKey
              and a.templateOverride.audience = :audience
            order by a.displayOrder asc, a.id asc
            """)
    List<Long> findAttachmentAssetIds(@Param("organisationId") Long organisationId,
            @Param("occasionKey") String occasionKey,
            @Param("audience") com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience audience);
}
