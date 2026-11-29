package pl.wizytowka.catalog.adapter.out.persistence;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pl.wizytowka.catalog.application.port.out.CatalogReadModel;
import pl.wizytowka.catalog.application.port.out.CategoryRepository;
import pl.wizytowka.catalog.application.port.out.ColorRepository;
import pl.wizytowka.catalog.application.port.out.ProductRepository;
import pl.wizytowka.catalog.application.port.out.SizeChartRepository;
import pl.wizytowka.catalog.application.port.out.SizeRepository;
import pl.wizytowka.catalog.application.view.ProductDetailView;
import pl.wizytowka.catalog.domain.BodyMeasurement;
import pl.wizytowka.catalog.domain.CareLabel;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.ColorId;
import pl.wizytowka.catalog.domain.Composition;
import pl.wizytowka.catalog.domain.Fiber;
import pl.wizytowka.catalog.domain.GarmentMeasurement;
import pl.wizytowka.catalog.domain.GarmentPart;
import pl.wizytowka.catalog.domain.Product;
import pl.wizytowka.catalog.domain.ProductMeasurements;
import pl.wizytowka.catalog.domain.ProductSpecification;
import pl.wizytowka.catalog.domain.SizeChart;
import pl.wizytowka.catalog.domain.SizeId;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ConcurrentModificationException;
import pl.wizytowka.support.PersistenceTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Skład, symbole, wymiary (V5) i tabela rozmiarów dziedziczona po kategorii nadrzędnej (D27). */
@PersistenceTest
class SpecificationPersistenceTest {

    @Autowired
    ProductRepository products;
    @Autowired
    CategoryRepository categories;
    @Autowired
    ColorRepository colors;
    @Autowired
    SizeRepository sizes;
    @Autowired
    SizeChartRepository charts;
    @Autowired
    CatalogReadModel readModel;
    @Autowired
    EntityManager entityManager;

    CatalogFixture fixture;
    CategoryId dresses;
    CategoryId midi;
    ColorId navy;
    SizeId s36;
    SizeId s38;

    @BeforeEach
    void setUp() {
        fixture = new CatalogFixture(categories, colors, sizes, products);
        dresses = fixture.category("sukienki", null, true, "Sukienki");
        midi = fixture.category("sukienki-midi", dresses, true, "Sukienki midi");
        navy = fixture.color("NAVY", "#1C2340", "Granatowy", "Navy");
        s36 = fixture.size("36", 10);
        s38 = fixture.size("38", 20);
    }

    @Test
    void specificationRoundTripsAndChangesBumpVersion() {
        Product product = fixture.product(midi, "sukienka-midi", "SM-1").variant(navy, s36).variant(navy, s38).save();
        flushAndClear();

        Product loaded = products.findById(product.id()).orElseThrow();
        ProductSpecification specification = new ProductSpecification(
                new Composition(Map.of(
                        GarmentPart.SHELL, List.of(new Composition.Share(Fiber.VISCOSE, 95), new Composition.Share(Fiber.ELASTANE, 5)),
                        GarmentPart.LINING, List.of(new Composition.Share(Fiber.POLYESTER, 100)))),
                new CareLabel(CareLabel.Washing.WASH_30_GENTLE, CareLabel.Bleaching.DO_NOT_BLEACH, null,
                        CareLabel.Ironing.IRON_LOW, CareLabel.ProfessionalCleaning.DRY_CLEAN_P),
                new ProductMeasurements(Map.of(
                        s36, Map.of(GarmentMeasurement.TOTAL_LENGTH, new BigDecimal("98.5"), GarmentMeasurement.BUST_WIDTH, new BigDecimal("44")),
                        s38, Map.of(GarmentMeasurement.TOTAL_LENGTH, new BigDecimal("99.5")))));
        loaded.updateSpecification(specification);
        products.save(loaded);
        flushAndClear();

        Product reloaded = products.findById(product.id()).orElseThrow();
        assertThat(reloaded.version()).isEqualTo(1);
        assertThat(reloaded.specification()).isEqualTo(specification);
        assertThatThrownBy(() -> products.save(loaded)).as("nieaktualna wersja")
                .isInstanceOf(ConcurrentModificationException.class);
    }

    @Test
    void sizeChartIsInheritedFromParentCategoryAndRowsFollowSizeOrder() {
        charts.save(SizeChart.create(dresses, List.of(BodyMeasurement.BUST, BodyMeasurement.HIPS), Map.of(
                s38, Map.of(BodyMeasurement.BUST, new SizeChart.Range(new BigDecimal("88"), new BigDecimal("92"))),
                s36, Map.of(BodyMeasurement.BUST, new SizeChart.Range(new BigDecimal("84"), new BigDecimal("88")),
                        BodyMeasurement.HIPS, new SizeChart.Range(new BigDecimal("92"), null)))));
        Product product = fixture.product(midi, "sukienka-z-tabela", "SM-2").variant(navy, s36)
                .published(Instant.parse("2026-11-27T10:00:00Z")).save();
        product.updateSpecification(new ProductSpecification(Composition.empty(), CareLabel.empty(),
                new ProductMeasurements(Map.of(s36, Map.of(GarmentMeasurement.TOTAL_LENGTH, new BigDecimal("97"))))));
        products.save(product);
        flushAndClear();

        ProductDetailView view = readModel.findPublishedProduct("sukienka-z-tabela", CatalogLanguage.PL).orElseThrow();

        assertThat(view.sizeChart().categoryName()).as("tabela kategorii nadrzędnej").isEqualTo("Sukienki");
        assertThat(view.sizeChart().columns()).containsExactly(BodyMeasurement.BUST, BodyMeasurement.HIPS);
        assertThat(view.sizeChart().rows()).extracting(ProductDetailView.SizeChartRow::sizeCode).containsExactly("36", "38");
        assertThat(view.sizeChart().rows().getFirst().values().get(BodyMeasurement.HIPS).max()).isNull();
        assertThat(view.measurements().columns()).containsExactly(GarmentMeasurement.TOTAL_LENGTH);
        assertThat(view.composition()).isEmpty();
        assertThat(charts.findByCategory(dresses)).isPresent();
        assertThat(charts.findByCategory(midi)).isEmpty();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
