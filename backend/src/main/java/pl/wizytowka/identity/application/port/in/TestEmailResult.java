package pl.wizytowka.identity.application.port.in;

/**
 * @param recipient adres, na który wyszła wiadomość testowa (adres zalogowanego członka zespołu)
 * @param delivered {@code false}, gdy wysyłka jest wyłączona i wiadomość trafiła tylko do logu serwera
 */
public record TestEmailResult(String recipient, boolean delivered) {
}
