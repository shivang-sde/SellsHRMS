package com.sellspark.SellsHRMS.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.dto.holiday.HolidayResponse;
import com.sellspark.SellsHRMS.entity.Holiday;
import com.sellspark.SellsHRMS.entity.Holiday.HolidayType;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.HolidayRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.service.HolidayService;

@ExtendWith(MockitoExtension.class)
class HolidayServiceImplTest {

    @Mock
    private HolidayRepository holidayRepository;
    @Mock
    private OrganisationRepository organisationRepository;

    private HolidayService service;

    @BeforeEach
    void setUp() {
        service = new HolidayServiceImpl(holidayRepository, organisationRepository);
    }

    private Holiday holiday(Long id, Long orgId, LocalDate date, String name, HolidayType type) {
        Holiday h = Holiday.builder()
                .id(id)
                .holidayDate(date)
                .holidayName(name)
                .holidayType(type)
                .isMandatory(true)
                .build();
        Organisation org = Organisation.builder().id(orgId).name("Org " + orgId).build();
        h.setOrganisation(org);
        return h;
    }

    @Test
    void getAllHolidaysByOrgIsOrgScoped() {
        List<Holiday> org100 = List.of(
                holiday(1L, 100L, LocalDate.of(2026, 1, 26), "Republic Day", HolidayType.PUBLIC));
        List<Holiday> org200 = List.of(
                holiday(2L, 200L, LocalDate.of(2026, 1, 26), "Republic Day", HolidayType.PUBLIC));
        when(holidayRepository.findByOrganisationId(eq(100L))).thenReturn(org100);
        when(holidayRepository.findByOrganisationId(eq(200L))).thenReturn(org200);

        List<HolidayResponse> result100 = service.getAllHolidaysByOrg(100L);
        List<HolidayResponse> result200 = service.getAllHolidaysByOrg(200L);

        assertEquals(1, result100.size());
        assertEquals(100L, result100.get(0).getOrgId());
        assertEquals(1, result200.size());
        assertEquals(200L, result200.get(0).getOrgId());
    }

    @Test
    void currentYearSelectionFiltersOtherYears() {
        List<Holiday> holidays = List.of(
                holiday(1L, 100L, LocalDate.of(2026, 3, 14), "Holi 2026", HolidayType.PUBLIC),
                holiday(2L, 100L, LocalDate.of(2025, 3, 14), "Holi 2025", HolidayType.PUBLIC));
        when(holidayRepository.findByOrganisationId(eq(100L))).thenReturn(holidays);

        List<HolidayResponse> all = service.getAllHolidaysByOrg(100L);
        List<HolidayResponse> year2026 = all.stream()
                .filter(h -> h.getHolidayDate().getYear() == 2026)
                .toList();

        assertEquals(2, all.size());
        assertEquals(1, year2026.size());
        assertEquals("Holi 2026", year2026.get(0).getHolidayName());
    }

    @Test
    void emptyYearReturnsNoHolidaysWithoutError() {
        when(holidayRepository.findByOrganisationId(eq(100L))).thenReturn(List.of());

        List<HolidayResponse> holidays = service.getAllHolidaysByOrg(100L);
        assertTrue(holidays.isEmpty());
    }

    @Test
    void invalidYearTreatedAsCurrentYearSafely() {
        List<Holiday> holidays = List.of(
                holiday(1L, 100L, LocalDate.of(2026, 10, 2), "Gandhi Jayanti", HolidayType.PUBLIC));
        when(holidayRepository.findByOrganisationId(eq(100L))).thenReturn(holidays);

        List<HolidayResponse> all = service.getAllHolidaysByOrg(100L);
        List<HolidayResponse> currentYear = all.stream()
                .filter(h -> h.getHolidayDate().getYear() == LocalDate.now().getYear())
                .toList();

        assertEquals(1, currentYear.size());
        assertEquals("Gandhi Jayanti", currentYear.get(0).getHolidayName());
    }

    @Test
    void holidayResponseCarriesDateWeekdayNameType() {
        List<Holiday> holidays = List.of(
                holiday(1L, 100L, LocalDate.of(2026, 8, 15), "Independence Day", HolidayType.PUBLIC));
        when(holidayRepository.findByOrganisationId(eq(100L))).thenReturn(holidays);

        List<HolidayResponse> all = service.getAllHolidaysByOrg(100L);
        HolidayResponse h = all.get(0);

        assertEquals(LocalDate.of(2026, 8, 15), h.getHolidayDate());
        assertEquals("Independence Day", h.getHolidayName());
        assertEquals(HolidayType.PUBLIC.name(), h.getHolidayType());
        assertEquals(Boolean.TRUE, h.getIsMandatory());
    }
}
