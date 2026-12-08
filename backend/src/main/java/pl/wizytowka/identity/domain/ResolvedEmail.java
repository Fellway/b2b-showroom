package pl.wizytowka.identity.domain;

import java.util.List;

/**
 * Treść e-maila po podstawieniu zmiennych, gotowa do złożenia w wiadomość. To wciąż zwykły tekst — escapowanie
 * należy do renderera.
 *
 * @param body     akapity nad przyciskiem (wewnątrz akapitu {@code \n} = złamanie wiersza)
 * @param footnote akapity drobnej uwagi pod przyciskiem (może być pusta)
 */
public record ResolvedEmail(String subject, String heading, List<String> body, String buttonLabel,
                            List<String> footnote) {

    public ResolvedEmail {
        body = List.copyOf(body);
        footnote = List.copyOf(footnote);
    }
}
