package pl.wizytowka.identity.adapter.out.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import pl.wizytowka.config.security.BuyerSecurityProperties;
import pl.wizytowka.identity.domain.EmailAudience;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.EmailVariable;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.identity.domain.ResolvedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Składa e-mail transakcyjny (D34): podstawia zmienne aplikacji, buduje link przycisku i renderuje wiadomość
 * w dwóch wersjach — HTML w układzie tabelowym (Outlook, Gmail, Apple Mail; style inline, wersja jasna)
 * i zwykły tekst. HTML powstaje z szablonu Thymeleaf {@code mail/templates/transactional.html}, w którym każda
 * wartość trafia przez {@code th:text}/{@code th:href} — treść z panelu jest zawsze escapowana.
 */
@Component
class TransactionalEmailAssembler {

    /** Token w linkach podglądu i wiadomości testowych — prawdziwy nigdy nie trafia do panelu. */
    static final String SAMPLE_TOKEN = "PODGLAD";

    private static final Map<CatalogLanguage, String> FALLBACK_LINK = Map.of(
            CatalogLanguage.PL, "Jeśli przycisk nie działa, skopiuj ten adres do przeglądarki:",
            CatalogLanguage.EN, "If the button does not work, copy this address into your browser:",
            CatalogLanguage.CS, "Pokud tlačítko nefunguje, zkopírujte tuto adresu do prohlížeče:",
            CatalogLanguage.UK, "Якщо кнопка не працює, скопіюйте цю адресу в браузер:");

    private static final Map<CatalogLanguage, String> FOOTER = Map.of(
            CatalogLanguage.PL, "Wiadomość dotyczy Twojego konta w showroomie hurtowym %s i została wysłana automatycznie.",
            CatalogLanguage.EN, "This message concerns your account in the %s wholesale showroom and was sent automatically.",
            CatalogLanguage.CS, "Tato zpráva se týká vašeho účtu ve velkoobchodním showroomu %s a byla odeslána automaticky.",
            CatalogLanguage.UK, "Цей лист стосується вашого облікового запису в оптовому шоурумі %s і надісланий автоматично.");

    private static final String STAFF_FOOTER = "Automatyczne powiadomienie panelu showroomu %s dla zespołu marki.";

    private final MailProperties properties;
    private final BuyerSecurityProperties security;
    private final String brand;
    private final List<String> contactLine;
    private final TemplateEngine templates = templateEngine();

    TransactionalEmailAssembler(MailProperties properties, BuyerSecurityProperties security,
                                @Value("${showroom.brand.name:B2B Showroom}") String brand,
                                @Value("${showroom.brand.website:}") String website,
                                @Value("${showroom.brand.email:}") String email) {
        this.properties = properties;
        this.security = security;
        this.brand = brand;
        this.contactLine = Stream.of(website, email).filter(v -> v != null && !v.isBlank()).map(String::strip).toList();
    }

    /** Wiadomość z linkiem z prawdziwym tokenem (albo bez tokenu, gdy rodzaj go nie wymaga). */
    RenderedEmail assemble(EmailTemplateKind kind, CatalogLanguage requested, EmailContent content, String rawToken) {
        CatalogLanguage language = kind.resolve(requested);
        return render(kind, language, content, link(kind, language, rawToken));
    }

    /** Podgląd w panelu i wiadomość testowa: link z przykładowym tokenem. */
    RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage requested, EmailContent content) {
        return assemble(kind, requested, content, SAMPLE_TOKEN);
    }

    private RenderedEmail render(EmailTemplateKind kind, CatalogLanguage language, EmailContent content, String link) {
        Map<EmailVariable, String> values = new EnumMap<>(EmailVariable.class);
        values.put(EmailVariable.BRAND, brand);
        values.put(EmailVariable.VALIDITY, validity(kind));
        ResolvedEmail email = content.fill(values);
        String footer = (kind.audience() == EmailAudience.STAFF ? STAFF_FOOTER
                : FOOTER.get(language)).formatted(brand);

        Context context = new Context(language.toLocale());
        context.setVariable("lang", language.code());
        context.setVariable("subject", email.subject());
        context.setVariable("heading", email.heading());
        context.setVariable("body", lines(email.body()));
        context.setVariable("buttonLabel", email.buttonLabel());
        context.setVariable("link", link);
        context.setVariable("fallbackLink", FALLBACK_LINK.get(language));
        context.setVariable("footnote", lines(email.footnote()));
        context.setVariable("brand", brand);
        context.setVariable("logoUrl", properties.logoUrl());
        context.setVariable("footer", footer);
        context.setVariable("contact", String.join("  ·  ", contactLine));
        String html = templates.process("transactional", context);
        return new RenderedEmail(email.subject(), html, text(email, link, footer));
    }

    /** Wersja tekstowa — ta sama treść, link wypisany pod etykietą przycisku. */
    private String text(ResolvedEmail email, String link, String footer) {
        StringBuilder out = new StringBuilder();
        out.append(email.heading()).append("\n\n");
        email.body().forEach(paragraph -> out.append(paragraph).append("\n\n"));
        out.append(email.buttonLabel()).append(":\n").append(link).append("\n\n");
        email.footnote().forEach(paragraph -> out.append(paragraph).append("\n\n"));
        out.append("-- \n").append(brand).append('\n');
        if (!contactLine.isEmpty()) {
            out.append(String.join("  ·  ", contactLine)).append('\n');
        }
        out.append(footer).append('\n');
        return out.toString();
    }

    /** Linki kupców: polski bez prefiksu ścieżki (rynek główny), pozostałe języki pod /en, /cs, /uk. */
    String link(EmailTemplateKind kind, CatalogLanguage language, String rawToken) {
        return switch (kind) {
            case VERIFY_EMAIL -> buyerLink(language, "/account/verify-email?token=" + encode(rawToken));
            case PASSWORD_RESET -> buyerLink(language, "/account/reset-password?token=" + encode(rawToken));
            case ACCOUNT_EXISTS, ACCOUNT_APPROVED -> buyerLink(language, "/account/login");
            case ACCOUNT_REJECTED, ACCOUNT_DELETED -> buyerLink(language, "");
            case STAFF_PENDING_BUYER -> properties.publicBaseUrl() + "/admin/buyers";
        };
    }

    String brand() {
        return brand;
    }

    private String buyerLink(CatalogLanguage language, String path) {
        String prefix = language == CatalogLanguage.DEFAULT ? "" : "/" + language.code();
        String full = prefix + path;
        return properties.publicBaseUrl() + (full.isEmpty() ? "/" : full);
    }

    private String validity(EmailTemplateKind kind) {
        return switch (kind) {
            case VERIFY_EMAIL -> format(security.emailVerificationTtl());
            case PASSWORD_RESET -> format(security.passwordResetTtl());
            default -> "";
        };
    }

    private static String format(Duration ttl) {
        return ttl.toMinutes() % 60 == 0 ? ttl.toHours() + " h" : ttl.toMinutes() + " min";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /** Akapit → wiersze (pojedynczy {@code \n} w akapicie to złamanie wiersza). */
    private static List<List<String>> lines(List<String> paragraphs) {
        return paragraphs.stream().map(p -> Arrays.stream(p.split("\n")).map(String::strip).toList()).toList();
    }

    private static TemplateEngine templateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver(TransactionalEmailAssembler.class.getClassLoader());
        resolver.setPrefix("mail/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }
}
