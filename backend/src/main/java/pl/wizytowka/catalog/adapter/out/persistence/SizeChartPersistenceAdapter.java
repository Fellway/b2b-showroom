package pl.wizytowka.catalog.adapter.out.persistence;

import org.springframework.stereotype.Component;
import pl.wizytowka.catalog.application.port.out.SizeChartRepository;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeChartId;
import pl.wizytowka.catalog.domain.SizeId;
import pl.wizytowka.shared.application.Versions;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
class SizeChartPersistenceAdapter implements SizeChartRepository {

    private final SizeChartJpaRepository repository;

    SizeChartPersistenceAdapter(SizeChartJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<SizeChart> findByCategory(CategoryId categoryId) {
        return repository.findByCategoryId(categoryId.value()).map(SizeChartPersistenceAdapter::toDomain);
    }

    @Override
    public List<SizeChart> findAll() {
        return repository.findAll().stream().map(SizeChartPersistenceAdapter::toDomain).toList();
    }

    @Override
    public void save(SizeChart chart) {
        SizeChartJpaEntity entity = repository.findById(chart.id().value())
                .map(existing -> {
                    Versions.require(chart.version(), existing.version);
                    return existing;
                })
                .orElseGet(() -> new SizeChartJpaEntity(chart.id().value(), chart.categoryId().value()));
        Set<SizeChartJpaEntity.ColumnRow> columns = new HashSet<>();
        for (int i = 0; i < chart.columns().size(); i++) {
            columns.add(new SizeChartJpaEntity.ColumnRow((short) i, chart.columns().get(i).name()));
        }
        Set<SizeChartJpaEntity.ValueCell> values = new HashSet<>();
        chart.rows().forEach((size, row) -> row.forEach((measurement, range) -> values.add(
                new SizeChartJpaEntity.ValueCell(size.value(), measurement.name(), range.min(), range.max()))));
        replace(entity.columns, columns);
        replace(entity.values, values);
        // zmiana samych kolekcji też musi podbić wersję tabeli (optymistyczne blokowanie edycji w panelu)
        entity.updatedAt = java.time.Instant.now();
        repository.save(entity);
    }

    @Override
    public void delete(SizeChart chart) {
        repository.deleteById(chart.id().value());
    }

    private static <T> void replace(Set<T> current, Set<T> desired) {
        if (!current.equals(desired)) {
            current.retainAll(desired);
            current.addAll(desired);
        }
    }

    private static SizeChart toDomain(SizeChartJpaEntity entity) {
        List<BodyMeasurement> columns = entity.columns.stream()
                .sorted(Comparator.comparingInt(SizeChartJpaEntity.ColumnRow::position))
                .map(column -> BodyMeasurement.valueOf(column.measurement()))
                .toList();
        Map<SizeId, Map<BodyMeasurement, SizeChart.Range>> rows = new LinkedHashMap<>();
        entity.values.forEach(cell -> rows
                .computeIfAbsent(SizeId.of(cell.sizeId()), k -> new EnumMap<>(BodyMeasurement.class))
                .put(BodyMeasurement.valueOf(cell.measurement()), new SizeChart.Range(cell.minCm(), cell.maxCm())));
        return SizeChart.restore(SizeChartId.of(entity.id), CategoryId.of(entity.categoryId), columns, rows,
                entity.version);
    }
}
