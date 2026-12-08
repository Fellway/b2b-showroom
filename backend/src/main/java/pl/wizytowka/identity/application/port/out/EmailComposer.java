package pl.wizytowka.identity.application.port.out;

import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

/**
 * Składanie e-maili do podglądu w panelu i wysyłka testowa (D34). Zmienne wypełnia przykładowymi wartościami
 * aplikacji (nazwa marki, czas ważności linku), a link przycisku prowadzi na stronę showroomu z przykładowym
 * tokenem — w ten sam układ, w którym wychodzą prawdziwe wiadomości.
 */
public interface EmailComposer {

    RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage language, EmailContent content);

    /** Wysyła wiadomość testową w tle; temat dostaje prefiks oznaczający test. */
    void sendTest(String to, RenderedEmail email);

    /** {@code false}, gdy wysyłka jest wyłączona (dev) i wiadomości trafiają tylko do logu. */
    boolean deliveryEnabled();
}
