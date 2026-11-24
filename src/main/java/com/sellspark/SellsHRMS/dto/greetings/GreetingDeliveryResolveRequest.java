package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;

public record GreetingDeliveryResolveRequest(
        GreetingDeliveryStatus targetStatus,
        String failureCode,
        String reason) {

}
