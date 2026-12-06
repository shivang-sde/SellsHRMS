package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionCatalogRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingBulkOccasionImportService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccasionService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GreetingBulkOccasionImportServiceTest {

    @Mock
    private GreetingOrganisationContextService contextService;
    @Mock
    private GreetingOccasionCatalogRepository catalogRepository;
    @Mock
    private GreetingOccasionRepository occasionRepository;
    @Mock
    private GreetingOccasionService occasionService;

    @Test
    void previewAcceptsMmDdAndMarksDuplicatesSkipped() {
        Organisation organisation = Organisation.builder().id(10L).name("Northwind").build();
        User user = User.builder().id(1L).email("admin@northwind.test").build();
        when(contextService.requireAdministrator(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.existsByOrganisation_IdAndOccasionKey(anyLong(), anyString()))
                .thenReturn(false);

        GreetingBulkOccasionImportService service = new GreetingBulkOccasionImportService(
                contextService, catalogRepository, occasionRepository, occasionService);
        UserPrincipal principal = UserPrincipal.builder().id(1L).email("admin@northwind.test")
                .organisationId(10L).build();
        List<String[]> rows = List.of(
                new String[] { "Founders Day", "FESTIVAL", "FIXED_DATE", "01-15", "ANNUAL_DATE", "No" },
                new String[] { "Founders Day", "FESTIVAL", "FIXED_DATE", "01-15", "ANNUAL_DATE", "No" });

        var response = service.preview(principal, rows);

        assertEquals(1, response.validRows());
        assertEquals(1, response.skippedCount());
        assertEquals(0, response.invalidRows());
        assertEquals("VALID", response.results().get(0).status());
        assertEquals("SKIPPED", response.results().get(1).status());
    }
}
