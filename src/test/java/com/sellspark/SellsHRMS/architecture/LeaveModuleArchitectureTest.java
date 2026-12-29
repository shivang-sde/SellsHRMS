package com.sellspark.SellsHRMS.architecture;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

import com.sellspark.SellsHRMS.repository.EmployeeLeaveBalanceRepository;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Developer guardrails that keep the reconciliation fixes from regressing:
 * G1 date-anchored leave years, G2 centralized balance writes, G3 link-only
 * attendance sync.
 */
class LeaveModuleArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.sellspark.SellsHRMS");

    private static final ArchRule G1 = noClasses()
            .that().resideInAPackage("..service.impl..")
            .and().haveNameNotMatching(
                    ".*\\.(LeaveServiceImpl|EmployeeServiceImpl|LeaveTypeServiceImpl"
                            + "|EmployeeDashboardServiceImpl|LeaveReconciliationServiceImpl)")
            .should().callMethod(LeaveService.class, "getCurrentLeaveYear", Long.class)
            .because("leave/attendance logic must use getLeaveYearForDate(startDate); "
                    + "getCurrentLeaveYear is only for UI defaults and initialization");

    /**
     * G2: only the owners of the balance lifecycle may touch the balance
     * repository. Future deductions cannot be written in random services.
     */
    private static final ArchRule G2 = noClasses()
            .that().haveNameNotMatching(
                    ".*\\.(LeaveServiceImpl|LeaveReconciliationServiceImpl|LeaveBalanceGuard"
                            + "|LeaveBalanceCalculator|LeaveTypeServiceImpl|LeaveBalanceAdjustmentServiceImpl"
                            + "|LeaveYearRolloverServiceImpl|LeaveMonthlyAccrualServiceImpl)")
            .should().callMethodWhere(target(owner(assignableTo(EmployeeLeaveBalanceRepository.class))))
            .because("balance rows must only be mutated by LeaveServiceImpl/heal/adjustments "
                    + "and read via LeaveBalanceGuard");

    private static final ArchRule G3 = noClasses()
            .that().haveSimpleName("AttendanceLeaveSyncServiceImpl")
            .should().dependOnClassesThat().haveSimpleName("EmployeeLeaveBalanceRepository")
            .orShould().dependOnClassesThat().haveSimpleName("LeaveService")
            .because("attendance sync only links summaries to leaves; deduction is the leave service's job");

    @Test
    void g1LeaveYearMustBeDerivedFromTheLeaveDate() {
        assertDoesNotThrow(() -> G1.check(CLASSES));
    }

    @Test
    void g2BalanceAccessStaysInTheLeaveModule() {
        assertDoesNotThrow(() -> G2.check(CLASSES));
    }

    @Test
    void g3AttendanceSyncNeverTouchesBalancesOrLeaveService() {
        assertDoesNotThrow(() -> G3.check(CLASSES));
    }
}
