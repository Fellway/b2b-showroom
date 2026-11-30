package pl.wizytowka.catalog.application.view;

import pl.wizytowka.shared.domain.Pricing;

import java.math.BigDecimal;

/** Cena hurtowa netto modelu (D33: bez sugerowanej ceny detalicznej). */
public record PriceView(BigDecimal wholesale, String currency) {

    public static PriceView of(Pricing pricing) {
        return new PriceView(pricing.wholesalePrice(), pricing.currency().getCurrencyCode());
    }
}
