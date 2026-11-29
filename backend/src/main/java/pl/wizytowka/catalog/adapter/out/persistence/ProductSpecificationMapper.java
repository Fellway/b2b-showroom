package pl.wizytowka.catalog.adapter.out.persistence;

import pl.wizytowka.catalog.adapter.out.persistence.ProductSpecificationEmbeddables.CompositionRow;
import pl.wizytowka.catalog.adapter.out.persistence.ProductSpecificationEmbeddables.MeasurementCell;
import pl.wizytowka.catalog.domain.CareLabel;
import pl.wizytowka.catalog.domain.Composition;
import pl.wizytowka.catalog.domain.Fiber;
import pl.wizytowka.catalog.domain.GarmentMeasurement;
import pl.wizytowka.catalog.domain.GarmentPart;
import pl.wizytowka.catalog.domain.ProductMeasurements;
import pl.wizytowka.catalog.domain.ProductSpecification;
import pl.wizytowka.catalog.domain.SizeId;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Specyfikacja produktu (D27) ↔ kolumny i kolekcje encji produktu. */
final class ProductSpecificationMapper {

    private ProductSpecificationMapper() {
    }

    static ProductSpecification toDomain(ProductJpaEntity entity) {
        return new ProductSpecification(composition(entity), care(entity), measurements(entity));
    }

    static Composition composition(ProductJpaEntity entity) {
        Map<GarmentPart, List<Composition.Share>> parts = new EnumMap<>(GarmentPart.class);
        entity.getComposition().stream()
                .sorted(Comparator.comparing(CompositionRow::part).thenComparingInt(CompositionRow::position))
                .forEach(row -> parts.computeIfAbsent(GarmentPart.valueOf(row.part()), k -> new ArrayList<>())
                        .add(new Composition.Share(Fiber.valueOf(row.fiber()), row.percent())));
        return new Composition(parts);
    }

    static CareLabel care(ProductJpaEntity entity) {
        String[] care = entity.getCare();
        return new CareLabel(
                parse(care[0], CareLabel.Washing::valueOf),
                parse(care[1], CareLabel.Bleaching::valueOf),
                parse(care[2], CareLabel.Drying::valueOf),
                parse(care[3], CareLabel.Ironing::valueOf),
                parse(care[4], CareLabel.ProfessionalCleaning::valueOf));
    }

    static ProductMeasurements measurements(ProductJpaEntity entity) {
        Map<SizeId, Map<GarmentMeasurement, BigDecimal>> values = new LinkedHashMap<>();
        entity.getMeasurements().forEach(cell -> values
                .computeIfAbsent(SizeId.of(cell.sizeId()), k -> new EnumMap<>(GarmentMeasurement.class))
                .put(GarmentMeasurement.valueOf(cell.measurement()), cell.valueCm()));
        return new ProductMeasurements(values);
    }

    /** Synchronizuje zarządzane kolekcje w miejscu — tylko gdy treść faktycznie się zmieniła. */
    static void apply(ProductSpecification specification, ProductJpaEntity entity) {
        Set<CompositionRow> composition = new HashSet<>();
        specification.composition().parts().forEach((part, shares) -> {
            for (int i = 0; i < shares.size(); i++) {
                Composition.Share share = shares.get(i);
                composition.add(new CompositionRow(part.name(), (short) i, share.fiber().name(), (short) share.percent()));
            }
        });
        replace(entity.getComposition(), composition);

        Set<MeasurementCell> measurements = new HashSet<>();
        specification.measurements().values().forEach((size, row) -> row.forEach((measurement, value) ->
                measurements.add(new MeasurementCell(size.value(), measurement.name(), value))));
        replace(entity.getMeasurements(), measurements);

        CareLabel care = specification.care();
        entity.setCare(name(care.washing()), name(care.bleaching()), name(care.drying()), name(care.ironing()),
                name(care.professional()));
    }

    private static <T> void replace(Set<T> current, Set<T> desired) {
        if (!current.equals(desired)) {
            current.retainAll(desired);
            current.addAll(desired);
        }
    }

    private static <E extends Enum<E>> E parse(String value, Function<String, E> parser) {
        return value == null ? null : parser.apply(value);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
