package pl.wizytowka.catalog.application.port.in;

import pl.wizytowka.catalog.application.view.AdminSizeChartView;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeId;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Tabele rozmiarów marki w panelu (D27) — po jednej na kategorię. */
public interface ManageSizeChartsUseCase {

    List<AdminSizeChartView> sizeCharts();

    Optional<AdminSizeChartView> sizeChart(CategoryId categoryId);

    /**
     * Tworzy albo zastępuje tabelę kategorii.
     *
     * @param expectedVersion wersja edytowanej tabeli; {@code null} przy tworzeniu nowej
     * @throws pl.wizytowka.shared.domain.ResourceConflictException gdy tabela powstała w międzyczasie
     */
    void save(CategoryId categoryId, Long expectedVersion, List<BodyMeasurement> columns,
                            Map<SizeId, Map<BodyMeasurement, SizeChart.Range>> rows);

    void delete(CategoryId categoryId);
}
