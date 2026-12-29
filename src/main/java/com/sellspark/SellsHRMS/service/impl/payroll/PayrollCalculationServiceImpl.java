package com.sellspark.SellsHRMS.service.impl.payroll;

import com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO;
import com.sellspark.SellsHRMS.dto.payroll.SalarySlipComponentDTO;
import com.sellspark.SellsHRMS.dto.payroll.PayrollComputationRequest;
import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.entity.payroll.*;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.*;
import com.sellspark.SellsHRMS.repository.payroll.*;
import com.sellspark.SellsHRMS.service.helper.SalaryComponentDependencySorter;
import com.sellspark.SellsHRMS.service.impl.payroll.StatutoryComputationEngineImpl.StatutoryResult;
import com.sellspark.SellsHRMS.service.payroll.PayrollCalculationService;
import com.sellspark.SellsHRMS.service.payroll.StatutoryComputationEngineService;
import com.sellspark.SellsHRMS.service.payroll.TaxComputationEngineService;
import com.sellspark.SellsHRMS.util.FormulaExpressionEvaluator;
import com.sellspark.SellsHRMS.util.payroll.PayrollMoney;
import com.sellspark.SellsHRMS.util.payroll.PayrollRoundingPolicy;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class PayrollCalculationServiceImpl implements PayrollCalculationService {

    private final OrganisationRepository organisationRepository;
    private final EmployeeSalaryAssignmentRepository assignmentRepository;
    private final SalarySlipRepository slipRepository;
    private final StatutoryComputationEngineService statutoryEngine;
    private final TaxComputationEngineService taxEngine;
    private final AttendanceSummaryRepository attendanceSummaryRepository;

    // ───────────────────────────────────────────────
    // Run Payroll for full organisation / pay run
    // ───────────────────────────────────────────────
    @Override
    public List<SalarySlipDTO> runPayroll(Long organisationId, PayRun payRun) {
        Organisation org = organisationRepository.findById(organisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organisation not found"));

        List<EmployeeSalaryAssignment> assignments = assignmentRepository
                .findByOrganisationIdAndActiveTrue(organisationId);

        LocalDate cycleStart = payRun.getStartDate();
        LocalDate cycleEnd = payRun.getEndDate();

        long totalCycleDays = computeFullCycleDays(cycleStart, cycleEnd, org);

        List<SalarySlipDTO> slips = new ArrayList<>();

        for (EmployeeSalaryAssignment assignment : assignments) {
            Employee emp = assignment.getEmployee();
            LocalDate doj = emp.getDateOfJoining();
            LocalDate dox = emp.getDateOfExit();

            if (doj != null && doj.isAfter(cycleEnd)) {
                log.info("⏭ Skipping {} — joins {} after cycle end {}",
                        emp.getEmployeeCode(), doj, cycleEnd);
                continue;
            }

            if (dox != null && dox.isBefore(cycleStart)) {
                log.info("⏭ Skipping {} — exited {} before cycle start {}",
                        emp.getEmployeeCode(), dox, cycleStart);
                continue;
            }

            if (emp.getStatus() == Employee.EmployeeStatus.INACTIVE) {
                log.info("⏭ Skipping {} — status INACTIVE", emp.getEmployeeCode());
                continue;
            }

            SalarySlipDTO slip = computeForEmployee(assignment, payRun, org, totalCycleDays);
            slips.add(slip);
        }

        return slips;
    }

    private long computeFullCycleDays(LocalDate cycleStart, LocalDate cycleEnd, Organisation org) {
        LocalDate trueStart = cycleEnd.plusDays(1).minusMonths(1);
        long days = ChronoUnit.DAYS.between(trueStart, cycleEnd) + 1;
        log.info("📐 Full cycle days: {} [{} to {}] (payRun may start from adjusted date)",
                days, trueStart, cycleEnd);
        return days;
    }

    // ───────────────────────────────────────────────
    // Single Employee (manual payslip generation)
    // ───────────────────────────────────────────────
    @Override
    public SalarySlipDTO computeSingleEmployee(PayrollComputationRequest request) {
        EmployeeSalaryAssignment assignment = assignmentRepository
                .findByEmployeeIdAndActiveTrue(request.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary assignment not found"));

        Organisation org = assignment.getOrganisation();

        LocalDate now = LocalDate.now();
        LocalDate start = now.withDayOfMonth(1);
        LocalDate end = now.withDayOfMonth(now.lengthOfMonth());

        long totalCycleDays = ChronoUnit.DAYS.between(start, end) + 1;

        PayRun dummyRun = new PayRun();
        dummyRun.setId(-1L);
        dummyRun.setStartDate(start);
        dummyRun.setEndDate(end);
        dummyRun.setMonth(now.getMonthValue());
        dummyRun.setYear(now.getYear());
        dummyRun.setPeriodLabel(now.getMonth().name() + " " + now.getYear());

        return computeForEmployee(assignment, dummyRun, org, totalCycleDays);
    }

    // ───────────────────────────────────────────────
    // Core computation for one employee
    // ───────────────────────────────────────────────
    private SalarySlipDTO computeForEmployee(EmployeeSalaryAssignment assignment,
            PayRun payRun,
            Organisation org,
            long totalCycleDays) {

        Optional<SalarySlip> existing = slipRepository
                .findByEmployee_IdAndPayRun_Id(assignment.getEmployee().getId(), payRun.getId());
        if (existing.isPresent()) {
            log.info("Payslip already exists for employee {} in payrun {}",
                    assignment.getEmployee().getId(), payRun.getId());
            return mapToDTO(existing.get());
        }

        SalaryStructure structure = assignment.getSalaryStructure();
        if (structure == null)
            throw new ResourceNotFoundException("Salary structure not assigned to employee");

        LocalDate from = payRun.getStartDate();
        LocalDate to = payRun.getEndDate();

        Map<String, Double> att = calculateAttendanceStats(assignment.getEmployee().getId(), from, to);

        log.info("Attendance stats: {}", att);
        double workingDays = att.getOrDefault("WORKING_DAYS", 0.0);
        double paymentDays = att.getOrDefault("PAYMENT_DAYS", 0.0);
        double lopDays = att.getOrDefault("LOP_DAYS", 0.0);

        // ───── Build runtime context for formulas ─────
        Map<String, Object> context = buildContext(assignment, org);
        log.debug("Context before attendance computation: keys={}", context.keySet());

        context.put("WORKING_DAYS", workingDays);
        context.put("PAYMENT_DAYS", paymentDays);
        context.put("LOP_DAYS", lopDays);

        List<SalarySlipComponent> slipComponents = new ArrayList<>();
        Map<SalaryComponent, BigDecimal> componentValueMap = new HashMap<>();

        BigDecimal totalEarnings = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;

        // ───── Step 1: Base Pay pro-rated against full cycle ─────
        BigDecimal basePayBd = PayrollMoney.fromDouble(assignment.getBasePay());
        BigDecimal paymentDaysBd = PayrollMoney.fromDouble(paymentDays);
        BigDecimal totalCycleDaysBd = PayrollMoney.fromDouble(totalCycleDays);

        BigDecimal pratedBase = PayrollMoney.round(
                PayrollMoney.multiply(basePayBd,
                        PayrollMoney.divide(paymentDaysBd, totalCycleDaysBd,
                                PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.DIVISION_ROUNDING_MODE)));

        totalEarnings = PayrollMoney.add(totalEarnings, pratedBase);

        slipComponents.add(createSlipComponent(
                null, "Base Pay", "BASE", "EARNING", pratedBase,
                "Pro-rated Base Pay: " + assignment.getBasePay()
                        + " * (" + paymentDays + " / " + totalCycleDays + ")",
                context));

        context.put("BASE", PayrollMoney.toDouble(pratedBase));
        context.put("COMP:BASE", PayrollMoney.toDouble(pratedBase));

        // ───── Step 2: Loop Salary Structure Components ─────
        List<SalaryComponent> orderedComponents = SalaryComponentDependencySorter
                .sortByDependencies(structure.getComponents());

        for (SalaryComponent comp : orderedComponents) {
            if (Boolean.FALSE.equals(comp.getActive()))
                continue;
            if (!FormulaExpressionEvaluator.evaluateCondition(comp.getComponentCondition(), context))
                continue;

            log.info("Condition '{}' evaluated to {} for component {}",
                    comp.getComponentCondition(),
                    FormulaExpressionEvaluator.evaluateCondition(comp.getComponentCondition(), context),
                    comp.getAbbreviation());

            double amountDbl = computeComponentAmount(comp, context);
            log.debug("Component {} computed", comp.getAbbreviation());

            // dependsOnPaymentDays flag
            if (Boolean.TRUE.equals(comp.getDependsOnPaymentDays()) && totalCycleDays > 0) {
                BigDecimal amountBd = PayrollMoney.fromDouble(amountDbl);
                BigDecimal paymentRatio = PayrollMoney.divide(paymentDaysBd, totalCycleDaysBd,
                        PayrollRoundingPolicy.INTERMEDIATE_SCALE, PayrollRoundingPolicy.DIVISION_ROUNDING_MODE);
                amountBd = PayrollMoney.multiply(amountBd, paymentRatio);
                amountDbl = PayrollMoney.toDouble(amountBd);
            }
            BigDecimal amountBd = PayrollMoney.round(PayrollMoney.fromDouble(amountDbl));

            context.put(comp.getAbbreviation(), PayrollMoney.toDouble(amountBd));
            context.put("COMP:" + comp.getAbbreviation(), PayrollMoney.toDouble(amountBd));
            componentValueMap.put(comp, amountBd);

            slipComponents.add(createSlipComponent(
                    comp, comp.getName(), comp.getAbbreviation(),
                    comp.getType().name(), amountBd,
                    comp.getFormula(), context));

            log.debug("Component computed map updated");

            if (comp.getType() == SalaryComponent.ComponentType.EARNING)
                totalEarnings = PayrollMoney.add(totalEarnings, amountBd);
            else
                totalDeductions = PayrollMoney.add(totalDeductions, amountBd);
        }

        // ───── Step 3: Statutory deductions ─────
        LocalDate statutoryProcessingDate = (payRun != null && payRun.getEndDate() != null)
                ? payRun.getEndDate() : LocalDate.now();
        Map<String, StatutoryResult> statutoryMap = statutoryEngine.computeDetailed(
                assignment, convertComponentMapToDouble(componentValueMap), org, statutoryProcessingDate);

        BigDecimal totalEmployerContribution = BigDecimal.ZERO;

        for (var entry : statutoryMap.entrySet()) {
            StatutoryResult result = entry.getValue();
            BigDecimal empDed = PayrollMoney.round(PayrollMoney.fromDouble(result.employeeDeduction()));
            totalDeductions = PayrollMoney.add(totalDeductions, empDed);
            slipComponents.add(createStatutoryComponent(entry.getKey(), empDed, "Statutory"));
            BigDecimal orgContrib = PayrollMoney.round(PayrollMoney.fromDouble(result.employerContribution()));
            totalEmployerContribution = PayrollMoney.add(totalEmployerContribution, orgContrib);
        }

        // ───── Step 4: Income tax (TDS) ─────
        BigDecimal tds = PayrollMoney.round(PayrollMoney.fromDouble(
                taxEngine.compute(assignment.getEmployee(), assignment, PayrollMoney.toDouble(totalEarnings))));
        log.debug("TDS computed");
        if (PayrollMoney.isPositive(tds)) {
            totalDeductions = PayrollMoney.add(totalDeductions, tds);
            slipComponents.add(createStatutoryComponent("INCOME TAX (TDS)", tds, "Income Tax Slab Calculation"));
        }

        // ───── Step 5: Build and save slip ─────
        BigDecimal grossRounded = PayrollMoney.round(totalEarnings);
        BigDecimal dedRounded = PayrollMoney.round(totalDeductions);
        BigDecimal netRounded = PayrollMoney.round(PayrollMoney.subtract(totalEarnings, totalDeductions));
        BigDecimal employerContribRounded = PayrollMoney.round(totalEmployerContribution);

        SalarySlip slip = SalarySlip.builder()
                .status(SalarySlip.SlipStatus.GENERATED)
                .organisation(org)
                .employee(assignment.getEmployee())
                .assignment(assignment)
                .payRun(payRun)
                .workingDays(workingDays)
                .paymentDays(paymentDays)
                .lopDays(lopDays)
                .grossPay(PayrollMoney.toDouble(grossRounded))
                .totalDeductions(PayrollMoney.toDouble(dedRounded))
                .statutoryContributionOrg(PayrollMoney.toDouble(employerContribRounded))
                .netPay(PayrollMoney.toDouble(netRounded))
                .components(slipComponents)
                .build();

        slipComponents.forEach(c -> c.setSalarySlip(slip));
        slip.setComponents(slipComponents);

        slipRepository.save(slip);

        SalarySlipDTO dto = mapToDTO(slip);
        log.debug("Salary slip generated for employee {}", assignment.getEmployee().getId());

        return dto;
    }

    // Convert BigDecimal component map back to Double for statutory engine interface
    private Map<SalaryComponent, Double> convertComponentMapToDouble(Map<SalaryComponent, BigDecimal> bdMap) {
        Map<SalaryComponent, Double> result = new HashMap<>();
        for (var entry : bdMap.entrySet()) {
            result.put(entry.getKey(), PayrollMoney.toDouble(entry.getValue()));
        }
        return result;
    }

    private Map<String, Object> buildContext(EmployeeSalaryAssignment assignment, Organisation org) {
        double basePay = Optional.ofNullable(assignment.getBasePay()).orElse(0.0);
        double varPay = Optional.ofNullable(assignment.getVariablePay()).orElse(0.0);
        Map<String, Object> ctx = new HashMap<>();
        ctx.put("BASE", basePay);
        ctx.put("BASEPAY", basePay);
        ctx.put("VARPAY", varPay);
        ctx.put("COUNTRY", org.getCountryCode());
        ctx.put("ORG_ID", org.getId());
        ctx.put("DATE_NOW", LocalDate.now());
        return ctx;
    }

    @Override
    public double computeComponentAmount(SalaryComponent comp, Map<String, Object> context) {
        log.info("--- computeComponentAmount START ---");
        log.info("Component: {} ({})", comp.getName(), comp.getAbbreviation());
        log.info("Calculation Type: {}", comp.getCalculationType());
        log.info("Formula from DB: '{}'", comp.getFormula());
        log.info("Context keys available: {}", context.keySet());

        double resultAmount = switch (comp.getCalculationType()) {
            case FIXED -> Optional.ofNullable(comp.getAmount()).orElse(0.0);
            case FORMULA -> FormulaExpressionEvaluator.evaluate(comp.getFormula(), context);
            case PERCENTAGE -> {
                if (comp.getFormula() != null && !comp.getFormula().isBlank()) {
                    log.info("Processing percentage via formula: {}", comp.getFormula());
                    yield FormulaExpressionEvaluator.evaluate(comp.getFormula(), context);
                }
                double base = context.containsKey("BASE") ? ((Number) context.get("BASE")).doubleValue() : 0.0;
                double percent = Optional.ofNullable(comp.getAmount()).orElse(0.0);
                log.debug("Percentage component computed");
                yield base * (percent / 100.0);
            }
        };

        log.debug("Computed amount for {}", comp.getAbbreviation());
        log.info("--- computeComponentAmount END ---");
        return resultAmount;
    }

    private Map<String, Double> calculateAttendanceStats(Long employeeId, LocalDate from, LocalDate to) {
        List<AttendanceSummary> records = attendanceSummaryRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(employeeId, from, to);

        double present = 0, half = 0, holiday = 0, weekOff = 0, onLeave = 0, absent = 0, shortDay = 0;

        for (AttendanceSummary rec : records) {
            if (rec.getStatus() == null)
                continue;
            switch (rec.getStatus()) {
                case PRESENT -> present++;
                case HALF_DAY -> half++;
                case SHORT_DAY -> shortDay++;
                case HOLIDAY, HOLIDAY_WORKED -> holiday++;
                case WEEK_OFF, WEEK_OFF_WORKED -> weekOff++;
                case ABSENT -> absent++;
                case ON_LEAVE -> onLeave++;
                default -> log.warn("⚠️ Unhandled attendance status '{}' for employee {} — skipping",
                        rec.getStatus(), employeeId);
            }
        }

        long daysInPeriod = ChronoUnit.DAYS.between(from, to) + 1;

        double halfEquivalent = half + shortDay;
        double paymentDays = present + onLeave + holiday + weekOff + (halfEquivalent / 2.0);
        double lopDays = daysInPeriod - paymentDays;

        Map<String, Double> map = new HashMap<>();
        map.put("WORKING_DAYS", (double) daysInPeriod);
        map.put("PAYMENT_DAYS", paymentDays);
        map.put("LOP_DAYS", lopDays);
        return map;
    }

    private SalarySlipDTO mapToDTO(SalarySlip slip) {
        EmployeeSalaryAssignment assignment = slip.getAssignment();
        Employee emp = slip.getEmployee();
        EmployeeBank bank = emp.getPrimaryBankAccount();
        return SalarySlipDTO.builder()
                .id(slip.getId())
                .employeeId(slip.getEmployee().getId())
                .employeeName(emp.getFirstName() + " " + emp.getLastName())
                .employeeCode(emp.getEmployeeCode())
                .departmentName(emp.getDepartment().getName())
                .designationName(emp.getDesignation().getTitle())
                .panNumber(emp.getPanNumber())
                .uanNumber(emp.getUanNumber())
                .assignmentId(slip.getAssignment().getId())
                .payRunId(slip.getPayRun().getId())
                .basePay(slip.getAssignment().getBasePay())
                .grossPay(slip.getGrossPay())
                .netPay(slip.getNetPay())
                .totalDeductions(slip.getTotalDeductions())
                .monthlyGrossTarget(assignment.getMonthlyGrossTarget())
                .monthlyNetTarget(assignment.getMonthlyNetTarget())
                .annualCtc(assignment.getAnnualCtc())
                .targetBreakdownJson(assignment.getTargetBreakdownJson())
                .bankName(bank != null ? bank.getBankName() : null)
                .bankBranch(bank != null ? bank.getBranch() : null)
                .bankAccountNumber(bank != null ? bank.getAccountNumber() : null)
                .bankIfscCode(bank != null ? bank.getIfscCode() : null)
                .workingDays(slip.getWorkingDays())
                .paymentDays(slip.getPaymentDays())
                .lopDays(slip.getLopDays())
                .fromDate(slip.getFromDate())
                .toDate(slip.getToDate())
                .pdfUrl(slip.getPdfUrl())
                .pdfPath(slip.getPdfPath())
                .components(
                        slip.getComponents().stream()
                                .map(c -> SalarySlipComponentDTO.builder()
                                        .id(c.getId())
                                        .componentId(c.getComponent() != null ? c.getComponent().getId() : null)
                                        .componentName(c.getComponentName())
                                        .componentAbbreviation(c.getComponentAbbreviation())
                                        .componentType(c.getComponentType())
                                        .isStatutory(c.getIsStatutory())
                                        .amount(c.getAmount())
                                        .calculationLog(c.getCalculationLog())
                                        .build())
                                .collect(Collectors.toList()))
                .build();
    }

    @Override
    public SalarySlipDTO calculateTotals(SalarySlipDTO slipDTO) {
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal ded = BigDecimal.ZERO;

        for (SalarySlipComponentDTO c : slipDTO.getComponents()) {
            BigDecimal amt = PayrollMoney.fromDouble(c.getAmount());
            if ("EARNING".equalsIgnoreCase(c.getComponentType())) {
                gross = PayrollMoney.add(gross, amt);
            } else if ("DEDUCTION".equalsIgnoreCase(c.getComponentType())) {
                ded = PayrollMoney.add(ded, amt);
            }
        }

        slipDTO.setGrossPay(PayrollMoney.toDouble(PayrollMoney.round(gross)));
        slipDTO.setTotalDeductions(PayrollMoney.toDouble(PayrollMoney.round(ded)));
        slipDTO.setNetPay(PayrollMoney.toDouble(PayrollMoney.round(PayrollMoney.subtract(gross, ded))));
        return slipDTO;
    }

    private double round(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    @Override
    public SalarySlipDTO recalculateDeductions(Long employeeId, Long payRunId) {
        return null;
    }

    private SalarySlipComponent createSlipComponent(SalaryComponent comp, String name, String abbr, String type,
            BigDecimal amount, String formula, Map<String, Object> context) {

        String detailedLog = String.format(
                "Formula: %s | Evaluated with %s | Result: %.2f",
                formula,
                context.entrySet().stream()
                        .map(e -> e.getKey() + "=" + e.getValue())
                        .collect(Collectors.joining(", ")),
                PayrollMoney.toDouble(amount));
        SalarySlipComponent slipComp = new SalarySlipComponent();
        slipComp.setComponent(comp);
        slipComp.setComponentName(name);
        slipComp.setComponentAbbreviation(abbr);
        slipComp.setComponentType(type);
        slipComp.setAmount(PayrollMoney.toDouble(PayrollMoney.round(amount)));
        slipComp.setCalculationLog(detailedLog);
        slipComp.setIsStatutory(false);
        return slipComp;
    }

    private SalarySlipComponent createStatutoryComponent(String name, BigDecimal amount, String log) {
        SalarySlipComponent statComp = new SalarySlipComponent();
        statComp.setComponentName(name);
        statComp.setComponentAbbreviation(name);
        statComp.setComponentType("DEDUCTION");
        statComp.setAmount(PayrollMoney.toDouble(PayrollMoney.round(amount)));
        statComp.setCalculationLog(log);
        statComp.setIsStatutory(true);
        return statComp;
    }

    // Overload for double compatibility
    private SalarySlipComponent createSlipComponent(SalaryComponent comp, String name, String abbr, String type,
            double amount, String formula, Map<String, Object> context) {
        return createSlipComponent(comp, name, abbr, type, PayrollMoney.fromDouble(amount), formula, context);
    }

    private SalarySlipComponent createStatutoryComponent(String name, double amount, String log) {
        return createStatutoryComponent(name, PayrollMoney.fromDouble(amount), log);
    }
}