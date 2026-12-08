package pl.wizytowka.identity.domain;

import pl.wizytowka.shared.domain.Guard;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Edytowalna treść e-maila w jednym języku (D34). Marka edytuje <strong>pola strukturalne</strong>, nie HTML:
 * temat, nagłówek, akapity nad przyciskiem, etykietę przycisku i drobną uwagę pod nim. Układ wiadomości, adres
 * linku przycisku i stopkę wstawia aplikacja, a każdą wartość escapuje — treść z panelu nie wstrzyknie znacznika
 * ani nie podmieni linku.
 *
 * <p>Akapity oddziela pusta linia; pojedynczy znak nowej linii to złamanie wiersza. Zmienne zapisuje się
 * w nawiasach klamrowych ({@code {brand}}) — dozwolone zależą od rodzaju e-maila, patrz
 * {@link #validateFor(EmailTemplateKind)}.</p>
 *
 * @param footnote uwaga pod przyciskiem, np. „Jeśli to nie Ty…” (opcjonalna)
 */
public record EmailContent(String subject, String heading, String body, String buttonLabel, String footnote) {

    public static final int MAX_SUBJECT = 150;
    public static final int MAX_HEADING = 150;
    public static final int MAX_BODY = 3_000;
    public static final int MAX_BUTTON = 60;
    public static final int MAX_FOOTNOTE = 1_500;

    /** Wszystko, co wygląda na zmienną: {@code {nazwa}} bez spacji i nawiasów w środku. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}\\s]{1,40})}");
    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");

    public EmailContent {
        subject = singleLine(Guard.requiredText(subject, MAX_SUBJECT, "identity.email-template.subject"),
                "identity.email-template.subject");
        heading = singleLine(Guard.requiredText(heading, MAX_HEADING, "identity.email-template.heading"),
                "identity.email-template.heading");
        body = Guard.requiredText(normalizeNewlines(body), MAX_BODY, "identity.email-template.body");
        buttonLabel = singleLine(Guard.requiredText(buttonLabel, MAX_BUTTON, "identity.email-template.button"),
                "identity.email-template.button");
        footnote = Guard.optionalText(normalizeNewlines(footnote), MAX_FOOTNOTE, "identity.email-template.footnote");
    }

    /**
     * Sprawdza, czy treść używa wyłącznie zmiennych dozwolonych dla {@code kind}.
     *
     * @throws InvalidValueException {@code identity.email-template.variable} z listą niedozwolonych zmiennych
     */
    public void validateFor(EmailTemplateKind kind) {
        Set<String> invalid = new LinkedHashSet<>();
        for (String text : fields()) {
            Matcher matcher = PLACEHOLDER.matcher(text);
            while (matcher.find()) {
                String name = matcher.group(1);
                boolean allowed = EmailVariable.fromName(name).map(kind::allows).orElse(false);
                if (!allowed) {
                    invalid.add("{" + name + "}");
                }
            }
        }
        if (!invalid.isEmpty()) {
            throw new InvalidValueException("identity.email-template.variable",
                    "Variables not allowed in this e-mail: " + String.join(", ", invalid));
        }
    }

    /**
     * Podstawia wartości zmiennych i dzieli treść na akapity. Wartości nie są interpretowane — escapuje je
     * dopiero renderer, razem z resztą tekstu.
     */
    public ResolvedEmail fill(Map<EmailVariable, String> values) {
        Map<EmailVariable, String> safe = new EnumMap<>(EmailVariable.class);
        values.forEach((variable, value) -> safe.put(variable, value == null ? "" : value));
        return new ResolvedEmail(replace(subject, safe), replace(heading, safe), paragraphs(replace(body, safe)),
                replace(buttonLabel, safe), footnote == null ? List.of() : paragraphs(replace(footnote, safe)));
    }

    private List<String> fields() {
        return footnote == null ? List.of(subject, heading, body, buttonLabel)
                : List.of(subject, heading, body, buttonLabel, footnote);
    }

    /** Jedno przejście po tekście — podstawiona wartość nie jest już przeszukiwana (brak „zmiennych w zmiennych”). */
    private static String replace(String text, Map<EmailVariable, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String replacement = EmailVariable.fromName(matcher.group(1))
                    .filter(values::containsKey)
                    .map(values::get)
                    .orElse(matcher.group());
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static List<String> paragraphs(String text) {
        return Arrays.stream(PARAGRAPH_BREAK.split(text))
                .map(String::strip)
                .filter(paragraph -> !paragraph.isEmpty())
                .toList();
    }

    private static String normalizeNewlines(String value) {
        return value == null ? null : value.replace("\r\n", "\n").replace('\r', '\n');
    }

    private static String singleLine(String value, String code) {
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new InvalidValueException(code, "Value must fit on a single line");
        }
        return value;
    }
}
