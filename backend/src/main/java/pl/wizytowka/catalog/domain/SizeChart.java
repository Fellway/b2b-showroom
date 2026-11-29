package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.InvalidValueException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tabela rozmiarów marki dla kategorii (D27): dla jakiej sylwetki (wymiary ciała w cm) jest dany rozmiar.
 * Najwyżej jedna tabela na kategorię; produkt pokazuje tabelę swojej kategorii albo najbliższego przodka.
 * Wartość komórki to zakres („84–88”) albo pojedyncza liczba.
 */
public final class SizeChart {

    /** Zakres w cm; {@code max == null} = pojedyncza wartość. */
    public record Range(BigDecimal min, BigDecimal max) {

        public Range {
            min = Centimeters.of(min, "catalog.size-chart.value");
            max = max == null ? null : Centimeters.of(max, "catalog.size-chart.value");
            if (max != null && max.compareTo(min) < 0) {
                throw new InvalidValueException("catalog.size-chart.range", "Range maximum must not be below minimum");
            }
            if (max != null && max.compareTo(min) == 0) {
                max = null;
            }
        }
    }

    private final SizeChartId id;
    private final CategoryId categoryId;
    private List<BodyMeasurement> columns;
    private Map<SizeId, Map<BodyMeasurement, Range>> rows;
    private final long version;

    private SizeChart(SizeChartId id, CategoryId categoryId, List<BodyMeasurement> columns,
                      Map<SizeId, Map<BodyMeasurement, Range>> rows, long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
        apply(columns, rows);
        this.version = version;
    }

    public static SizeChart create(CategoryId categoryId, List<BodyMeasurement> columns,
                                   Map<SizeId, Map<BodyMeasurement, Range>> rows) {
        return new SizeChart(SizeChartId.newId(), categoryId, columns, rows, 0);
    }

    public static SizeChart restore(SizeChartId id, CategoryId categoryId, List<BodyMeasurement> columns,
                                    Map<SizeId, Map<BodyMeasurement, Range>> rows, long version) {
        return new SizeChart(id, categoryId, columns, rows, version);
    }

    public void update(List<BodyMeasurement> columns, Map<SizeId, Map<BodyMeasurement, Range>> rows) {
        apply(columns, rows);
    }

    /**
     * Kolumny = wymiary w kolejności wyświetlania (co najmniej jeden, bez powtórzeń); wiersze = rozmiary.
     * Komórka może zostać pusta, ale nie może dotyczyć wymiaru spoza kolumn.
     */
    private void apply(List<BodyMeasurement> columns, Map<SizeId, Map<BodyMeasurement, Range>> rows) {
        Objects.requireNonNull(columns, "columns");
        Objects.requireNonNull(rows, "rows");
        if (columns.isEmpty() || new HashSet<>(columns).size() != columns.size()) {
            throw new InvalidValueException("catalog.size-chart.columns",
                    "A size chart needs at least one measurement, each listed once");
        }
        Map<SizeId, Map<BodyMeasurement, Range>> normalized = new LinkedHashMap<>();
        rows.forEach((size, cells) -> {
            Objects.requireNonNull(size, "size");
            Map<BodyMeasurement, Range> row = new EnumMap<>(BodyMeasurement.class);
            (cells == null ? Map.<BodyMeasurement, Range>of() : cells).forEach((measurement, range) -> {
                if (!columns.contains(measurement)) {
                    throw new InvalidValueException("catalog.size-chart.columns",
                            "Value given for a measurement that is not a column: " + measurement);
                }
                row.put(measurement, Objects.requireNonNull(range, "range"));
            });
            // rozmiar bez żadnej wartości nie wnosi nic do tabeli (i nie przetrwałby zapisu — w bazie są komórki)
            if (!row.isEmpty()) {
                normalized.put(size, Collections.unmodifiableMap(row));
            }
        });
        if (normalized.isEmpty()) {
            throw new InvalidValueException("catalog.size-chart.rows", "A size chart needs at least one size with values");
        }
        this.columns = List.copyOf(columns);
        this.rows = Collections.unmodifiableMap(normalized);
    }

    public SizeChartId id() { return id; }
    public CategoryId categoryId() { return categoryId; }
    public List<BodyMeasurement> columns() { return columns; }
    public Map<SizeId, Map<BodyMeasurement, Range>> rows() { return rows; }
    public long version() { return version; }
}
