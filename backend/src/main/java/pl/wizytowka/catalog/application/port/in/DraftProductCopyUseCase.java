package pl.wizytowka.catalog.application.port.in;

import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.Guard;

import java.util.Map;

/**
 * Propozycje opisów i tłumaczeń modelu przygotowane przez AI (D39). Niczego nie zapisują: wynik trafia do
 * formularza, a człowiek sprawdza go i zapisuje zwykłą drogą ({@link ManageProductsUseCase}).
 */
public interface DraftProductCopyUseCase {

    /** {@code false}, gdy na serwerze nie ma klucza API — panel ukrywa wtedy przyciski. */
    boolean available();

    /** Opis ze słów kluczowych we wszystkich językach; polska nazwa i uwaga o pielęgnacji zostają bez zmian. */
    Map<CatalogLanguage, ProductTranslation> describe(DescribeCommand command);

    /** Tłumaczenia polskich tekstów na pozostałe języki (wynik nie zawiera polskiego). */
    Map<CatalogLanguage, ProductTranslation> translate(ProductTranslation polish);

    /**
     * @param categoryId       opcjonalna, jej polska nazwa jest podpowiedzią rodzaju wyrobu
     * @param careInstructions opcjonalna polska uwaga o pielęgnacji do przetłumaczenia
     */
    record DescribeCommand(String name, CategoryId categoryId, String keywords, String careInstructions) {

        public DescribeCommand {
            keywords = Guard.requiredText(keywords, 500, "catalog.copy.keywords");
        }
    }
}
