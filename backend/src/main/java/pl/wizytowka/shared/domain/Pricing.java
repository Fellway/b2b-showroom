package pl.wizytowka.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/** Cena B2B modelu: hurtowa netto w danej walucie (bez sugerowanej ceny detalicznej — D33). */
public record Pricing(BigDecimal wholesalePrice, Currency currency) {

    public static final Currency PLN = Currency.getInstance("PLN");
    private static final int SCALE = 2;
    private static final BigDecimal MAX = new BigDecimal("9999999999.99");

    public Pricing {
        Objects.requireNonNull(wholesalePrice, "wholesalePrice");
        Objects.requireNonNull(currency, "currency");
        if (wholesalePrice.signum() <= 0) {
            throw new InvalidValueException("pricing.non-positive", "Prices must be positive");
        }
        if (wholesalePrice.compareTo(MAX) > 0) {
            throw new InvalidValueException("pricing.too-large", "Price exceeds allowed maximum");
        }
        if (wholesalePrice.stripTrailingZeros().scale() > SCALE) {
            throw new InvalidValueException("pricing.precision", "Prices must have at most " + SCALE + " decimal places");
        }
        wholesalePrice = wholesalePrice.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static Pricing pln(String wholesale) {
        return new Pricing(new BigDecimal(wholesale), PLN);
    }
}
