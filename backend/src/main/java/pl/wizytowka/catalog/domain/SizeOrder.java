package pl.wizytowka.catalog.domain;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Kolejność rozmiarów na rozmiarówce, wyznaczana z samego kodu (D37), bez ręcznego numeru:
 * <ol>
 *   <li>rozmiary liczbowe rosnąco (34, 36, 36,5, 38…),</li>
 *   <li>literowe w porządku odzieżowym (XXS, XS, S, M, L, XL, XXL, 3XL…),</li>
 *   <li>pozostałe (np. „ONE SIZE”, „S/M”) alfabetycznie, na końcu.</li>
 * </ol>
 */
public final class SizeOrder {

    private static final List<String> LETTER_SIZES = List.of(
            "XXXS", "XXS", "XS", "S", "M", "L", "XL", "XXL", "2XL", "XXXL", "3XL", "4XL", "5XL");

    /** Porównuje kody rozmiarów według reguły powyżej (wielkość liter bez znaczenia). */
    public static final Comparator<String> BY_CODE = Comparator
            .comparingInt(SizeOrder::group)
            .thenComparing(SizeOrder::numericValue, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingInt(SizeOrder::letterIndex)
            .thenComparing(code -> code.toUpperCase(Locale.ROOT));

    private SizeOrder() {
    }

    private static int group(String code) {
        if (number(code).isPresent()) {
            return 0;
        }
        return letterIndex(code) < LETTER_SIZES.size() ? 1 : 2;
    }

    private static BigDecimal numericValue(String code) {
        return number(code).orElse(null);
    }

    private static int letterIndex(String code) {
        int index = LETTER_SIZES.indexOf(code.strip().toUpperCase(Locale.ROOT));
        return index < 0 ? LETTER_SIZES.size() : index;
    }

    private static Optional<BigDecimal> number(String code) {
        String normalized = code.strip().replace(',', '.');
        return normalized.matches("\\d{1,4}(\\.\\d{1,2})?") ? Optional.of(new BigDecimal(normalized)) : Optional.empty();
    }
}
