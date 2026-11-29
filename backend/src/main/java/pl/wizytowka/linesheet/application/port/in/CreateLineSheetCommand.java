package pl.wizytowka.linesheet.application.port.in;

import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Zestawienie generuje zalogowany kupiec (D23); dane kontaktowe w PDF pochodzą z jego konta (migawka),
 * a zgody na przetwarzanie danych kupiec złożył przy rejestracji.
 *
 * @param selections            wybrane pełne rozmiarówki (D28) — model × kolor × liczba paczek
 * @param buyerAccountId        konto kupca z tokenu dostępu
 * @param salesRepresentativeId wybrany opiekun; {@code null} = pierwszy aktywny opiekun (jeśli istnieje)
 * @param visitorId             anonimowy identyfikator przeglądarki, przekazywany tylko po zgodzie na analitykę
 */
public record CreateLineSheetCommand(UUID buyerAccountId,
                                     CatalogLanguage language,
                                     List<Selection> selections,
                                     String message,
                                     UUID salesRepresentativeId,
                                     UUID visitorId) {

    /** Górna granica liczby paczek jednej rozmiarówki. */
    public static final int MAX_PACKS = 9999;

    public CreateLineSheetCommand {
        Objects.requireNonNull(buyerAccountId, "buyerAccountId");
        Objects.requireNonNull(language, "language");
        selections = selections == null ? List.of() : List.copyOf(selections);
    }

    /**
     * Pełna rozmiarówka koloru: każdy aktywny rozmiar w ilości równej liczbie paczek.
     * @param colorId kolor ze słownika kolorów
     * @param packs   liczba paczek, 1–{@value #MAX_PACKS}
     */
    public record Selection(UUID productId, UUID colorId, int packs) {

        public Selection {
            Objects.requireNonNull(productId, "productId");
            Objects.requireNonNull(colorId, "colorId");
            if (packs < 1 || packs > MAX_PACKS) {
                throw new InvalidValueException("linesheet.items.packs", "Number of packs must be between 1 and " + MAX_PACKS);
            }
        }
    }
}
