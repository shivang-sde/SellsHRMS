package com.sellspark.SellsHRMS.service.greetings;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingDeliveryRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccurrenceRepository;

import lombok.RequiredArgsConstructor;

/**
 * Inserts deliveries one at a time in independent transactions, so a unique-constraint
 * race rolls back only that insert and never poisons a caller's ambient transaction.
 * The occurrence must already be committed when preparation runs.
 */
@Component
@RequiredArgsConstructor
public class GreetingDeliveryWriter {

    private final GreetingDeliveryRepository deliveryRepository;
    private final GreetingOccurrenceRepository occurrenceRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean createIfAbsent(GreetingDelivery delivery) {
        GreetingOccurrence occurrence = occurrenceRepository.findById(delivery.getOccurrence().getId())
                .orElseThrow(() -> new GreetingNotFoundException("Greeting occurrence not found"));
        if (!occurrence.getStatus().allowsDeliveryActivity()) {
            throw new IllegalStateException("Greeting occurrence status " + occurrence.getStatus()
                    + " does not allow delivery activity");
        }
        if (deliveryRepository.existsByOrganisation_IdAndOccurrence_IdAndEmployee_IdAndAudience(
                delivery.getOrganisation().getId(),
                delivery.getOccurrence().getId(),
                delivery.getEmployee().getId(),
                delivery.getAudience() == null ? GreetingTemplateAudience.PERSONAL : delivery.getAudience())) {
            return false;
        }
        deliveryRepository.saveAndFlush(delivery);
        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public boolean existsAfterConflict(GreetingDelivery delivery) {
        return deliveryRepository.existsByOrganisation_IdAndOccurrence_IdAndEmployee_IdAndAudience(
                delivery.getOrganisation().getId(),
                delivery.getOccurrence().getId(),
                delivery.getEmployee().getId(),
                delivery.getAudience() == null ? GreetingTemplateAudience.PERSONAL : delivery.getAudience());
    }
}
