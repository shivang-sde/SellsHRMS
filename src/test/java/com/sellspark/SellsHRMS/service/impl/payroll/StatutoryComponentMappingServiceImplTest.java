package com.sellspark.SellsHRMS.service.impl.payroll;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.payroll.StatutoryComponentMappingDTO;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.payroll.SalaryComponent;
import com.sellspark.SellsHRMS.entity.payroll.StatutoryComponent;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.payroll.SalaryComponentRepository;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentMappingRepository;
import com.sellspark.SellsHRMS.repository.payroll.StatutoryComponentRepository;

@ExtendWith(MockitoExtension.class)
class StatutoryComponentMappingServiceImplTest {

    @Mock private StatutoryComponentMappingRepository mappingRepository;
    @Mock private StatutoryComponentRepository statutoryComponentRepository;
    @Mock private SalaryComponentRepository salaryComponentRepository;
    @Mock private OrganisationRepository organisationRepository;

    @InjectMocks
    private StatutoryComponentMappingServiceImpl service;

    @Test
    void createMapping_throwsWhenNoRules() {
        StatutoryComponent sc = new StatutoryComponent();
        sc.setId(1L);
        sc.setRules(List.of());
        when(statutoryComponentRepository.findById(1L)).thenReturn(java.util.Optional.of(sc));

        StatutoryComponentMappingDTO dto = new StatutoryComponentMappingDTO();
        dto.setStatutoryComponentId(1L);
        dto.setSalaryComponentId(2L);
        dto.setOrganisationId(3L);

        assertThrows(InvalidOperationException.class, () -> service.createMapping(dto));
    }

    @Test
    void createMapping_throwsWhenComponentMissing() {
        when(statutoryComponentRepository.findById(1L)).thenReturn(java.util.Optional.empty());

        StatutoryComponentMappingDTO dto = new StatutoryComponentMappingDTO();
        dto.setStatutoryComponentId(1L);
        dto.setSalaryComponentId(2L);
        dto.setOrganisationId(3L);

        assertThrows(ResourceNotFoundException.class, () -> service.createMapping(dto));
    }
}
