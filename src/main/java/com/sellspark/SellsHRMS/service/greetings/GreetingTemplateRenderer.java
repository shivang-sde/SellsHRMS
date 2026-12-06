package com.sellspark.SellsHRMS.service.greetings;

import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.stereotype.Component;

@Component
public class GreetingTemplateRenderer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile(
        "\\{\\{([A-Za-z][A-Za-z0-9]*)\\}\\}");
    private static final Pattern UNSAFE_TEMPLATE_SYNTAX = Pattern.compile(
            "\\$\\{|\\*\\{|@\\{|#\\{|~\\{|\\[\\[|\\]\\]|<\\s*[#@%]|\\{%|%>|"
                    + "#\\s*(?:set|if|elseif|foreach|parse|evaluate)\\s*\\(|\\bth:",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_ACTIVE_CONTENT = Pattern.compile(
            "url\\s*\\(|expression\\s*\\(|@import|-moz-binding|behavior\\s*:",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> URL_ATTRIBUTES = Set.of(
            "href", "src", "srcset", "background", "poster", "action", "formaction", "cite", "longdesc",
            "manifest", "xlink:href");
    private static final PolicyFactory HTML_POLICY = new HtmlPolicyBuilder()
            .allowElements(
                    "a", "p", "br", "strong", "b", "em", "i", "u", "ul", "ol", "li", "blockquote",
                    "h1", "h2", "h3", "h4", "hr", "div", "span", "table", "thead", "tbody", "tfoot",
                    "tr", "td", "th", "img")
            .allowWithoutAttributes("a", "span", "img")
            .allowAttributes("href", "title").onElements("a")
            .allowAttributes("src", "alt", "title", "width", "height", "align").onElements("img")
            .allowAttributes("width", "height", "border", "cellpadding", "cellspacing", "align", "bgcolor", "role")
            .onElements("table")
            .allowAttributes("width", "height", "colspan", "rowspan", "align", "valign", "bgcolor")
            .onElements("td", "th")
            .allowAttributes("align").onElements("p", "div", "h1", "h2", "h3", "h4")
            .allowUrlProtocols("http", "https", "mailto", "tel")
            .allowStyling()
            .requireRelNofollowOnLinks()
            .toFactory();

    public String sanitizeAndValidate(String html) {
        if (html == null || html.isBlank()) {
            throw new IllegalArgumentException("Greeting HTML body is required");
        }
        validateNoTemplateExpression(html);

        Document parsed = Jsoup.parseBodyFragment(html);
        for (Element element : parsed.body().getAllElements()) {
            String tag = element.normalName();
            if (UNSAFE_ELEMENTS.contains(tag)) {
                throw new IllegalArgumentException("Scripts and embedded content are not allowed in greetings");
            }
            for (org.jsoup.nodes.Attribute attribute : element.attributes()) {
                String attributeName = attribute.getKey().toLowerCase(Locale.ROOT);
                String attributeValue = attribute.getValue();
                if (attributeName.startsWith("on")) {
                    throw new IllegalArgumentException("Event-handler attributes are not allowed in greetings");
                }
                validateNoTemplateExpression(attributeName);
                validateNoTemplateExpression(attributeValue);
                if (attributeValue.contains("{") || attributeValue.contains("}")) {
                    throw new IllegalArgumentException("Placeholders are only supported in greeting text");
                }
                if (URL_ATTRIBUTES.contains(attributeName)
                        && !(("href".equals(attributeName) && "a".equals(tag))
                                || ("src".equals(attributeName) && "img".equals(tag)))) {
                    throw new IllegalArgumentException("URL attribute is not allowed on this greeting element");
                }
                if ("href".equals(attributeName) || "src".equals(attributeName)) {
                    validateUrl(tag, attributeName, attributeValue);
                }
                if ("style".equals(attributeName) && CSS_ACTIVE_CONTENT.matcher(attributeValue).find()) {
                    throw new IllegalArgumentException("Active CSS content and CSS URLs are not allowed in greetings");
                }
            }
        }
        validateTextNodes(parsed.body());

        // The HTML sanitizer inserts empty HTML comments between double braces
        // (e.g. {{ becomes {<!-- -->{) to break up potential template syntax.
        // Remove those comments so {{placeholderName}} remains intact for
        // placeholder validation and rendering.
        Document safe = Jsoup.parseBodyFragment(HTML_POLICY.sanitize(html).replace("<!-- -->", ""));
        validateTextNodes(safe.body());
        return safe.body().html();
    }

    public void validateSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Greeting subject is required");
        }
        validatePlaceholderString(subject);
    }

    public RenderedGreeting render(String subject, String html, Map<String, String> values) {
        validateSubject(subject);
        String safeHtml = sanitizeAndValidate(html);
        String renderedSubject = replace(subject, values);

        Document document = Jsoup.parseBodyFragment(safeHtml);
        NodeTraversor.traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode textNode) {
                    validatePlaceholderString(textNode.getWholeText());
                    textNode.text(replace(textNode.getWholeText(), values));
                }
            }

            @Override
            public void tail(Node node, int depth) {
            }
        }, document.body());
        return new RenderedGreeting(renderedSubject, document.body().html());
    }

    public boolean hasUnresolvedPlaceholders(String subject, String htmlBody) {
        return containsPlaceholderBraces(subject) || containsPlaceholderBraces(htmlBody);
    }

    private static void validateTextNodes(Element body) {
        NodeTraversor.traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode textNode) {
                    validatePlaceholderString(textNode.getWholeText());
                }
            }

            @Override
            public void tail(Node node, int depth) {
            }
        }, body);
    }

    private static void validatePlaceholderString(String value) {
        validateNoTemplateExpression(value);

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(value);
        StringBuilder withoutTokens = new StringBuilder();
        while (matcher.find()) {
            if (!GreetingTemplateContract.SUPPORTED_PLACEHOLDERS.contains(matcher.group(1))) {
                throw new IllegalArgumentException("Unsupported greeting template placeholder: " + matcher.group(1));
            }
            matcher.appendReplacement(withoutTokens, "");
        }
        matcher.appendTail(withoutTokens);
        if (withoutTokens.indexOf("{{") >= 0 || withoutTokens.indexOf("}}") >= 0) {
            throw new IllegalArgumentException("Greeting placeholders must use {{placeholderName}} syntax");
        }
    }

    private static void validateNoTemplateExpression(String value) {
        if (UNSAFE_TEMPLATE_SYNTAX.matcher(value).find()) {
            throw new IllegalArgumentException("Executable template expressions are not supported");
        }
    }

    private static boolean containsPlaceholderBraces(String value) {
        return value != null && (value.contains("{{") || value.contains("}}"));
    }

    private static void validateUrl(String tag, String attributeName, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Greeting URL attributes must not be empty");
        }
        String trimmed = value.trim();
        if ("src".equals(attributeName) && "img".equals(tag)
                && trimmed.matches("/api/org-admin/greetings/assets/\\d+/content")) {
            return;
        }
        try {
            java.net.URI uri = new java.net.URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null) {
                throw new IllegalArgumentException("Greeting URLs must use an approved absolute URL scheme");
            }
            String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
            boolean allowed = "https".equals(normalizedScheme)
                    || ("a".equals(tag) && ("http".equals(normalizedScheme)
                            || "mailto".equals(normalizedScheme) || "tel".equals(normalizedScheme)));
            if (!allowed) {
                throw new IllegalArgumentException("Unsafe URL scheme in greeting template");
            }
        } catch (java.net.URISyntaxException exception) {
            throw new IllegalArgumentException("Invalid URL in greeting template", exception);
        }
    }

    private static final Set<String> UNSAFE_ELEMENTS = Set.of(
            "script", "style", "iframe", "object", "embed", "svg", "math", "form", "input", "button",
            "textarea", "select", "option", "video", "audio", "source", "track", "link", "meta", "base",
            "canvas", "applet", "frame", "frameset", "portal");

    private static String replace(String value, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(value);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find()) {
            String replacement = values.get(matcher.group(1));
            if (replacement == null) {
                throw new IllegalArgumentException("No preview value provided for placeholder: " + matcher.group(1));
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }

    public record RenderedGreeting(String subject, String htmlBody) {
    }

}
