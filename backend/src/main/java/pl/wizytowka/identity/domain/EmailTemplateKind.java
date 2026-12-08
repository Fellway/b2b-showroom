package pl.wizytowka.identity.domain;

import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ResourceNotFoundException;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Rodzaje e-maili transakcyjnych kont kupców (D23) — każdy ma edytowalną treść (D34). Zestaw jest zamknięty:
 * nowy rodzaj to zmiana kodu, nie panelu, bo o tym, kiedy wiadomość wychodzi, decyduje aplikacja.
 */
public enum EmailTemplateKind {
    VERIFY_EMAIL("verify-email", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND, EmailVariable.VALIDITY)),
    ACCOUNT_EXISTS("account-exists", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND)),
    ACCOUNT_APPROVED("account-approved", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND)),
    ACCOUNT_REJECTED("account-rejected", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND)),
    PASSWORD_RESET("password-reset", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND, EmailVariable.VALIDITY)),
    ACCOUNT_DELETED("account-deleted", EmailAudience.BUYER, EnumSet.of(EmailVariable.BRAND)),
    STAFF_PENDING_BUYER("staff-pending-buyer", EmailAudience.STAFF, EnumSet.of(EmailVariable.BRAND));

    private final String slug;
    private final EmailAudience audience;
    private final Set<EmailVariable> variables;

    EmailTemplateKind(String slug, EmailAudience audience, Set<EmailVariable> variables) {
        this.slug = slug;
        this.audience = audience;
        this.variables = variables;
    }

    public String slug() {
        return slug;
    }

    public EmailAudience audience() {
        return audience;
    }

    /** Zmienne, które wolno użyć w treści tego e-maila. */
    public Set<EmailVariable> variables() {
        return EnumSet.copyOf(variables);
    }

    public boolean allows(EmailVariable variable) {
        return variables.contains(variable);
    }

    /** Języki, w których wiadomość może wyjść: kupcy — wszystkie, zespół marki — tylko polski. */
    public List<CatalogLanguage> languages() {
        return audience == EmailAudience.STAFF ? List.of(CatalogLanguage.DEFAULT) : List.of(CatalogLanguage.values());
    }

    public boolean supports(CatalogLanguage language) {
        return languages().contains(language);
    }

    /** Język, w którym wiadomość faktycznie wyjdzie dla {@code requested}. */
    public CatalogLanguage resolve(CatalogLanguage requested) {
        return requested != null && supports(requested) ? requested : CatalogLanguage.DEFAULT;
    }

    public static EmailTemplateKind fromSlug(String slug) {
        return Arrays.stream(values()).filter(kind -> kind.slug.equals(slug)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("identity.email-template.not-found",
                        "Unknown e-mail template: " + slug));
    }
}
