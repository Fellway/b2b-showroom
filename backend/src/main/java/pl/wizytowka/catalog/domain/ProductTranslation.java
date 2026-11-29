package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.Guard;

/**
 * Treść modelu w jednym języku. Skład i symbole konserwacji są strukturalne ({@link ProductSpecification}, D27);
 * {@code careInstructions} to już tylko dodatkowa uwaga o pielęgnacji (np. prać na lewej stronie).
 */
public record ProductTranslation(String name, String description, String careInstructions) {

    public ProductTranslation {
        name = Guard.requiredText(name, 200, "catalog.product.name");
        description = Guard.optionalText(description, 10_000, "catalog.product.description");
        careInstructions = Guard.optionalText(careInstructions, 2_000, "catalog.product.care");
    }

    public static ProductTranslation named(String name) {
        return new ProductTranslation(name, null, null);
    }
}
