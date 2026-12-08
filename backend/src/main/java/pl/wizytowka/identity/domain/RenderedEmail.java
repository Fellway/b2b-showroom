package pl.wizytowka.identity.domain;

/**
 * Wiadomość gotowa do wysłania: temat, HTML (układ tabelowy dla klientów poczty) i wersja tekstowa
 * ({@code multipart/alternative}).
 */
public record RenderedEmail(String subject, String html, String text) {
}
