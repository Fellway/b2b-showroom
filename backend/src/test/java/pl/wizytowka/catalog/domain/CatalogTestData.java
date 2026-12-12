package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.Pricing;
import pl.wizytowka.shared.domain.Translations;

public final class CatalogTestData {

    private CatalogTestData() {
    }

    public static ProductDetails details(CategoryId categoryId, String slug, String styleCode) {
        return new ProductDetails(categoryId, slug, styleCode, Pricing.pln("149.00"), false, 0,
                Translations.ofDefault(ProductTranslation.named("Koszula lniana")));
    }

    public static Product product() {
        return Product.create(details(CategoryId.newId(), "koszula-lniana", "LS-001"));
    }

    public static StoredImage image(String key) {
        return new StoredImage(key, "image/webp", 1600, 2000, 120_000L);
    }
}
