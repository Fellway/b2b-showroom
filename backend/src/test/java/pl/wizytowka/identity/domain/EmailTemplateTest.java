package pl.wizytowka.identity.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTemplateTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final UUID ACTOR = UUID.randomUUID();

    private static EmailContent content(String body) {
        return new EmailContent("Temat {brand}", "Nagłówek", body, "Przycisk", null);
    }

    // ------------------------------------------------------------------ wzory

    @ParameterizedTest
    @EnumSource(EmailTemplateKind.class)
    void everyKindHasDefaultsInEveryLanguageItIsSentIn(EmailTemplateKind kind) {
        for (CatalogLanguage language : kind.languages()) {
            EmailContent content = EmailTemplateDefaults.content(kind, language);
            assertThat(content).as("%s/%s", kind, language).isNotNull();
            content.validateFor(kind);

            ResolvedEmail resolved = content.fill(Map.of(EmailVariable.BRAND, "Fabian's Style",
                    EmailVariable.VALIDITY, "48 h"));
            assertThat(resolved.subject()).contains("Fabian's Style").doesNotContain("{");
            assertThat(String.join(" ", resolved.body()) + String.join(" ", resolved.footnote()))
                    .doesNotContain("{brand}", "{validity}");
        }
    }

    @Test
    void linkBearingDefaultsMentionValidity() {
        for (CatalogLanguage language : CatalogLanguage.values()) {
            for (EmailTemplateKind kind : List.of(EmailTemplateKind.VERIFY_EMAIL, EmailTemplateKind.PASSWORD_RESET)) {
                ResolvedEmail resolved = EmailTemplateDefaults.content(kind, language)
                        .fill(Map.of(EmailVariable.BRAND, "B", EmailVariable.VALIDITY, "48 h"));
                assertThat(String.join(" ", resolved.body()) + String.join(" ", resolved.footnote()))
                        .as("%s/%s", kind, language).contains("48 h");
            }
        }
    }

    @Test
    void staffNotificationIsPolishOnly() {
        assertThat(EmailTemplateKind.STAFF_PENDING_BUYER.languages()).containsExactly(CatalogLanguage.PL);
        assertThat(EmailTemplateDefaults.content(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.EN))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.PL));
    }

    // ------------------------------------------------------------------ zmienne i treść

    @Test
    void onlyVariablesAllowedForTheKindAreAccepted() {
        content("Ważny przez {validity}").validateFor(EmailTemplateKind.PASSWORD_RESET);

        assertThatThrownBy(() -> content("Ważny przez {validity}").validateFor(EmailTemplateKind.ACCOUNT_APPROVED))
                .isInstanceOf(InvalidValueException.class)
                .hasMessageContaining("{validity}")
                .extracting("code").isEqualTo("identity.email-template.variable");
        // dane kupca nie są zmienną (D23)
        assertThatThrownBy(() -> content("Witaj {companyName}").validateFor(EmailTemplateKind.ACCOUNT_APPROVED))
                .isInstanceOf(InvalidValueException.class)
                .hasMessageContaining("{companyName}");
        assertThatThrownBy(() -> content("Kliknij {link}").validateFor(EmailTemplateKind.VERIFY_EMAIL))
                .isInstanceOf(InvalidValueException.class)
                .hasMessageContaining("{link}");
    }

    @Test
    void textWithBracesThatIsNotAPlaceholderIsAllowed() {
        content("Zbiór { a, b } i pusta para {}").validateFor(EmailTemplateKind.ACCOUNT_APPROVED);
    }

    @Test
    void singleLineFieldsRejectNewlinesAndRequiredFieldsMustBePresent() {
        assertThatThrownBy(() -> new EmailContent("Temat\nBcc: x@y.z", "N", "B", "P", null))
                .isInstanceOf(InvalidValueException.class)
                .extracting("code").isEqualTo("identity.email-template.subject");
        assertThatThrownBy(() -> new EmailContent("T", " ", "B", "P", null))
                .extracting("code").isEqualTo("identity.email-template.heading");
        assertThatThrownBy(() -> new EmailContent("T", "N", "B", "x".repeat(EmailContent.MAX_BUTTON + 1), null))
                .extracting("code").isEqualTo("identity.email-template.button");
        assertThat(new EmailContent("T", "N", "B", "P", "  ").footnote()).isNull();
    }

    @Test
    void fillSplitsParagraphsAndDoesNotExpandPlaceholdersInsideValues() {
        EmailContent content = new EmailContent("{brand}", "N",
                "Dzień dobry,\r\n\r\nlinia 1\nlinia 2\n\n\n  ostatni  ", "P", "Uwaga {brand}");

        ResolvedEmail resolved = content.fill(Map.of(EmailVariable.BRAND, "Marka {validity}",
                EmailVariable.VALIDITY, "SHOULD-NOT-APPEAR"));

        assertThat(resolved.subject()).isEqualTo("Marka {validity}");
        assertThat(resolved.body()).containsExactly("Dzień dobry,", "linia 1\nlinia 2", "ostatni");
        assertThat(resolved.footnote()).containsExactly("Uwaga Marka {validity}");
    }

    // ------------------------------------------------------------------ agregat

    @Test
    void effectiveContentFallsBackToDefaultPerLanguage() {
        EmailTemplate template = EmailTemplate.defaults(EmailTemplateKind.ACCOUNT_APPROVED);
        EmailContent own = content("Własna treść");

        template.customize(CatalogLanguage.EN, own, ACTOR, NOW);

        assertThat(template.effective(CatalogLanguage.EN)).isEqualTo(own);
        assertThat(template.effective(CatalogLanguage.PL))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL));
        assertThat(template.isCustomized(CatalogLanguage.EN)).isTrue();
        assertThat(template.updatedAt()).isEqualTo(NOW);
        assertThat(template.updatedBy()).isEqualTo(ACTOR);

        template.resetToDefault(CatalogLanguage.EN, ACTOR, NOW);

        assertThat(template.effective(CatalogLanguage.EN))
                .isEqualTo(EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN));
        assertThat(template.custom()).isEmpty();
    }

    @Test
    void customizeValidatesVariablesAndLanguage() {
        EmailTemplate staff = EmailTemplate.defaults(EmailTemplateKind.STAFF_PENDING_BUYER);

        assertThatThrownBy(() -> staff.customize(CatalogLanguage.EN, content("x"), ACTOR, NOW))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("identity.email-template.language");
        assertThatThrownBy(() -> staff.customize(CatalogLanguage.PL, content("{validity}"), ACTOR, NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThat(staff.custom()).isEmpty();
    }

    @Test
    void slugsRoundTripAndUnknownSlugIsNotFound() {
        for (EmailTemplateKind kind : EmailTemplateKind.values()) {
            assertThat(EmailTemplateKind.fromSlug(kind.slug())).isEqualTo(kind);
        }
        assertThatThrownBy(() -> EmailTemplateKind.fromSlug("nope"))
                .extracting("code").isEqualTo("identity.email-template.not-found");
    }
}
