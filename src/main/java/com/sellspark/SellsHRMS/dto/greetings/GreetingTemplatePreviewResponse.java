package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer.RenderedGreeting;

public record GreetingTemplatePreviewResponse(String subject, String htmlBody) {

    public static GreetingTemplatePreviewResponse from(RenderedGreeting greeting) {
        return new GreetingTemplatePreviewResponse(greeting.subject(), greeting.htmlBody());
    }
}
