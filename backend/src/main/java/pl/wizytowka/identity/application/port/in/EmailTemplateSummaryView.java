package pl.wizytowka.identity.application.port.in;

import pl.wizytowka.identity.domain.EmailAudience;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.time.Instant;
import java.util.List;

/**
 * Pozycja listy e-maili w panelu.
 *
 * @param languages  kody języków, w których e-mail wychodzi
 * @param customized kody języków z własną treścią marki (pozostałe używają wzoru)
 */
public record EmailTemplateSummaryView(String kind, EmailAudience audience, List<String> languages,
                                       List<String> customized, Instant updatedAt) {

    static EmailTemplateSummaryView of(EmailTemplate template) {
        return new EmailTemplateSummaryView(template.kind().slug(), template.kind().audience(),
                template.kind().languages().stream().map(CatalogLanguage::code).toList(),
                template.kind().languages().stream().filter(template::isCustomized).map(CatalogLanguage::code).toList(),
                template.updatedAt());
    }

    public static List<EmailTemplateSummaryView> of(List<EmailTemplate> templates) {
        return templates.stream().map(EmailTemplateSummaryView::of).toList();
    }
}
