package com.sellspark.SellsHRMS.service.impl.payroll;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.*;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentMappingRepository;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryRuleRepository;
import com.sellspark.SellsHRMS.service.payroll.StatutoryComputationEngineService;
import com.sellspark.SellsHRMS.util.payroll.PayrollMoney;
import com.sellspark.SellsHRMS.util.payroll.PayrollRoundingPolicy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class StatutoryComputationEngineImpl implements StatutoryComputationEngineService {

    private final StatutoryComponentMappingRepository mappingRepository;
    private final StatutoryRuleRepository ruleRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public record StatutoryResult(double employeeDeduction, double employerContribution) {
    }

    @Override
    public Map<String, StatutoryResult> computeDetailed(EmployeeSalaryAssignment assignment,
            Map<SalaryComponent, Double> componentValues,
            Organisation organisation) {
        return computeDetailed(assignment, componentValues, organisation, LocalDate.now());
    }

    @Override
    public Map<String, StatutoryResult> computeDetailed(EmployeeSalaryAssignment assignment,
            Map<SalaryComponent, Double> componentValues,
            Organisation organisation,
            LocalDate processingDate) {
        LocalDate effectiveDate = (processingDate != null) ? processingDate : LocalDate.now();
        log.info("🔍 Analyzing Statutory for Employee: {} (as of {})", assignment.getEmployee().getEmployeeCode(), effectiveDate);
        Map<String, StatutoryResult> result = new LinkedHashMap<>();

        // 1. Fetch all active statutory mappings for this org
        List<StatutoryComponentMapping> mappings = mappingRepository
                .findByOrganisationIdAndActiveTrue(organisation.getId());

        // 2. Group mappings by the Statutory Component ID
        Map<Long, List<StatutoryComponentMapping>> groupedMappings = mappings.stream()
                .collect(Collectors.groupingBy(m -> m.getStatutoryComponent().getId()));

        for (var entry : groupedMappings.entrySet()) {
            List<StatutoryComponentMapping> group = entry.getValue();
            StatutoryComponent statutory = group.get(0).getStatutoryComponent();

            // 3. Determine the statutory base.
            //    If explicitly mapped salary components exist, use ONLY those (do not also add basePay).
            //    Otherwise, fall back to the assignment's basePay.
            List<StatutoryComponentMapping> mappedComponents = group.stream()
                    .filter(m -> m.getSalaryComponent() != null)
                    .collect(Collectors.toList());

            // Mapped salary components are mandatory in production (schema requires
            // salary_component_id). An unmapped base-pay fallback is not reachable
            // there, so we do not carry dead code that could mask a missing mapping.
            if (mappedComponents.isEmpty()) {
                log.warn("⚠️ No mapped salary components for statutory {} — skipping", statutory.getCode());
                continue;
            }

            BigDecimal totalBase = BigDecimal.ZERO;
            for (StatutoryComponentMapping mapping : mappedComponents) {
                Double compValue = componentValues.getOrDefault(mapping.getSalaryComponent(), 0.0);
                totalBase = PayrollMoney.add(totalBase, PayrollMoney.fromDouble(compValue));
            }

            log.info("🔹 Statutory [{}] Consolidated Total Base: {}", statutory.getCode(), totalBase);

            // Skip if there are no earnings
            if (PayrollMoney.lessThanOrEqual(totalBase, BigDecimal.ZERO))
                continue;

            // 5. Fetch rules for this specific statutory component, filtered by jurisdiction.
            //    Prefer mapping-level overrides, then component-level, then organisation-level.
            String mappingCountryCode = null;
            String mappingStateCode = null;
            for (StatutoryComponentMapping m : group) {
                if (m.getCountryCode() != null && !m.getCountryCode().isBlank()) {
                    mappingCountryCode = m.getCountryCode();
                }
                if (m.getStateCode() != null && !m.getStateCode().isBlank()) {
                    mappingStateCode = m.getStateCode();
                }
            }
            String orgCountryCode = (mappingCountryCode != null) ? mappingCountryCode
                    : (statutory.getCountryCode() != null ? statutory.getCountryCode()
                            : organisation.getCountryCode());
            String orgStateCode = (mappingStateCode != null) ? mappingStateCode : statutory.getStateCode();
            List<StatutoryRule> rules;
            try {
                rules = ruleRepository.findEffectiveRulesByJurisdiction(
                        statutory.getId(), orgCountryCode, orgStateCode, effectiveDate);
            } catch (org.springframework.dao.DataAccessException e) {
                log.error("Jurisdiction rule query failed for statutory {}", statutory.getCode(), e);
                throw new IllegalStateException("Unable to resolve statutory rules for " + statutory.getCode(), e);
            }
            if (rules.isEmpty()) {
                log.warn("No effective statutory rule for {} in jurisdiction {}/{} on {}",
                        statutory.getCode(), orgCountryCode, orgStateCode, effectiveDate);
                continue;
            }
            StatutoryRule rule = getEffectiveRule(rules, effectiveDate);
            if (rule == null) {
                log.warn("No effective statutory rule found for {} on {}", statutory.getCode(), effectiveDate);
                continue;
            }

            // 6. Apply Statutory Limits
            BigDecimal minSal = PayrollMoney.fromDouble(rule.getMinApplicableSalary() != null ? rule.getMinApplicableSalary() : 0.0);
            BigDecimal maxSal = PayrollMoney.fromDouble(rule.getMaxApplicableSalary() != null ? rule.getMaxApplicableSalary() : totalBase.doubleValue());

            BigDecimal effectiveBase = totalBase;
            if (minSal.compareTo(BigDecimal.ZERO) > 0 && totalBase.compareTo(minSal) < 0) {
                // Below minimum applicable salary → no contribution
                log.warn("⚠️ Base {} is below threshold {}. Setting to 0.", totalBase, minSal);
                effectiveBase = BigDecimal.ZERO;
            } else {
                // Apply maximum applicable salary cap (if present)
                if (rule.getMaxApplicableSalary() != null) {
                    effectiveBase = PayrollMoney.min(totalBase, maxSal);
                }
            }

            // 7. Compute Contributions
            double empPercent = Optional.ofNullable(group.get(0).getEmployeePercent())
                    .orElse(rule.getEmployeeContributionPercent());
            double orgPercent = Optional.ofNullable(group.get(0).getEmployerPercent())
                    .orElse(rule.getEmployerContributionPercent());

            BigDecimal empPercentBd = PayrollMoney.fromDouble(empPercent);
            BigDecimal orgPercentBd = PayrollMoney.fromDouble(orgPercent);

            BigDecimal empContribution = PayrollMoney.multiply(effectiveBase,
                    PayrollMoney.divide(empPercentBd, new BigDecimal("100"), PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.INTERMEDIATE_ROUNDING_MODE));
            BigDecimal orgContribution = PayrollMoney.multiply(effectiveBase,
                    PayrollMoney.divide(orgPercentBd, new BigDecimal("100"), PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.INTERMEDIATE_ROUNDING_MODE));

            BigDecimal empRounded = PayrollMoney.round(empContribution);
            BigDecimal orgRounded = PayrollMoney.round(orgContribution);

            result.put(statutory.getCode(), new StatutoryResult(
                    PayrollMoney.toDouble(empRounded),
                    PayrollMoney.toDouble(orgRounded)));

            log.info("✅ Statutory [{}] Result -> Emp: {} | Org: {}",
                    statutory.getCode(), empContribution, orgContribution);
        }

        return result;
    }

    private StatutoryRule getEffectiveRule(List<StatutoryRule> rules, LocalDate processingDate) {
        // Sort effective-from descending so the newest effective rule is selected first.
        List<StatutoryRule> sorted = rules.stream()
                .sorted((r1, r2) -> {
                    // Prefer higher version first
                    Integer v1 = r1.getVersion() != null ? r1.getVersion() : 0;
                    Integer v2 = r2.getVersion() != null ? r2.getVersion() : 0;
                    if (!v1.equals(v2)) {
                        return v2.compareTo(v1);  // descending version
                    }
                    // Then prefer newer effectiveFrom
                    boolean f1 = r1.getEffectiveFrom() == null;
                    boolean f2 = r2.getEffectiveFrom() == null;
                    if (f1 && f2) return 0;
                    if (f1) return -1;
                    if (f2) return 1;
                    int cmp = r2.getEffectiveFrom().compareTo(r1.getEffectiveFrom());
                    if (cmp != 0) return cmp;
                    // Final tie-breaker by id for full determinism
                    Long id1 = r1.getId();
                    Long id2 = r2.getId();
                    if (id1 == null && id2 == null) return 0;
                    if (id1 == null) return 1;
                    if (id2 == null) return -1;
                    return id2.compareTo(id1);
                })
                .collect(Collectors.toList());

        // Find all rules that are effective on the processing date (and active)
        List<StatutoryRule> effective = sorted.stream()
                .filter(r -> (r.getActive() == null || r.getActive())
                        && (r.getEffectiveFrom() == null
                                || !processingDate.isBefore(r.getEffectiveFrom()))
                        && (r.getEffectiveTo() == null
                                || !processingDate.isAfter(r.getEffectiveTo())))
                .collect(Collectors.toList());

        if (effective.isEmpty()) {
            // No matching rule — return null and let caller handle it
            return null;
        }

        if (effective.size() > 1) {
            // Supersession model (documented): a rule with a higher version
            // supersedes a lower-version rule when their effective periods
            // overlap. Overlapping rules of the SAME version are ambiguous and
            // are rejected. Adjacent (non-overlapping) periods never conflict.
            StatutoryRule first = effective.get(0);
            for (int i = 1; i < effective.size(); i++) {
                StatutoryRule current = effective.get(i);
                Integer v1 = first.getVersion() != null ? first.getVersion() : 0;
                Integer v2 = current.getVersion() != null ? current.getVersion() : 0;
                if (v1.equals(v2)) {
                    // Same version and overlapping periods = conflict
                    throw new IllegalArgumentException(
                            "Conflicting overlapping rules for " + first.getStatutoryComponent().getCode()
                                    + " with same version: " + current.getId() + " vs " + first.getId());
                }
            }
            // Return the highest version (first in sorted order)
            return first;
        }

        return effective.get(0);
    }
}