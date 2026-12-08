package pl.wizytowka.identity.application.port.in;

import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.shared.domain.CatalogLanguage;

/** Treść, z którą wychodzi e-mail transakcyjny: własna treść marki albo wzór (D34). */
public interface EmailTemplateQuery {

    EmailContent effectiveContent(EmailTemplateKind kind, CatalogLanguage language);
}
