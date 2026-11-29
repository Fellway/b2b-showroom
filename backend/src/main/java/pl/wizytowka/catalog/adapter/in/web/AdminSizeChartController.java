package pl.wizytowka.catalog.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.wizytowka.catalog.application.port.in.ManageSizeChartsUseCase;
import pl.wizytowka.catalog.application.view.AdminSizeChartView;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeId;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Tabele rozmiarów marki (D27): wymiary ciała dla rozmiarów, jedna tabela na kategorię. */
@RestController
@RequestMapping("/api/v1/admin/size-charts")
class AdminSizeChartController {

    private final ManageSizeChartsUseCase charts;

    AdminSizeChartController(ManageSizeChartsUseCase charts) {
        this.charts = charts;
    }

    @GetMapping
    List<AdminSizeChartView> list() {
        return charts.sizeCharts();
    }

    /** Tworzy (bez {@code version}) albo zastępuje tabelę kategorii; zwraca stan po zapisie. */
    @PutMapping("/{categoryId}")
    AdminSizeChartView save(@PathVariable UUID categoryId, @Valid @RequestBody SizeChartRequest request) {
        CategoryId category = CategoryId.of(categoryId);
        charts.save(category, request.version(), request.columns(), request.toRows());
        // osobny odczyt po zatwierdzeniu transakcji — wersja jest już podbita
        return charts.sizeChart(category).orElseThrow();
    }

    @DeleteMapping("/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID categoryId) {
        charts.delete(CategoryId.of(categoryId));
    }

    record SizeChartRequest(@PositiveOrZero Long version,
                            @NotNull @Size(min = 1, max = 6) List<@NotNull BodyMeasurement> columns,
                            @NotNull @Size(max = 40) List<@NotNull @Valid RowRequest> rows) {

        Map<SizeId, Map<BodyMeasurement, SizeChart.Range>> toRows() {
            Map<SizeId, Map<BodyMeasurement, SizeChart.Range>> result = new LinkedHashMap<>();
            rows.forEach(row -> {
                Map<BodyMeasurement, SizeChart.Range> cells = new EnumMap<>(BodyMeasurement.class);
                row.values().forEach((measurement, range) -> cells.put(measurement,
                        new SizeChart.Range(range.min(), range.max())));
                result.put(SizeId.of(row.sizeId()), cells);
            });
            return result;
        }
    }

    record RowRequest(@NotNull UUID sizeId,
                      @NotNull @Size(max = 6) Map<@NotNull BodyMeasurement, @NotNull @Valid RangeRequest> values) {
    }

    record RangeRequest(@NotNull BigDecimal min, BigDecimal max) {
    }
}
