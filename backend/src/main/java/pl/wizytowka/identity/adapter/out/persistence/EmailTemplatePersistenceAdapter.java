package pl.wizytowka.identity.adapter.out.persistence;

import org.springframework.stereotype.Component;
import pl.wizytowka.identity.application.port.out.EmailTemplateRepository;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.shared.application.Versions;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
class EmailTemplatePersistenceAdapter implements EmailTemplateRepository {

    private final EmailTemplateJpaRepository repository;

    EmailTemplatePersistenceAdapter(EmailTemplateJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<EmailTemplate> findByKind(EmailTemplateKind kind) {
        return repository.findById(kind).map(EmailTemplatePersistenceAdapter::toDomain);
    }

    @Override
    public List<EmailTemplate> findAll() {
        return repository.findAll().stream().map(EmailTemplatePersistenceAdapter::toDomain).toList();
    }

    @Override
    public void save(EmailTemplate template) {
        EmailTemplateJpaEntity entity = repository.findById(template.kind())
                .map(existing -> {
                    Versions.require(template.version(), existing.version);
                    return existing;
                })
                .orElseGet(() -> {
                    // pierwszy zapis rodzaju: domena zna go jako „same wzory” w wersji 0
                    Versions.require(template.version(), 0);
                    return new EmailTemplateJpaEntity(template.kind());
                });
        entity.updatedAt = template.updatedAt();
        entity.updatedBy = template.updatedBy();
        syncTexts(entity.texts, template.custom());
        // flush: wersja po zapisie jest od razu widoczna w odpowiedzi panelu
        repository.saveAndFlush(entity);
    }

    /** Aktualizuje zarządzaną mapę w miejscu (bez podmiany kolekcji). */
    private static void syncTexts(Map<String, EmailTemplateJpaEntity.Text> target,
                                  Map<CatalogLanguage, EmailContent> source) {
        target.keySet().removeIf(code -> CatalogLanguage.fromCode(code).map(l -> !source.containsKey(l)).orElse(true));
        source.forEach((language, content) -> {
            EmailTemplateJpaEntity.Text value = new EmailTemplateJpaEntity.Text(content.subject(), content.heading(),
                    content.body(), content.buttonLabel(), content.footnote());
            if (!value.equals(target.get(language.code()))) {
                target.put(language.code(), value);
            }
        });
    }

    private static EmailTemplate toDomain(EmailTemplateJpaEntity e) {
        Map<CatalogLanguage, EmailContent> custom = new EnumMap<>(CatalogLanguage.class);
        e.texts.forEach((code, text) -> CatalogLanguage.fromCode(code)
                .filter(e.kind::supports)
                .ifPresent(language -> custom.put(language, new EmailContent(text.subject, text.heading, text.body,
                        text.buttonLabel, text.footnote))));
        return EmailTemplate.restore(e.kind, custom, e.updatedAt, e.updatedBy, e.version);
    }
}
