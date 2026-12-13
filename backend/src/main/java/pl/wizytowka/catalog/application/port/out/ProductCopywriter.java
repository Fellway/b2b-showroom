package pl.wizytowka.catalog.application.port.out;

import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.Map;

/**
 * Autor tekstów o modelach (D39).
 *
 * <p>Obie operacje rzucają {@link pl.wizytowka.shared.domain.ExternalServiceException}, gdy usługa nie jest
 * skonfigurowana lub nie odpowiada, i {@link pl.wizytowka.shared.domain.BusinessRuleViolationException},
 * gdy odmówi napisania tekstu.</p>
 */
public interface ProductCopywriter {

    boolean isAvailable();

    /** Teksty we wszystkich językach katalogu, w tym polskim. */
    Map<CatalogLanguage, ProductTranslation> describe(Brief brief);

    /** Teksty we wszystkich językach katalogu poza polskim. */
    Map<CatalogLanguage, ProductTranslation> translate(ProductTranslation polish);

    /** @param category polska nazwa kategorii albo {@code null} */
    record Brief(ProductTranslation polish, String category, String keywords) {
    }
}
