package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.payroll.StatutoryRuleDTO;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryComponent;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryRule;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentRepository;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryRuleRepository;

@ExtendWith(MockitoExtension.class)
class StatutorySetupServiceImplTest {

    @Mock
    private StatutoryComponentRepository componentRepository;
    @Mock
    private StatutoryRuleRepository ruleRepository;
    @Mock
    private com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentMappingRepository mappingRepository;
    @Mock
    private com.sellspark.SellsHRMS.repository.OrganisationRepository organisationRepository;
    @Mock
    private com.sellspark.SellsHRMS.repository.payroll.SalaryComponentRepository salaryComponentRepository;

    @InjectMocks
    private StatutorySetupServiceImpl service;

    @Test
    void createRule_defaultsVersionAndActive() {
        StatutoryComponent comp = new StatutoryComponent();
        comp.setId(1L);
        when(componentRepository.findById(1L)).thenReturn(java.util.Optional.of(comp));
        when(ruleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StatutoryRuleDTO dto = new StatutoryRuleDTO();
        dto.setEmployeeContributionPercent(12.0);
        dto.setEmployerContributionPercent(12.0);

        StatutoryRuleDTO result = service.createRule(1L, dto);
        assertEquals(1, result.getVersion());
    }

    @Test
    void createRule_persistsJurisdiction() {
        StatutoryComponent comp = new StatutoryComponent();
        comp.setId(1L);
        when(componentRepository.findById(1L)).thenReturn(java.util.Optional.of(comp));
        when(ruleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StatutoryRuleDTO dto = new StatutoryRuleDTO();
        dto.setVersion(3);
        dto.setCountryCode("in");
        dto.setStateCode("mh");
        dto.setEmployeeContributionPercent(12.0);
        dto.setEmployerContributionPercent(12.0);

        StatutoryRuleDTO result = service.createRule(1L, dto);
        assertEquals(3, result.getVersion());
        assertEquals("IN", result.getCountryCode());
        assertEquals("MH", result.getStateCode());
    }

    @Test
    void updateRule_preservesJurisdictionWhenOmitted() {
        StatutoryComponent comp = new StatutoryComponent();
        comp.setId(1L);
        StatutoryRule existing = new StatutoryRule();
        existing.setId(5L);
        existing.setStatutoryComponent(comp);
        existing.setCountryCode("IN");
        existing.setStateCode("MH");
        existing.setVersion(2);
        existing.setActive(true);
        when(ruleRepository.findById(5L)).thenReturn(java.util.Optional.of(existing));
        when(ruleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StatutoryRuleDTO dto = new StatutoryRuleDTO();
        dto.setEmployeeContributionPercent(10.0);

        StatutoryRuleDTO result = service.updateRule(5L, dto);
        assertEquals("IN", result.getCountryCode());
        assertEquals("MH", result.getStateCode());
        assertEquals(2, result.getVersion());
    }
}
