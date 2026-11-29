package pl.wizytowka.catalog.application.view;

import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CareLabel;
import pl.wizytowka.catalog.domain.Composition;
import pl.wizytowka.catalog.domain.GarmentMeasurement;
import pl.wizytowka.catalog.domain.GarmentPart;
import pl.wizytowka.catalog.domain.SizeChart;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Karta produktu w publicznym katalogu (w żądanym języku). Skład, symbole konserwacji i nazwy wymiarów to kody
 * (D27) — nazwy w języku strony podaje frontend.
 *
 * @param careNote     dodatkowa uwaga o pielęgnacji (tekst w języku żądania)
 * @param measurements wymiary modelu w rozmiarach dostępnych w ofercie; {@code null}, gdy ich nie podano
 * @param sizeChart    tabela rozmiarów marki dla kategorii (albo najbliższego przodka); {@code null}, gdy brak
 */
public record ProductDetailView(UUID id,
                                String slug,
                                String styleCode,
                                String name,
                                String description,
                                List<CompositionPart> composition,
                                CareLabel care,
                                String careNote,
                                MeasurementTable measurements,
                                SizeChartTable sizeChart,
                                CategoryRef category,
                                PriceView price,
                                List<ColorOption> colors,
                                List<ImageView> images) {

    public record CategoryRef(UUID id, String slug, String name) {
    }

    /** Kolor z aktywnymi wariantami w kolejności rozmiarówki. */
    public record ColorOption(UUID colorId, String code, String name, String hex, List<VariantOption> variants) {
    }

    public record VariantOption(UUID id, String sizeCode, String sku, String ean) {
    }

    public record CompositionPart(GarmentPart part, List<Composition.Share> fibers) {
    }

    /** Wymiary gotowego modelu: kolumny w stałej kolejności, wiersze według rozmiarówki. */
    public record MeasurementTable(List<GarmentMeasurement> columns, List<MeasurementRow> rows) {
    }

    public record MeasurementRow(String sizeCode, Map<GarmentMeasurement, BigDecimal> values) {
    }

    /** Wymiary ciała dla rozmiarów (tabela marki). */
    public record SizeChartTable(String categoryName, List<BodyMeasurement> columns, List<SizeChartRow> rows) {
    }

    public record SizeChartRow(String sizeCode, Map<BodyMeasurement, SizeChart.Range> values) {
    }
}
