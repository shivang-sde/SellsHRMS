package com.sellspark.SellsHRMS.dto.greetings;

import java.util.List;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;

public record GreetingTemplateOverrideResponse(
        Long id,
        GreetingTemplateAudience audience,
        GreetingTemplateMode templateMode,
        Long defaultTemplateId,
        Integer defaultTemplateVersion,
        String subject,
        String htmlBody,
        String savedCustomSubject,
        String savedCustomHtmlBody,
        List<Long> attachmentAssetIds) {
}
