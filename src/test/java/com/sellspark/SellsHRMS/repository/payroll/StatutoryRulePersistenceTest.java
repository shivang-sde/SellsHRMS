package com.sellspark.SellsHRMS.repository.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.sellspark.SellsHRMS.entity.payroll.StatutoryComponent;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryRule;
import com.sellspark.SellsHRMS.notification.util.AesEncryptionUtil;

import jakarta.persistence.EntityManager;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:statutoryrule;MODE=MySQL;NON_KEYWORDS=MONTH,YEAR,DAY,VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "notification.encryption.key=0123456789abcdef0123456789abcdef"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(AesEncryptionUtil.class)
class StatutoryRulePersistenceTest {

    @Autowired
    private StatutoryComponentRepository componentRepository;
    @Autowired
    private StatutoryRuleRepository ruleRepository;
    @Autowired
    private EntityManager entityManager;

    private StatutoryComponent newComponent() {
        StatutoryComponent c = new StatutoryComponent();
        c.setCode("EPF");
        c.setName("EPF");
        c.setIsActive(true);
        return componentRepository.saveAndFlush(c);
    }

    private StatutoryRule reload(Long id) {
        entityManager.clear();
        return ruleRepository.findById(id).orElseThrow();
    }

    @Test
    void omittedVersionAndActive_persistDefaults() {
        StatutoryComponent comp = newComponent();

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(comp);
        rule.setDeductionCycle(StatutoryRule.DeductionCycle.MONTHLY);
        // version and active intentionally omitted

        StatutoryRule saved = ruleRepository.saveAndFlush(rule);
        assertNotNull(saved.getId());

        StatutoryRule reloaded = reload(saved.getId());
        assertEquals(1, reloaded.getVersion());
        assertTrue(Boolean.TRUE.equals(reloaded.getActive()));
    }

    @Test
    void explicitValuesArePreserved() {
        StatutoryComponent comp = newComponent();

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(comp);
        rule.setDeductionCycle(StatutoryRule.DeductionCycle.MONTHLY);
        rule.setVersion(3);
        rule.setActive(false);

        StatutoryRule saved = ruleRepository.saveAndFlush(rule);
        assertNotNull(saved.getId());

        StatutoryRule reloaded = reload(saved.getId());
        assertEquals(3, reloaded.getVersion());
        assertFalse(Boolean.TRUE.equals(reloaded.getActive()));
    }

    @Test
    void updatingExistingRule_doesNotResetVersionOrActive() {
        StatutoryComponent comp = newComponent();

        StatutoryRule rule = new StatutoryRule();
        rule.setStatutoryComponent(comp);
        rule.setDeductionCycle(StatutoryRule.DeductionCycle.MONTHLY);
        rule.setVersion(2);
        rule.setActive(false);
        rule.setEmployeeContributionPercent(12.0);
        StatutoryRule saved = ruleRepository.saveAndFlush(rule);
        assertNotNull(saved.getId());

        saved.setEmployeeContributionPercent(10.0);
        StatutoryRule updated = ruleRepository.saveAndFlush(saved);

        StatutoryRule reloaded = reload(updated.getId());
        assertEquals(2, reloaded.getVersion());
        assertFalse(Boolean.TRUE.equals(reloaded.getActive()));
        assertEquals(10.0, reloaded.getEmployeeContributionPercent());
    }
}
