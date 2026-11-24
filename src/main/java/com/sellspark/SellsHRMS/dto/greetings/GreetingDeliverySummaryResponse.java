package com.sellspark.SellsHRMS.dto.greetings;

import java.time.LocalDateTime;

import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;

public record GreetingDeliverySummaryResponse(
        Long id,
        Long employeeId,
        String employeeName,
        GreetingDeliveryStatus status,
        Integer attemptCount,
        String failureCode,
        LocalDateTime createdAt,
        LocalDateTime sentAt,
        LocalDateTime nextAttemptAt) {

    public static GreetingDeliverySummaryResponse from(
            com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery delivery,
            String employeeName) {
        return new GreetingDeliverySummaryResponse(
                delivery.getId(),
                delivery.getEmployee().getId(),
                employeeName,
                delivery.getStatus(),
                delivery.getAttemptCount(),
                delivery.getFailureCode(),
                delivery.getCreatedAt(),
                delivery.getSentAt(),
                delivery.getNextAttemptAt());
    }
}
