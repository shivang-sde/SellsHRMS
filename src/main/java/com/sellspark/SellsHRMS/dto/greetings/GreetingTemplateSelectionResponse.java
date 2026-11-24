package com.sellspark.SellsHRMS.dto.greetings;

import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateService.GreetingTemplateView;

public record GreetingTemplateSelectionResponse(
        String mode,
        Long defaultTemplateId,
        Integer defaultTemplateVersion,
        String subject,
        String htmlBody,
        String savedCustomSubject,
        String savedCustomHtmlBody) {

    public static GreetingTemplateSelectionResponse from(GreetingTemplateView view) {
        return new GreetingTemplateSelectionResponse(
                view.mode(),
                view.defaultTemplateId(),
                view.defaultTemplateVersion(),
                view.subject(),
                view.htmlBody(),
                view.savedCustomSubject(),
                view.savedCustomHtmlBody());
    }
}
