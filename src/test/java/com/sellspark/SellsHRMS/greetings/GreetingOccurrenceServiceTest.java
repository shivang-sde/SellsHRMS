package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingRecurrenceType;
import com.sellspark.SellsHRMS.exception.greetings.GreetingScheduleConflictException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingAdministratorContext;
import com.sellspark.SellsHRMS.service.greetings.GreetingOccurrenceService;
import com.sellspark.SellsHRMS.service.greetings.GreetingOrganisationContextService;
import com.sellspark.SellsHRMS.config.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class GreetingOccurrenceServiceTest {

    @Mock
    private GreetingOrganisationContextService contextService;
    @Mock
    private GreetingOccasionRepository occasionRepository;
    @Mock
    private GreetingOccurrenceRepository occurrenceRepository;
    @Mock
    private GreetingDeliveryRepository deliveryRepository;
    @InjectMocks
    private GreetingOccurrenceService service;

    @Test
    void storesLocalScheduleAndResolvedUtcTime() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("America/New_York")
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        LocalDateTime local = LocalDateTime.of(2027, 7, 4, 10, 0);

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(occurrenceRepository.findForUpdateByOrganisationOccasionAndYear(
                organisation.getId(), occasion.getId(), 2027)).thenReturn(Optional.empty());
        when(occurrenceRepository.save(any(GreetingOccurrence.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GreetingOccurrence result = service.schedule(principal, occasion.getId(), local);

        assertEquals(2027, result.getOccurrenceYear());
        assertEquals(local, result.getScheduledLocalDateTime());
        assertEquals(LocalDateTime.of(2027, 7, 4, 14, 0), result.getScheduledAtUtc());
    }

    @Test
    void cannotScheduleAnOccasionOutsideTheAuthenticatedOrganisation() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        LocalDateTime local = LocalDateTime.of(2027, 7, 4, 10, 0);

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(30L, organisation.getId()))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.schedule(principal, 30L, local));
        verify(occurrenceRepository, never()).save(any(GreetingOccurrence.class));
    }

    @Test
    void updatesAnExistingOccurrenceWithoutCreatingASecondRow() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("UTC")
                .build();
        GreetingOccurrence existing = GreetingOccurrence.builder()
                .id(40L)
                .organisation(organisation)
                .occasion(occasion)
                .occurrenceYear(2027)
                .scheduledLocalDateTime(LocalDateTime.of(2027, 7, 4, 9, 0))
                .timezone("UTC")
                .scheduledAtUtc(LocalDateTime.of(2027, 7, 4, 9, 0))
                .status(GreetingOccurrenceStatus.PENDING)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();
        LocalDateTime changed = LocalDateTime.of(2027, 7, 4, 11, 30);

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(occurrenceRepository.findForUpdateByOrganisationOccasionAndYear(
                organisation.getId(), occasion.getId(), 2027)).thenReturn(Optional.of(existing));
        when(deliveryRepository.findAllByOrganisation_IdAndOccurrence_Id(
                organisation.getId(), existing.getId())).thenReturn(java.util.List.of());
        when(occurrenceRepository.save(existing)).thenReturn(existing);

        GreetingOccurrence result = service.schedule(principal, occasion.getId(), changed, "America/New_York");

        assertEquals(40L, result.getId());
        assertEquals(changed, result.getScheduledLocalDateTime());
        assertEquals("America/New_York", result.getTimezone());
        assertEquals(LocalDateTime.of(2027, 7, 4, 15, 30), result.getScheduledAtUtc());
        verify(occurrenceRepository).save(existing);
        verify(occurrenceRepository, never()).existsByOrganisation_IdAndOccasion_IdAndOccurrenceYear(
                any(), any(), any());
    }

    @Test
    void blocksEditingWhenDeliveryHistoryIsIrreversible() {
        Organisation organisation = Organisation.builder().id(10L).build();
        User user = User.builder().id(20L).build();
        GreetingOccasion occasion = GreetingOccasion.builder()
                .id(30L)
                .organisation(organisation)
                .enabled(true)
                .recurrenceType(GreetingRecurrenceType.VARIABLE_ANNUAL_DATE)
                .timezone("UTC")
                .build();
        GreetingOccurrence existing = GreetingOccurrence.builder()
                .id(40L)
                .organisation(organisation)
                .occasion(occasion)
                .occurrenceYear(2027)
                .scheduledLocalDateTime(LocalDateTime.of(2027, 7, 4, 9, 0))
                .timezone("UTC")
                .scheduledAtUtc(LocalDateTime.of(2027, 7, 4, 9, 0))
                .status(GreetingOccurrenceStatus.PENDING)
                .build();
        GreetingDelivery delivery = GreetingDelivery.builder()
                .status(GreetingDeliveryStatus.SENT)
                .build();
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).organisationId(organisation.getId()).build();

        when(contextService.requireAdministrator(principal))
                .thenReturn(new GreetingAdministratorContext(user, organisation));
        when(occasionRepository.findByIdAndOrganisation_Id(occasion.getId(), organisation.getId()))
                .thenReturn(Optional.of(occasion));
        when(occurrenceRepository.findForUpdateByOrganisationOccasionAndYear(
                organisation.getId(), occasion.getId(), 2027)).thenReturn(Optional.of(existing));
        when(deliveryRepository.findAllByOrganisation_IdAndOccurrence_Id(
                organisation.getId(), existing.getId())).thenReturn(java.util.List.of(delivery));

        assertThrows(GreetingScheduleConflictException.class,
                () -> service.schedule(principal, occasion.getId(),
                        LocalDateTime.of(2027, 7, 4, 11, 0), "UTC"));
        verify(occurrenceRepository, never()).save(any(GreetingOccurrence.class));
    }
}
