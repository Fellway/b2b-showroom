package pl.wizytowka.catalog.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Adres modelu w katalogu ({@code /p/<slug>}) tworzony z polskiej nazwy: małe litery bez znaków diakrytycznych,
 * słowa łączone myślnikiem, np. „Sukienka midi Kłara” → {@code sukienka-midi-klara}. Przy powtórzonej nazwie
 * kolejny model dostaje numer: {@code sukienka-midi-klara-2}, {@code -3}…
 */
public final class ProductSlug {

    /** Zostawia miejsce na numer kolejny w kolumnie {@code slug} (160 znaków). */
    static final int MAX_BASE_LENGTH = 150;
    private static final String FALLBACK = "model";

    private ProductSlug() {
    }

    public static String fromName(String name) {
        String ascii = Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                // „ł” nie rozkłada się w NFD na literę i znak diakrytyczny
                .replace('ł', 'l').replace('Ł', 'L')
                .toLowerCase(Locale.ROOT);
        String slug = ascii.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+)|(-+$)", "");
        if (slug.length() > MAX_BASE_LENGTH) {
            slug = slug.substring(0, MAX_BASE_LENGTH).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? FALLBACK : slug;
    }

    /** Wariant adresu dla kolejnego modelu o tej samej nazwie; {@code number} od 2. */
    public static String numbered(String base, int number) {
        if (number < 2) {
            throw new IllegalArgumentException("Numbered slugs start at 2");
        }
        return base + "-" + number;
    }
}
