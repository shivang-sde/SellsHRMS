package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolution;
import com.sellspark.SellsHRMS.service.greetings.GreetingRecipientResolver;

@ExtendWith(MockitoExtension.class)
class GreetingRecipientResolverTest {

    @Mock
    private EmployeeRepository employeeRepository;

    private GreetingRecipientResolver resolver;
    private GreetingOccurrence occurrence;
    private Employee subject;
    private Employee colleague;
    private Employee duplicate;

    @BeforeEach
    void setUp() {
        resolver = new GreetingRecipientResolver(null, employeeRepository);
        Organisation organisation = Organisation.builder().id(10L).build();
        occurrence = GreetingOccurrence.builder().id(20L).organisation(organisation).build();
        subject = employee(1L, "Subject", "subject@Example.com");
        colleague = employee(2L, "Colleague", "colleague@example.com");
        duplicate = employee(3L, "Duplicate", "COLLEAGUE@example.com");
        when(employeeRepository.findByOrganisationIdAndDeletedFalseAndStatus(
                10L, Employee.EmployeeStatus.ACTIVE)).thenReturn(List.of(subject, colleague, duplicate));
    }

    @Test
    void personalAudienceTargetsOnlyTheSubject() {
        GreetingRecipientResolution result = resolver.resolve(
                occurrence, GreetingTemplateAudience.PERSONAL, subject.getId());

        assertEquals(1, result.recipients().size());
        assertEquals(subject.getId(), result.recipients().get(0).employeeId());
    }

    @Test
    void teamAudienceExcludesTheSubjectAndDedupesEmailAddresses() {
        GreetingRecipientResolution result = resolver.resolve(
                occurrence, GreetingTemplateAudience.TEAM, subject.getId());

        assertEquals(2, result.eligibleCount());
        assertEquals(1, result.recipients().size());
        assertEquals(colleague.getId(), result.recipients().get(0).employeeId());
        assertEquals("colleague@example.com", result.recipients().get(0).email());
        assertEquals(1, result.validCount());
    }

    @Test
    void organisationAudienceIsTenantScopedAndKeepsTheFirstUniqueRecipient() {
        GreetingRecipientResolution result = resolver.resolve(
                occurrence, GreetingTemplateAudience.ORGANISATION, null);

        assertEquals(3, result.eligibleCount());
        assertEquals(2, result.recipients().size());
        assertTrue(result.recipients().stream().anyMatch(r -> r.employeeId().equals(subject.getId())));
        assertTrue(result.recipients().stream().anyMatch(r -> r.employeeId().equals(colleague.getId())));
    }

    private static Employee employee(Long id, String firstName, String email) {
        return Employee.builder()
                .id(id)
                .organisation(Organisation.builder().id(10L).build())
                .firstName(firstName)
                .lastName("Person")
                .email(email)
                .status(Employee.EmployeeStatus.ACTIVE)
                .deleted(false)
                .build();
    }
}
