package pl.wizytowka.catalog.domain;

import java.util.Objects;

/** Specyfikacja modelu (D27): skład, symbole konserwacji i wymiary gotowego wyrobu. */
public record ProductSpecification(Composition composition, CareLabel care, ProductMeasurements measurements) {

    public ProductSpecification {
        Objects.requireNonNull(composition, "composition");
        Objects.requireNonNull(care, "care");
        Objects.requireNonNull(measurements, "measurements");
    }

    public static ProductSpecification empty() {
        return new ProductSpecification(Composition.empty(), CareLabel.empty(), ProductMeasurements.empty());
    }
}
