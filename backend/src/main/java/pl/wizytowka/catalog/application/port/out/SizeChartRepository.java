package pl.wizytowka.catalog.application.port.out;

import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;

import java.util.List;
import java.util.Optional;

public interface SizeChartRepository {

    Optional<SizeChart> findByCategory(CategoryId categoryId);

    List<SizeChart> findAll();

    /** @throws pl.wizytowka.shared.domain.ConcurrentModificationException przy niezgodności wersji */
    void save(SizeChart chart);

    void delete(SizeChart chart);
}
