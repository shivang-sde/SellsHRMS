package com.sellspark.SellsHRMS.greetings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer;
import com.sellspark.SellsHRMS.service.greetings.GreetingTemplateRenderer.RenderedGreeting;

class GreetingTemplateRendererTest {

    private final GreetingTemplateRenderer renderer = new GreetingTemplateRenderer();

    @Test
    void stripsUnsupportedMarkupAndRendersEscapedPlaceholderValues() {
        RenderedGreeting rendered = renderer.render(
                "Hello {{employeeName}}",
                "<p>Hello <strong>{{employeeName}}</strong></p><div>Extra</div>",
                Map.of(
                        "employeeName", "<img src=x onerror=alert(1)>",
                        "occasionName", "Diwali",
                        "organisationName", "Example Org",
                        "currentYear", "2026"));

        assertEquals("Hello <img src=x onerror=alert(1)>", rendered.subject());
        assertTrue(rendered.htmlBody().contains("&lt;img src=x onerror=alert(1)&gt;"));
        assertTrue(!rendered.htmlBody().contains("<img"));
        assertTrue(rendered.htmlBody().contains("<div"));
    }

    @Test
    void rejectsUnknownPlaceholdersAndExpressionSyntax() {
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello {{accountId}}", "<p>Hi</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<p th:text=\"${secret}\">Hi</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<p>{{employee.name}}</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<p>[[${secret}]]</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<#assign value = 'unsafe'><p>Hi</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<p>#set($value = 'unsafe')</p>", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.render("Hello", "<script>alert(1)</script>", Map.of()));
    }

    @Test
    void rendersOnlyTheApprovedPlaceholders() {
        RenderedGreeting rendered = renderer.render(
                "{{employeeName}} at {{organisationName}} celebrates {{occasionName}} {{currentYear}}",
                "<p>{{employeeName}} at {{organisationName}} celebrates {{occasionName}} {{currentYear}}</p>",
                Map.of(
                        "employeeName", "Aarav",
                        "organisationName", "Northwind",
                        "occasionName", "Founders Day",
                        "currentYear", "2026"));

        assertEquals("Aarav at Northwind celebrates Founders Day 2026", rendered.subject());
        assertTrue(rendered.htmlBody().contains("Aarav at Northwind celebrates Founders Day 2026"));
    }

    @Test
    void acceptsSupportedPlaceholdersInFormattedHtmlTextNodes() {
        String html = "<table role=\"presentation\" width=\"600\" style=\"border-collapse:collapse\">"
                + "<tr><td align=\"center\" style=\"color:#123456;text-align:center\">"
                + "<h2>Happy {{occasionName}}</h2>"
                + "<p>Dear <strong>{{employeeName}}</strong>, greetings from {{organisationName}}.</p>"
                + "<p>Celebrating with you in {{currentYear}}.</p>"
                + "</td></tr></table>";

        String sanitized = renderer.sanitizeAndValidate(html);
        RenderedGreeting rendered = renderer.render(
                "Hello {{employeeName}}",
                sanitized,
                Map.of(
                        "employeeName", "Aarav",
                        "organisationName", "Northwind",
                        "occasionName", "Founders Day",
                        "currentYear", "2026"));

        assertTrue(rendered.htmlBody().contains("Happy Founders Day"));
        assertTrue(rendered.htmlBody().contains("Dear <strong>Aarav</strong>"));
        assertTrue(rendered.htmlBody().contains("greetings from Northwind"));
        assertTrue(rendered.htmlBody().contains("in 2026"));
    }

    @Test
    void rendersTheExactGreetingPreviewHtmlWithOrganisationPlaceholder() {
        String html = "<div style=\"font-family:Arial, sans-serif;color:#24324a;background:#f4f7fb;padding:32px;text-align:left\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
                + "<tr><td><h2 style=\"font-family:Arial, sans-serif\">Warm wishes for you</h2>"
                + "<p>Wishing you happiness and success on this special occasion.</p>"
                + "<p>Warm regards,<br><strong>{{organisationName}}</strong></p>"
                + "</td></tr></table></div>";

        String sanitizedHtml = renderer.sanitizeAndValidate(html);
        assertTrue(sanitizedHtml.contains("{{organisationName}}"));

        RenderedGreeting rendered = renderer.render(
                "Warm wishes this Christmas.",
                sanitizedHtml,
                Map.of(
                        "employeeName", "Aarav Mehta",
                        "organisationName", "Sellspark",
                        "occasionName", "Christmas",
                        "currentYear", "2026"));

        assertEquals("Warm wishes this Christmas.", rendered.subject());
        assertTrue(rendered.htmlBody().contains("Sellspark"));
        assertTrue(!rendered.htmlBody().contains("{{organisationName}}"));
    }

    @Test
    void rejectsMalformedPlaceholderBraces() {
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>{{employeeName}</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>{employeeName}}</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>{{}}</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>{{employeeName</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>employeeName}}</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p>{{unknownName}}</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p title=\"{{employeeName}}\">Hello</p>"));
    }

    @Test
    void rendersSubjectAndRecipientAliasesSeparately() {
        RenderedGreeting rendered = renderer.render(
                "Celebrating {{subjectEmployeeName}}",
                "<p>Hi {{recipientEmployeeName}}, let us celebrate {{subjectEmployeeName}}.</p>",
                Map.of(
                        "recipientEmployeeName", "Aarav",
                        "subjectEmployeeName", "Riya",
                        "organisationName", "Northwind",
                        "occasionName", "Birthday",
                        "currentYear", "2026"));

        assertEquals("Celebrating Riya", rendered.subject());
        assertTrue(rendered.htmlBody().contains("Hi Aarav, let us celebrate Riya."));
    }

    @Test
    void detectsUnresolvedTokensInEitherSubjectOrRenderedHtml() {
        assertTrue(renderer.hasUnresolvedPlaceholders("Hello {{firstName}}", "<p>Hello</p>"));
        assertTrue(renderer.hasUnresolvedPlaceholders("Hello", "<p>{{employeeName}}</p>"));
        assertFalse(renderer.hasUnresolvedPlaceholders("Hello Aarav", "<p>Hello Aarav</p>"));
    }

    @Test
    void preservesAllowlistedEmailAttributesAndSanitizesInlineStyles() {
        String html = renderer.sanitizeAndValidate(
                "<table role=\"presentation\" width=\"600\" cellpadding=\"8\" cellspacing=\"0\" "
                        + "style=\"color:#123456;text-align:center;position:fixed\">"
                        + "<tr><td align=\"center\" bgcolor=\"#ffffff\">"
                        + "<a href=\"https://example.test/greetings\" title=\"Read more\">Open</a>"
                        + "<img src=\"https://example.test/logo.png\" alt=\"Organisation\" width=\"120\">"
                        + "</td></tr></table>");

        assertTrue(html.contains("role=\"presentation\""));
        assertTrue(html.contains("width=\"600\""));
        assertTrue(html.contains("href=\"https://example.test/greetings\""));
        assertTrue(html.contains("src=\"https://example.test/logo.png\""));
        assertTrue(html.contains("style=\""));
        assertTrue(!html.contains("position:"));
    }

    @Test
    void rejectsEventHandlersAndDangerousUrlsAndActiveContent() {
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p onclick=\"alert(1)\">Hello</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<a href=\"javascript:alert(1)\">open</a>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<img src=\"data:image/svg+xml,<svg onload=alert(1)>\">"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<p style=\"background-image:url(https://evil.test/x)\">Hello</p>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<form><p>Hello</p></form>"));
        assertThrows(IllegalArgumentException.class,
                () -> renderer.sanitizeAndValidate("<iframe src=\"https://example.test\"></iframe>"));
    }

    @Test
    void previewUsesTheSameSanitizationAndEscapingRulesAsStoredTemplates() {
        String stored = renderer.sanitizeAndValidate(
                "<p style=\"font-size:16px;color:#234567\">Hello {{employeeName}}</p>");
        RenderedGreeting preview = renderer.render(
                "Hello {{employeeName}}",
                stored,
                Map.of(
                        "employeeName", "<strong>Injected</strong>",
                        "occasionName", "Diwali",
                        "organisationName", "Example Org",
                        "currentYear", "2026"));

        assertTrue(preview.htmlBody().contains("style=\""));
        assertTrue(preview.htmlBody().contains("&lt;strong&gt;Injected&lt;/strong&gt;"));
        assertTrue(!preview.htmlBody().contains("<strong>Injected</strong>"));
    }
}
