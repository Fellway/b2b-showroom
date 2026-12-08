package pl.wizytowka.identity.domain;

import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Treść jednego rodzaju e-maila transakcyjnego zmieniona przez markę (D34). Agregat trzyma wyłącznie
 * <strong>własne</strong> treści per język; język bez własnej treści używa wzoru z {@link EmailTemplateDefaults},
 * więc „przywróć domyślny” to po prostu usunięcie własnej treści. Bez historii wersji — {@code version} służy
 * tylko optymistycznemu blokowaniu edycji w panelu.
 *
 * <p>Identyfikatorem jest rodzaj e-maila (zestaw zamknięty, najwyżej jeden agregat na rodzaj).</p>
 */
public final class EmailTemplate {

    private final EmailTemplateKind kind;
    private final Map<CatalogLanguage, EmailContent> custom;
    private Instant updatedAt;
    private UUID updatedBy;
    private final long version;

    private EmailTemplate(EmailTemplateKind kind, Map<CatalogLanguage, EmailContent> custom, Instant updatedAt,
                          UUID updatedBy, long version) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.custom = new EnumMap<>(CatalogLanguage.class);
        this.custom.putAll(Objects.requireNonNull(custom, "custom"));
        this.updatedAt = updatedAt;
        this.updatedBy = updatedBy;
        this.version = version;
    }

    /** Rodzaj bez żadnej własnej treści — wszystkie języki używają wzoru. */
    public static EmailTemplate defaults(EmailTemplateKind kind) {
        return new EmailTemplate(kind, Map.of(), null, null, 0);
    }

    public static EmailTemplate restore(EmailTemplateKind kind, Map<CatalogLanguage, EmailContent> custom,
                                        Instant updatedAt, UUID updatedBy, long version) {
        return new EmailTemplate(kind, custom, updatedAt, updatedBy, version);
    }

    /**
     * Ustawia własną treść w języku {@code language}.
     *
     * @throws pl.wizytowka.shared.domain.InvalidValueException gdy treść używa niedozwolonej zmiennej
     * @throws BusinessRuleViolationException gdy ten e-mail nie wychodzi w danym języku
     */
    public void customize(CatalogLanguage language, EmailContent content, UUID actor, Instant now) {
        requireSupported(language);
        Objects.requireNonNull(content, "content").validateFor(kind);
        custom.put(language, content);
        touch(actor, now);
    }

    /** Wraca do wzoru w języku {@code language} (bez efektu, gdy własnej treści nie było). */
    public void resetToDefault(CatalogLanguage language, UUID actor, Instant now) {
        requireSupported(language);
        if (custom.remove(language) != null) {
            touch(actor, now);
        }
    }

    /** Treść, z którą wiadomość faktycznie wyjdzie: własna w danym języku, a bez niej — wzór w tym języku. */
    public EmailContent effective(CatalogLanguage requested) {
        CatalogLanguage language = kind.resolve(requested);
        EmailContent own = custom.get(language);
        return own != null ? own : EmailTemplateDefaults.content(kind, language);
    }

    public boolean isCustomized(CatalogLanguage language) {
        return custom.containsKey(language);
    }

    private void requireSupported(CatalogLanguage language) {
        if (!kind.supports(Objects.requireNonNull(language, "language"))) {
            throw new BusinessRuleViolationException("identity.email-template.language",
                    "E-mail " + kind.slug() + " is not sent in language " + language.code());
        }
    }

    private void touch(UUID actor, Instant now) {
        this.updatedAt = Objects.requireNonNull(now, "now");
        this.updatedBy = actor;
    }

    public EmailTemplateKind kind() { return kind; }
    public Map<CatalogLanguage, EmailContent> custom() { return Collections.unmodifiableMap(custom); }
    public Instant updatedAt() { return updatedAt; }
    public UUID updatedBy() { return updatedBy; }
    public long version() { return version; }
}
