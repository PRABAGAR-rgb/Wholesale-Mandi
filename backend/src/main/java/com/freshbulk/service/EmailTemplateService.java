package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;
import java.util.Map;

/**
 * Renders branded Arun Wholesale Mandi HTML templates and generates clean plain-text alternatives.
 */
@Service
@RequiredArgsConstructor
public class EmailTemplateService {

    private final TemplateEngine templateEngine;
    private final MailConfig mailConfig;

    public RenderedEmail render(String templateName, String subjectHeading, Map<String, Object> variables) {
        Context context = new Context(Locale.ENGLISH);
        if (variables != null) {
            context.setVariables(variables);
        }
        context.setVariable("subjectHeading", subjectHeading);
        context.setVariable("frontendUrl", mailConfig.getFrontendUrl());

        String normalizedTemplate = templateName.startsWith("email/")
                ? templateName
                : "email/" + templateName;
        String html = templateEngine.process(normalizedTemplate, context);
        String plainText = toPlainTextFallback(subjectHeading, html);
        return new RenderedEmail(html, plainText);
    }

    private String toPlainTextFallback(String subjectHeading, String html) {
        String text = html
                .replaceAll("(?is)<style.*?>.*?</style>", " ")
                .replaceAll("(?is)<head.*?>.*?</head>", " ")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|h1|h2|h3|tr|li)>", "\n")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&middot;", "-")
                .replace("&nbsp;", " ")
                .replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
        if (text.isBlank()) {
            return subjectHeading;
        }
        return text;
    }

    public record RenderedEmail(String html, String plainText) {
    }
}
