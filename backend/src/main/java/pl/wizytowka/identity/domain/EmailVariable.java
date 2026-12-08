package pl.wizytowka.identity.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * Zmienne dozwolone w treści e-maili transakcyjnych (D34). Wartości podstawia wyłącznie aplikacja — nazwę marki
 * z konfiguracji i czas ważności linku z polityki tokenów. Żadna zmienna nie niesie danych wpisanych przez kupca
 * (D23: formularz rejestracji nie może posłużyć do wysyłania cudzej treści z domeny marki), a link przycisku
 * nie jest zmienną — zawsze generuje go serwer.
 */
public enum EmailVariable {
    BRAND("brand"),
    VALIDITY("validity");

    private final String name;

    EmailVariable(String name) {
        this.name = name;
    }

    /** Nazwa w treści, bez nawiasów — w szablonie zapisywana jako {@code {brand}}. */
    public String placeholderName() {
        return name;
    }

    public String placeholder() {
        return "{" + name + "}";
    }

    public static Optional<EmailVariable> fromName(String name) {
        return Arrays.stream(values()).filter(v -> v.name.equals(name)).findFirst();
    }
}
