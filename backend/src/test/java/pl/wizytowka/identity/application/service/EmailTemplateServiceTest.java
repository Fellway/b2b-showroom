package pl.wizytowka.identity.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.wizytowka.identity.application.port.in.EmailTemplateView;
import pl.wizytowka.identity.application.port.in.TestEmailResult;
import pl.wizytowka.identity.application.port.out.EmailComposer;
import pl.wizytowka.identity.application.port.out.EmailTemplateRepository;
import pl.wizytowka.identity.domain.AdminRole;
import pl.wizytowka.identity.domain.AdminUser;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateDefaults;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.application.Versions;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ConcurrentModificationException;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTemplateServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    private final InMemoryTemplates templates = new InMemoryTemplates();
    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final RecordingComposer composer = new RecordingComposer();
    private final EmailTemplateService service =
            new EmailTemplateService(templates, users, composer, Clock.fixed(NOW, ZoneOffset.UTC));
    private AdminUser admin;

    @BeforeEach
    void setUp() {
        admin = IdentityFakes.user("anna@brand.pl", AdminRole.ADMIN, "secret password 1");
        users.save(admin);
    }

    private static EmailContent content(String heading) {
        return new EmailContent("Temat — {brand}", heading, "Treść", "Zaloguj", null);
    }

    @Test
    void withoutCustomContentEveryLanguageUsesTheDefault() {
        assertThat(service.effectiveContent(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.CS))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.CS));

        EmailTemplateView view = service.template(EmailTemplateKind.ACCOUNT_APPROVED);
        assertThat(view.version()).isZero();
        assertThat(view.variables()).containsExactly("{brand}");
        assertThat(view.contents()).extracting(EmailTemplateView.LanguageContent::language)
                .containsExactly("pl", "en", "cs", "uk");
        assertThat(view.contents()).allMatch(c -> !c.customized() && c.content().equals(c.defaultContent()));
        assertThat(service.overview()).hasSize(EmailTemplateKind.values().length);
    }

    @Test
    void customizedLanguageIsUsedForSendingAndCanBeResetToDefault() {
        EmailTemplateView saved = service.customize(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN, 0,
                content("Welcome aboard"), admin.id());

        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.updatedAt()).isEqualTo(NOW);
        assertThat(service.effectiveContent(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN).heading())
                .isEqualTo("Welcome aboard");
        assertThat(service.effectiveContent(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL));
        assertThat(service.overview()).filteredOn(s -> s.kind().equals("account-approved"))
                .singleElement().satisfies(s -> assertThat(s.customized()).containsExactly("en"));

        EmailTemplateView reset = service.resetToDefault(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN, 1,
                admin.id());

        assertThat(reset.version()).isEqualTo(2);
        assertThat(service.effectiveContent(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN));
    }

    @Test
    void staleVersionIsRejected() {
        service.customize(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.PL, 0, content("A"), admin.id());

        assertThatThrownBy(() -> service.customize(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.PL, 0,
                content("B"), admin.id()))
                .isInstanceOf(ConcurrentModificationException.class);
        assertThatThrownBy(() -> service.resetToDefault(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.PL, 0,
                admin.id()))
                .isInstanceOf(ConcurrentModificationException.class);
    }

    @Test
    void previewAndTestRejectInvalidContentAndUnsupportedLanguage() {
        EmailContent withValidity = new EmailContent("T", "N", "Ważny {validity}", "P", null);

        assertThatThrownBy(() -> service.preview(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL, withValidity))
                .isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> service.preview(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.EN,
                content("N")))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> service.sendTest(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL,
                withValidity, admin.id()))
                .isInstanceOf(InvalidValueException.class);
        assertThat(composer.sent).isEmpty();
    }

    @Test
    void testMessageGoesOnlyToTheLoggedInTeamMember() {
        TestEmailResult result = service.sendTest(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.UK,
                content("Нагадування"), admin.id());

        assertThat(result.recipient()).isEqualTo("anna@brand.pl");
        assertThat(result.delivered()).isTrue();
        assertThat(composer.sent).containsExactly("anna@brand.pl:Нагадування");
        // wysyłka testowa niczego nie zapisuje
        assertThat(templates.store).isEmpty();
    }

    // ------------------------------------------------------------------ dublery

    static final class InMemoryTemplates implements EmailTemplateRepository {
        final Map<EmailTemplateKind, EmailTemplate> store = new EnumMap<>(EmailTemplateKind.class);

        @Override
        public Optional<EmailTemplate> findByKind(EmailTemplateKind kind) {
            return Optional.ofNullable(store.get(kind));
        }

        @Override
        public List<EmailTemplate> findAll() {
            return List.copyOf(store.values());
        }

        @Override
        public void save(EmailTemplate template) {
            long current = Optional.ofNullable(store.get(template.kind())).map(EmailTemplate::version).orElse(0L);
            Versions.require(template.version(), current);
            // jak JPA: zapis podnosi wersję
            store.put(template.kind(), EmailTemplate.restore(template.kind(), template.custom(), template.updatedAt(),
                    template.updatedBy(), current + 1));
        }
    }

    static final class RecordingComposer implements EmailComposer {
        final List<String> sent = new ArrayList<>();

        @Override
        public RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage language, EmailContent content) {
            return new RenderedEmail(content.subject(), "<p>" + content.heading() + "</p>", content.heading());
        }

        @Override
        public void sendTest(String to, RenderedEmail email) {
            sent.add(to + ":" + email.text());
        }

        @Override
        public boolean deliveryEnabled() {
            return true;
        }
    }
}
