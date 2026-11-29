package pl.wizytowka.catalog.domain;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Wymiary gotowego modelu w cm (D27): rozmiar → wymiar → wartość. Wspólne dla wszystkich kolorów modelu.
 * Pusta mapa = wymiarów nie podano.
 */
public record ProductMeasurements(Map<SizeId, Map<GarmentMeasurement, BigDecimal>> values) {

    public ProductMeasurements {
        Objects.requireNonNull(values, "values");
        Map<SizeId, Map<GarmentMeasurement, BigDecimal>> normalized = new LinkedHashMap<>();
        values.forEach((size, row) -> {
            Objects.requireNonNull(size, "size");
            if (row == null || row.isEmpty()) {
                return;
            }
            Map<GarmentMeasurement, BigDecimal> cells = new EnumMap<>(GarmentMeasurement.class);
            row.forEach((measurement, value) -> cells.put(Objects.requireNonNull(measurement, "measurement"),
                    Centimeters.of(value, "catalog.measurement.value")));
            normalized.put(size, Collections.unmodifiableMap(cells));
        });
        values = Collections.unmodifiableMap(normalized);
    }

    public static ProductMeasurements empty() {
        return new ProductMeasurements(Map.of());
    }

    public Set<SizeId> sizes() {
        return values.keySet();
    }

    public boolean noneGiven() {
        return values.isEmpty();
    }
}
