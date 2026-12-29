package com.sellspark.SellsHRMS.service.impl.payroll;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.payroll.EmployeeSalaryAssignment;
import com.sellspark.SellsHRMS.entity.payroll.IncomeTaxRule;
import com.sellspark.SellsHRMS.entity.payroll.IncomeTaxSlab;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.payroll.IncomeTaxRuleRepository;
import com.sellspark.SellsHRMS.repository.payroll.IncomeTaxSlabRepository;
import com.sellspark.SellsHRMS.service.payroll.TaxComputationEngineService;
import com.sellspark.SellsHRMS.util.FormulaExpressionEvaluator;
import com.sellspark.SellsHRMS.util.payroll.PayrollMoney;
import com.sellspark.SellsHRMS.util.payroll.PayrollRoundingPolicy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaxComputationEngineServiceImpl implements TaxComputationEngineService {

    private final IncomeTaxSlabRepository taxSlabRepository;
    private final IncomeTaxRuleRepository taxRuleRepository;

    @Override
    public double compute(Employee employee, EmployeeSalaryAssignment assignment, double grossMonthly) {
        if (assignment == null || assignment.getTaxSlab() == null) {
            log.warn("⚠️ No tax slab assigned for employee {}", employee.getId());
            return 0.0;
        }

        IncomeTaxSlab slab = taxSlabRepository.findById(assignment.getTaxSlab().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tax Slab", "Id", assignment.getTaxSlab().getId()));
        String countryCode = assignment.getOrganisation().getCountryCode();
        int remainingMonths = getRemainingMonths(countryCode);

        BigDecimal grossMonthlyBd = PayrollMoney.fromDouble(grossMonthly);
        BigDecimal annualGross = PayrollMoney.multiply(grossMonthlyBd, new BigDecimal(remainingMonths));

        String empCode = employee.getEmployeeCode();
        log.debug("TDS Calculation for employee {}: remaining months {}", employee.getId(), remainingMonths);

        // Apply standard exemption
        BigDecimal exemption = PayrollMoney.fromDouble(Optional.ofNullable(slab.getStandardExemptionLimit()).orElse(0.0));
        BigDecimal taxableIncome = annualGross.subtract(exemption);
        taxableIncome = PayrollMoney.max(taxableIncome, BigDecimal.ZERO);

        // Apply provisional declared exemptions
        BigDecimal declaredExemptions = PayrollMoney.fromDouble(getProvisionalDeclarations(employee, taxableIncome.doubleValue()));
        taxableIncome = taxableIncome.subtract(declaredExemptions);
        taxableIncome = PayrollMoney.max(taxableIncome, BigDecimal.ZERO);

        log.debug("Taxable income calc for employee {}: computed", employee.getId());

        List<IncomeTaxRule> rules = taxRuleRepository.findByTaxSlabId(slab.getId());
        if (rules.isEmpty()) {
            log.warn("⚠️ No tax rules found for slab {}", slab.getId());
            return 0.0;
        }

        rules = new ArrayList<>(rules);
        rules.sort(Comparator.comparing(IncomeTaxRule::getMinIncome));

        // Compute tax progressively using BigDecimal
        BigDecimal annualTax = computeTaxFromRules(rules, taxableIncome, countryCode);

        // Monthly TDS (spread over remaining months)
        BigDecimal monthlyTDS = PayrollMoney.divide(annualTax, new BigDecimal(remainingMonths),
                PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.DIVISION_ROUNDING_MODE);

        log.debug("TDS result for employee {}: computed", employee.getId());

        return PayrollMoney.toDouble(PayrollMoney.round(monthlyTDS));
    }

    private BigDecimal computeTaxFromRules(List<IncomeTaxRule> rules, BigDecimal income, String countryCode) {
        BigDecimal tax = BigDecimal.ZERO;

        for (IncomeTaxRule rule : rules) {
            if (rule.getCondition() != null && !rule.getCondition().isBlank()) {
                Map<String, Object> ctx = Map.of("INCOME", income.doubleValue(), "COUNTRY", countryCode);
                if (!FormulaExpressionEvaluator.evaluateCondition(rule.getCondition(), ctx)) {
                    continue;
                }
            }

            BigDecimal min = PayrollMoney.fromDouble(Optional.ofNullable(rule.getMinIncome()).orElse(0.0));
            BigDecimal max = PayrollMoney.fromDouble(Optional.ofNullable(rule.getMaxIncome()).orElse(Double.MAX_VALUE));

            if (income.compareTo(min) > 0) {
                BigDecimal taxablePortion = PayrollMoney.min(income, max).subtract(min);
                if (taxablePortion.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal taxRate = PayrollMoney.fromDouble(Optional.ofNullable(rule.getDeductionPercent()).orElse(0.0));
                    BigDecimal portionTax = PayrollMoney.multiply(taxablePortion,
                            PayrollMoney.divide(taxRate, new BigDecimal("100"), PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.INTERMEDIATE_ROUNDING_MODE));
                    tax = PayrollMoney.add(tax, portionTax);

                    log.debug("Tax slab match computed");
                }
            }
        }
        return tax;
    }

    private double getProvisionalDeclarations(Employee employee, double taxableIncome) {
        try {
            if ("IN".equalsIgnoreCase(employee.getOrganisation().getCountryCode())) {
                // Simple assumption: 10% declared up to ₹1.5L
                double declared = Math.min(150000.0, taxableIncome * 0.1);
                return declared;
            }
        } catch (Exception e) {
            log.warn("Unable to compute provisional declarations for emp {}: {}", employee.getId(), e.getMessage());
        }
        return 0.0;
    }

    private int getRemainingMonths(String countryCode) {
        LocalDate today = LocalDate.now();
        Month current = today.getMonth();

        if ("IN".equalsIgnoreCase(countryCode)) {
            int currentMonth = current.getValue();
            if (currentMonth >= 4) {
                return 12 - (currentMonth - 4);
            } else {
                return 3 - (currentMonth - 1);
            }
        }

        return 12 - current.getValue() + 1;
    }
}