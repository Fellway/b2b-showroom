package pl.wizytowka.catalog.application.view;

import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.SizeChart;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Tabela rozmiarów marki w panelu (D27). Wiersze w kolejności zapisu (panel sortuje je według rozmiarówki). */
public record AdminSizeChartView(UUID id,
                                 UUID categoryId,
                                 List<BodyMeasurement> columns,
                                 List<Row> rows,
                                 long version) {

    public record Row(UUID sizeId, Map<BodyMeasurement, SizeChart.Range> values) {
    }

    public static AdminSizeChartView of(SizeChart chart) {
        return new AdminSizeChartView(chart.id().value(), chart.categoryId().value(), chart.columns(),
                chart.rows().entrySet().stream().map(e -> new Row(e.getKey().value(), e.getValue())).toList(),
                chart.version());
    }
}
