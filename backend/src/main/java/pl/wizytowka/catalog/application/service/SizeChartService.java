package pl.wizytowka.catalog.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.wizytowka.catalog.application.port.in.ManageSizeChartsUseCase;
import pl.wizytowka.catalog.application.port.out.CategoryRepository;
import pl.wizytowka.catalog.application.port.out.SizeChartRepository;
import pl.wizytowka.catalog.application.port.out.SizeRepository;
import pl.wizytowka.catalog.application.view.AdminSizeChartView;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeId;
import pl.wizytowka.shared.application.Versions;
import pl.wizytowka.shared.domain.ResourceConflictException;
import pl.wizytowka.shared.domain.ResourceNotFoundException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
class SizeChartService implements ManageSizeChartsUseCase {

    private final SizeChartRepository charts;
    private final CategoryRepository categories;
    private final SizeRepository sizes;

    SizeChartService(SizeChartRepository charts, CategoryRepository categories, SizeRepository sizes) {
        this.charts = charts;
        this.categories = categories;
        this.sizes = sizes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminSizeChartView> sizeCharts() {
        return charts.findAll().stream().map(AdminSizeChartView::of).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminSizeChartView> sizeChart(CategoryId categoryId) {
        return charts.findByCategory(categoryId).map(AdminSizeChartView::of);
    }

    @Override
    public void save(CategoryId categoryId, Long expectedVersion, List<BodyMeasurement> columns,
                                   Map<SizeId, Map<BodyMeasurement, SizeChart.Range>> rows) {
        if (!categories.existsById(categoryId)) {
            throw new ResourceNotFoundException("catalog.category.not-found", "Category not found");
        }
        rows.keySet().forEach(size -> {
            if (!sizes.existsById(size)) {
                throw new ResourceNotFoundException("catalog.size.not-found", "Size not found");
            }
        });
        Optional<SizeChart> existing = charts.findByCategory(categoryId);
        SizeChart chart;
        if (existing.isPresent()) {
            chart = existing.get();
            if (expectedVersion == null) {
                throw new ResourceConflictException("catalog.size-chart.exists",
                        "This category already has a size chart; reload and edit it");
            }
            Versions.require(expectedVersion, chart.version());
            chart.update(columns, rows);
        } else {
            chart = SizeChart.create(categoryId, columns, rows);
        }
        charts.save(chart);
    }

    @Override
    public void delete(CategoryId categoryId) {
        SizeChart chart = charts.findByCategory(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("catalog.size-chart.not-found", "Size chart not found"));
        charts.delete(chart);
    }
}
