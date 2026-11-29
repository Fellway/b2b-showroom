package pl.wizytowka.catalog.application.view;

import pl.wizytowka.catalog.domain.ColorId;
import pl.wizytowka.catalog.domain.ProductId;

import java.util.List;
import java.util.Objects;

/**
 * Pełna rozmiarówka modelu w jednym kolorze (D28): wszystkie aktywne warianty koloru w kolejności rozmiarówki.
 * Kupiec wybiera wyłącznie całe rozmiarówki — pojedynczych rozmiarów nie da się dodać do zestawienia.
 */
public record SizeRun(Key key, List<VariantSnapshot> variants) {

    public SizeRun {
        Objects.requireNonNull(key, "key");
        variants = List.copyOf(variants);
    }

    /** Model × kolor (kolor ze słownika kolorów). */
    public record Key(ProductId productId, ColorId colorId) {

        public Key {
            Objects.requireNonNull(productId, "productId");
            Objects.requireNonNull(colorId, "colorId");
        }
    }
}
