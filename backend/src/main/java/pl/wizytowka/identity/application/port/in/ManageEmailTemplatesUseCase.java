package pl.wizytowka.identity.application.port.in;

import pl.wizytowka.identity.domain.AdminUserId;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.List;

/**
 * Treści e-maili transakcyjnych w panelu (D34). Odczyt i podgląd: ADMIN i EDITOR; zapis, przywrócenie wzoru
 * i wysyłka testowa: tylko ADMIN (reguły w SecurityConfig).
 */
public interface ManageEmailTemplatesUseCase {

    List<EmailTemplateSummaryView> overview();

    EmailTemplateView template(EmailTemplateKind kind);

    /**
     * Zapisuje własną treść w jednym języku.
     *
     * @throws pl.wizytowka.shared.domain.InvalidValueException gdy treść używa niedozwolonej zmiennej
     * @throws pl.wizytowka.shared.domain.ConcurrentModificationException przy nieaktualnej wersji
     */
    EmailTemplateView customize(EmailTemplateKind kind, CatalogLanguage language, long expectedVersion,
                                EmailContent content, AdminUserId actor);

    /** Usuwa własną treść w jednym języku — e-mail wraca do wzoru. */
    EmailTemplateView resetToDefault(EmailTemplateKind kind, CatalogLanguage language, long expectedVersion,
                                     AdminUserId actor);

    /** Składa (niezapisaną) treść w gotową wiadomość z przykładowymi wartościami zmiennych. */
    RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage language, EmailContent content);

    /** Wysyła podgląd (niezapisanej) treści na adres zalogowanego członka zespołu. */
    TestEmailResult sendTest(EmailTemplateKind kind, CatalogLanguage language, EmailContent content, AdminUserId actor);
}
