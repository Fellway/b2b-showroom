package pl.wizytowka.identity.adapter.out.mail;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pl.wizytowka.config.security.BuyerSecurityProperties;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateDefaults;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionalEmailAssemblerTest {

    private static final String BASE = "https://b2b.example.com";

    private final TransactionalEmailAssembler assembler = assembler("Fabian's Style", null);

    private static TransactionalEmailAssembler assembler(String brand, String logoUrl) {
        return new TransactionalEmailAssembler(new MailProperties(true, "B2B <b2b@example.com>", BASE + "/", logoUrl),
                new BuyerSecurityProperties(Duration.ofDays(30), Duration.ofHours(48), Duration.ofMinutes(90)),
                brand, "www.example.com", "b2b@example.com");
    }

    @ParameterizedTest
    @EnumSource(EmailTemplateKind.class)
    void everyDefaultRendersHtmlAndTextWithServerGeneratedLink(EmailTemplateKind kind) {
        for (CatalogLanguage language : kind.languages()) {
            RenderedEmail email = assembler.assemble(kind, language,
                    EmailTemplateDefaults.content(kind, language), "tok+en/1");

            String link = assembler.link(kind, language, "tok+en/1");
            assertThat(link).startsWith(BASE);
            assertThat(email.subject()).contains("Fabian's Style").doesNotContain("{", "<");
            assertThat(email.html())
                    .startsWith("<!DOCTYPE html>")
                    .contains("lang=\"" + language.code() + "\"")
                    .contains("href=\"" + link.replace("&", "&amp;") + "\"")
                    .contains("role=\"presentation\"")
                    .doesNotContain("{brand}", "{validity}", "th:text", "xmlns:th", "<!-- ");
            assertThat(email.text()).contains(link).contains("Fabian").doesNotContain("<");
        }
    }

    @Test
    void contentFromPanelIsEscapedNotInterpreted() {
        EmailContent hostile = new EmailContent("Temat <b>{brand}</b>", "<script>alert(1)</script>",
                "Akapit <img src=x onerror=alert(1)>\n\n<a href=\"https://evil.example\">kliknij</a>",
                "Przycisk \"><svg onload=x>", "Uwaga & <i>kursywa</i>");

        RenderedEmail email = assembler.preview(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL, hostile);

        assertThat(email.html())
                .doesNotContain("<script>", "<img src=x", "<a href=\"https://evil.example\"", "<svg", "<i>kursywa")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .contains("&lt;img src=x onerror=alert(1)&gt;")
                .contains("Uwaga &amp; &lt;i&gt;kursywa&lt;/i&gt;");
        // link przycisku zawsze z serwera — treść nie może go podmienić
        assertThat(email.html()).contains("href=\"" + BASE + "/account/login\"");
        // temat to nagłówek wiadomości, nie HTML — zostaje dosłowny
        assertThat(email.subject()).isEqualTo("Temat <b>Fabian's Style</b>");
    }

    @Test
    void brandFromConfigurationIsEscapedToo() {
        RenderedEmail email = assembler("Brand <b>&</b>", null).preview(EmailTemplateKind.ACCOUNT_DELETED,
                CatalogLanguage.EN, EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.EN));

        assertThat(email.html()).contains("Brand &lt;b&gt;&amp;&lt;/b&gt;").doesNotContain("Brand <b>");
    }

    @Test
    void paragraphsAndLineBreaksAreRendered() {
        EmailContent content = new EmailContent("T", "N", "Pierwszy\n\nDrugi wiersz 1\nDrugi wiersz 2", "P", null);

        String html = assembler.preview(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL, content).html();

        assertThat(html).contains(">Pierwszy</p>").contains("Drugi wiersz 1<br>Drugi wiersz 2</p>");
    }

    @Test
    void linksFollowFrontendRoutingAndValidityComesFromTokenPolicy() {
        assertThat(assembler.link(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.PL, "a b"))
                .isEqualTo(BASE + "/account/verify-email?token=a+b");
        assertThat(assembler.link(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.UK, "x"))
                .isEqualTo(BASE + "/uk/account/reset-password?token=x");
        assertThat(assembler.link(EmailTemplateKind.ACCOUNT_REJECTED, CatalogLanguage.PL, null)).isEqualTo(BASE + "/");
        assertThat(assembler.link(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.CS, null)).isEqualTo(BASE + "/cs");
        assertThat(assembler.link(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.EN, null))
                .isEqualTo(BASE + "/admin/buyers");

        RenderedEmail verify = assembler.preview(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.PL,
                EmailTemplateDefaults.content(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.PL));
        RenderedEmail reset = assembler.preview(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.EN,
                EmailTemplateDefaults.content(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.EN));
        assertThat(verify.text()).contains("48 h").contains("token=" + TransactionalEmailAssembler.SAMPLE_TOKEN);
        assertThat(reset.text()).contains("90 min");
    }

    @Test
    void staffNotificationIsAlwaysPolishAndLinksToPanel() {
        RenderedEmail email = assembler.assemble(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.EN,
                EmailTemplateDefaults.content(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.EN), null);

        assertThat(email.html()).contains("lang=\"pl\"").contains(BASE + "/admin/buyers");
        assertThat(email.subject()).startsWith("Nowy wniosek");
    }

    @Test
    void logoReplacesWordmarkWhenConfigured() {
        String html = assembler("Fabian's Style", "https://cdn.example.com/logo.png")
                .preview(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL,
                        EmailTemplateDefaults.content(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL))
                .html();

        assertThat(html).contains("src=\"https://cdn.example.com/logo.png\"").contains("alt=\"Fabian&#39;s Style\"");
    }
}
