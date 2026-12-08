package pl.wizytowka.identity.application.port.out;

import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateKind;

import java.util.List;
import java.util.Optional;

/** Własne treści e-maili transakcyjnych (D34). Brak wpisu = wszystkie języki używają wzoru. */
public interface EmailTemplateRepository {

    Optional<EmailTemplate> findByKind(EmailTemplateKind kind);

    List<EmailTemplate> findAll();

    /** @throws pl.wizytowka.shared.domain.ConcurrentModificationException przy niezgodności wersji */
    void save(EmailTemplate template);
}
