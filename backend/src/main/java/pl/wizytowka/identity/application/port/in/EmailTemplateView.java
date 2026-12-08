package pl.wizytowka.identity.application.port.in;

import pl.wizytowka.identity.domain.EmailAudience;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateDefaults;
import pl.wizytowka.identity.domain.EmailVariable;

import java.time.Instant;
import java.util.List;

/**
 * Szablon e-maila w panelu: obowiązująca treść i wzór w każdym języku.
 *
 * @param variables dozwolone zmienne w zapisie z nawiasami, np. {@code {brand}}
 * @param version   do optymistycznego blokowania zapisu i przywracania wzoru
 */
public record EmailTemplateView(String kind, EmailAudience audience, List<String> variables,
                                List<LanguageContent> contents, Instant updatedAt, long version) {

    /**
     * @param customized czy marka zapisała własną treść (inaczej {@code content} = {@code defaultContent})
     */
    public record LanguageContent(String language, boolean customized, EmailContent content,
                                  EmailContent defaultContent) {
    }

    public static EmailTemplateView of(EmailTemplate template) {
        var kind = template.kind();
        return new EmailTemplateView(kind.slug(), kind.audience(),
                kind.variables().stream().map(EmailVariable::placeholder).toList(),
                kind.languages().stream().map(language -> new LanguageContent(language.code(),
                        template.isCustomized(language), template.effective(language),
                        EmailTemplateDefaults.content(kind, language))).toList(),
                template.updatedAt(), template.version());
    }
}
