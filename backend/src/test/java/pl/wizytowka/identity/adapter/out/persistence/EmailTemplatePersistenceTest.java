package pl.wizytowka.identity.adapter.out.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import pl.wizytowka.identity.application.port.out.EmailTemplateRepository;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ConcurrentModificationException;
import pl.wizytowka.support.PersistenceTest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PersistenceTest
class EmailTemplatePersistenceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Autowired
    EmailTemplateRepository templates;

    @Autowired
    TestEntityManager em;

    @Test
    void migrationCreatesEveryKindWithoutCustomContent() {
        assertThat(templates.findAll()).extracting(EmailTemplate::kind)
                .containsExactlyInAnyOrder(EmailTemplateKind.values());
        assertThat(templates.findAll()).allMatch(t -> t.custom().isEmpty() && t.version() == 0);
    }

    @Test
    void savesCustomContentPerLanguageWithVersioning() {
        EmailTemplate template = templates.findByKind(EmailTemplateKind.PASSWORD_RESET).orElseThrow();
        template.customize(CatalogLanguage.EN, new EmailContent("Reset — {brand}", "Reset",
                "Hello,\n\nline", "Reset password", "Valid for {validity}."), null, NOW);
        template.customize(CatalogLanguage.PL, new EmailContent("Reset", "Reset", "Treść", "Ustaw", null), null, NOW);
        templates.save(template);
        em.flush();
        em.clear();

        EmailTemplate loaded = templates.findByKind(EmailTemplateKind.PASSWORD_RESET).orElseThrow();
        assertThat(loaded.version()).isEqualTo(1);
        assertThat(loaded.updatedAt()).isEqualTo(NOW);
        assertThat(loaded.custom()).containsOnlyKeys(CatalogLanguage.EN, CatalogLanguage.PL);
        assertThat(loaded.custom().get(CatalogLanguage.EN).body()).isEqualTo("Hello,\n\nline");
        assertThat(loaded.custom().get(CatalogLanguage.PL).footnote()).isNull();

        loaded.resetToDefault(CatalogLanguage.EN, null, NOW);
        templates.save(loaded);
        em.flush();
        em.clear();

        EmailTemplate reset = templates.findByKind(EmailTemplateKind.PASSWORD_RESET).orElseThrow();
        assertThat(reset.custom()).containsOnlyKeys(CatalogLanguage.PL);
        assertThat(reset.version()).isEqualTo(2);

        // zapis na nieaktualnej wersji
        assertThatThrownBy(() -> templates.save(loaded)).isInstanceOf(ConcurrentModificationException.class);
    }
}
