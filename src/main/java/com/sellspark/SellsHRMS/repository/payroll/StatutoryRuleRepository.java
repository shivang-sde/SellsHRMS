package com.sellspark.SellsHRMS.repository.payroll;

import com.sellspark.SellsHRMS.entity.payroll.StatutoryRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface StatutoryRuleRepository extends JpaRepository<StatutoryRule, Long> {

    List<StatutoryRule> findByStatutoryComponentId(Long componentId);

    List<StatutoryRule> findByStatutoryComponentIdAndCountryCodeAndStateCode(
            Long componentId, String countryCode, String stateCode);

    List<StatutoryRule> findByStatutoryComponentIdAndCountryCode(
            Long componentId, String countryCode);

    @Query("SELECT r FROM StatutoryRule r WHERE r.statutoryComponent.id = :componentId " +
            "AND r.active = true " +
            "AND (r.countryCode IS NULL OR r.countryCode = :countryCode) " +
            "AND (r.stateCode IS NULL OR r.stateCode = :stateCode) " +
            "AND (r.effectiveFrom IS NULL OR r.effectiveFrom <= :processingDate) " +
            "AND (r.effectiveTo IS NULL OR r.effectiveTo >= :processingDate)")
    List<StatutoryRule> findEffectiveRulesByJurisdiction(
            @Param("componentId") Long componentId,
            @Param("countryCode") String countryCode,
            @Param("stateCode") String stateCode,
            @Param("processingDate") LocalDate processingDate);

    List<StatutoryRule> findByEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqual(LocalDate from, LocalDate to);
}