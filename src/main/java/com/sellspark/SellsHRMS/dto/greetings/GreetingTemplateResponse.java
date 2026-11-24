package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;

public record GreetingTemplateResponse(
        Long id,
        String occasionKey,
        Integer version,
        String subject,
        String htmlBody,
        boolean active) {

    public static GreetingTemplateResponse from(GreetingTemplateDefault template) {
        return new GreetingTemplateResponse(
                template.getId(),
                template.getOccasionKey(),
                template.getVersion(),
                template.getSubject(),
                template.getHtmlBody(),
                Boolean.TRUE.equals(template.getActive()));
    }
}
