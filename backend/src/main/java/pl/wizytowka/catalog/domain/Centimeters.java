package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.InvalidValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Wymiar w centymetrach: dodatni, najwyżej 500 cm, z dokładnością do 0,5 cm (zaokrąglany do jednego miejsca). */
public final class Centimeters {

    private static final BigDecimal MAX = new BigDecimal("500");

    private Centimeters() {
    }

    public static BigDecimal of(BigDecimal value, String code) {
        Objects.requireNonNull(value, "value");
        BigDecimal normalized = value.setScale(1, RoundingMode.HALF_UP);
        if (normalized.signum() <= 0 || normalized.compareTo(MAX) > 0) {
            throw new InvalidValueException(code, "Measurement must be greater than 0 and at most 500 cm");
        }
        return normalized;
    }
}
