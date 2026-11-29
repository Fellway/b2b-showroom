package pl.wizytowka.catalog.application.port.in;

import pl.wizytowka.catalog.application.view.SizeRun;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.List;

/** Port udostępniany innym modułom (np. zestawieniom PDF): migawki wariantów możliwych do wyboru. */
public interface VariantSnapshotQuery {

    /**
     * Pełne rozmiarówki wskazanych kolorów (D28) w kolejności {@code keys}; warianty w kolejności rozmiarówki.
     * @throws pl.wizytowka.shared.domain.InvalidValueException (code {@code catalog.size-run.duplicate})
     *         gdy ten sam model × kolor wskazano więcej niż raz
     * @throws pl.wizytowka.shared.domain.BusinessRuleViolationException (code {@code catalog.variant.not-selectable})
     *         gdy któryś kolor nie ma aktywnych wariantów lub jego produkt nie jest widoczny w katalogu
     */
    List<SizeRun> sizeRuns(List<SizeRun.Key> keys, CatalogLanguage language);
}
