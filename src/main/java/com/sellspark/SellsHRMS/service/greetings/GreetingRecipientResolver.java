package com.sellspark.SellsHRMS.service.greetings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingRecipientResolver {

    private final GreetingOccurrenceRepository occurrenceRepository;
    private final EmployeeRepository employeeRepository;

    @Transactional(readOnly = true)
    public GreetingRecipientResolution resolve(Long occurrenceId) {
        GreetingOccurrence occurrence = occurrenceRepository.findById(occurrenceId)
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        return resolve(occurrence, GreetingTemplateAudience.ORGANISATION, null);
    }

    @Transactional(readOnly = true)
    public GreetingRecipientResolution resolve(GreetingOccurrence occurrence) {
        return resolve(occurrence, GreetingTemplateAudience.ORGANISATION, null);
    }

    /**
     * Resolves recipients for an occurrence and audience.
     *
     * @param occurrence   the scheduled occurrence
     * @param audience     PERSONAL (subject only), TEAM (colleagues excluding subject),
     *                     ORGANISATION (all eligible employees)
     * @param subjectEmployeeId the employee the occasion is about (for PERSONAL/TEAM);
     *                         null for ORGANISATION
     */
    @Transactional(readOnly = true)
    public GreetingRecipientResolution resolve(GreetingOccurrence occurrence, GreetingTemplateAudience audience,
            Long subjectEmployeeId) {
        Long organisationId = occurrence.getOrganisation().getId();
        List<Employee> allEmployees = employeeRepository
                .findByOrganisationIdAndDeletedFalseAndStatusOrderByIdDesc(organisationId,
                        Employee.EmployeeStatus.ACTIVE);

        List<Employee> targetEmployees;
        switch (audience) {
            case PERSONAL:
                if (subjectEmployeeId == null) {
                    targetEmployees = List.of();
                } else {
                    targetEmployees = allEmployees.stream()
                            .filter(e -> e.getId().equals(subjectEmployeeId))
                            .toList();
                }
                break;
            case TEAM:
                targetEmployees = allEmployees.stream()
                        .filter(e -> subjectEmployeeId == null || !e.getId().equals(subjectEmployeeId))
                        .toList();
                break;
            case ORGANISATION:
            default:
                targetEmployees = allEmployees;
                break;
        }

        List<GreetingRecipientResolution.Recipient> recipients = new ArrayList<>();
        List<GreetingRecipientResolution.SkippedRecipient> skipped = new ArrayList<>();
        java.util.Set<String> seenEmails = new java.util.HashSet<>();
        int missingEmailCount = 0;
        int invalidEmailCount = 0;

        for (Employee employee : targetEmployees) {
            String name = employeeName(employee);
            String email = normalizeEmail(employee.getEmail());
            if (email == null) {
                missingEmailCount++;
                skipped.add(new GreetingRecipientResolution.SkippedRecipient(
                        employee.getId(), name, GreetingRecipientResolution.SkipReason.MISSING_EMAIL));
            } else if (!isValidEmail(email)) {
                invalidEmailCount++;
                skipped.add(new GreetingRecipientResolution.SkippedRecipient(
                        employee.getId(), name, GreetingRecipientResolution.SkipReason.INVALID_EMAIL));
            } else if (seenEmails.add(email.toLowerCase(Locale.ROOT))) {
                recipients.add(new GreetingRecipientResolution.Recipient(employee.getId(), name, email));
            }
            // shortcut: duplicate email addresses are deduped; the later employee gets no delivery row.
        }

        return new GreetingRecipientResolution(
                occurrence.getId(),
                organisationId,
                targetEmployees.size(),
                recipients.size(),
                missingEmailCount,
                invalidEmailCount,
                List.copyOf(recipients),
                List.copyOf(skipped));
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String trimmed = email.trim();
        int at = trimmed.lastIndexOf('@');
        if (at < 0) {
            return trimmed;
        }
        return trimmed.substring(0, at) + "@" + trimmed.substring(at + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean isValidEmail(String email) {
        if (email.length() > 254 || email.chars().anyMatch(Character::isWhitespace) || email.indexOf(',') >= 0) {
            return false;
        }
        try {
            InternetAddress address = new InternetAddress(email, true);
            address.validate();
            return email.equals(address.getAddress());
        } catch (AddressException exception) {
            return false;
        }
    }

    private static String employeeName(Employee employee) {
        String firstName = employee.getFirstName() == null ? "" : employee.getFirstName().trim();
        String lastName = employee.getLastName() == null ? "" : employee.getLastName().trim();
        String name = (firstName + " " + lastName).trim();
        return name.isEmpty() ? employee.getEmployeeCode() : name;
    }
}
