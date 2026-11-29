package pl.wizytowka.catalog.domain;

import org.junit.jupiter.api.Test;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.wizytowka.catalog.domain.CatalogTestData.EAN_1;

/** Skład, wymiary i tabela rozmiarów marki (D27). */
class ProductSpecificationTest {

    final ColorId navy = ColorId.newId();
    final SizeId s36 = SizeId.newId();
    final SizeId s38 = SizeId.newId();

    @Test
    void compositionMustAddUpTo100PerPartAndIsSortedByShare() {
        Composition composition = new Composition(Map.of(
                GarmentPart.SHELL, List.of(new Composition.Share(Fiber.ELASTANE, 5), new Composition.Share(Fiber.VISCOSE, 95)),
                GarmentPart.LINING, List.of(new Composition.Share(Fiber.POLYESTER, 100)),
                GarmentPart.TRIM, List.of()));

        assertThat(composition.parts()).containsOnlyKeys(GarmentPart.SHELL, GarmentPart.LINING);
        assertThat(composition.parts().get(GarmentPart.SHELL)).extracting(Composition.Share::fiber)
                .containsExactly(Fiber.VISCOSE, Fiber.ELASTANE);

        assertThatThrownBy(() -> new Composition(Map.of(GarmentPart.SHELL,
                List.of(new Composition.Share(Fiber.COTTON, 60), new Composition.Share(Fiber.LINEN, 30)))))
                .hasFieldOrPropertyWithValue("code", "catalog.composition.sum");
        assertThatThrownBy(() -> new Composition(Map.of(GarmentPart.SHELL,
                List.of(new Composition.Share(Fiber.COTTON, 50), new Composition.Share(Fiber.COTTON, 50)))))
                .hasFieldOrPropertyWithValue("code", "catalog.composition.duplicate-fiber");
        assertThatThrownBy(() -> new Composition.Share(Fiber.SILK, 0))
                .hasFieldOrPropertyWithValue("code", "catalog.composition.percent");
    }

    @Test
    void measurementsAreRoundedToMillimetresAndBounded() {
        ProductMeasurements measurements = new ProductMeasurements(Map.of(s36,
                Map.of(GarmentMeasurement.TOTAL_LENGTH, new BigDecimal("98.46"))));

        assertThat(measurements.values().get(s36).get(GarmentMeasurement.TOTAL_LENGTH)).isEqualByComparingTo("98.5");
        assertThatThrownBy(() -> new ProductMeasurements(Map.of(s36, Map.of(GarmentMeasurement.BUST_WIDTH, BigDecimal.ZERO))))
                .isInstanceOf(InvalidValueException.class)
                .hasFieldOrPropertyWithValue("code", "catalog.measurement.value");
        assertThatThrownBy(() -> new ProductMeasurements(Map.of(s36, Map.of(GarmentMeasurement.BUST_WIDTH,
                new BigDecimal("501"))))).hasFieldOrPropertyWithValue("code", "catalog.measurement.value");
        assertThat(new ProductMeasurements(Map.of(s38, Map.of())).noneGiven()).as("pusty wiersz jest pomijany").isTrue();
    }

    @Test
    void measurementsOnlyForSizesTheProductIsOfferedIn() {
        Product product = CatalogTestData.product();
        product.addVariant(navy, s36, Sku.of("X-36"), Gtin.of(EAN_1));
        Composition linen = new Composition(Map.of(GarmentPart.SHELL, List.of(new Composition.Share(Fiber.LINEN, 100))));
        CareLabel care = new CareLabel(CareLabel.Washing.WASH_30, null, null, CareLabel.Ironing.IRON_LOW, null);

        assertThatThrownBy(() -> product.updateSpecification(new ProductSpecification(linen, care,
                new ProductMeasurements(Map.of(s38, Map.of(GarmentMeasurement.TOTAL_LENGTH, BigDecimal.TEN))))))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasFieldOrPropertyWithValue("code", "catalog.measurement.size-not-offered");

        product.updateSpecification(new ProductSpecification(linen, care,
                new ProductMeasurements(Map.of(s36, Map.of(GarmentMeasurement.TOTAL_LENGTH, new BigDecimal("96"))))));
        assertThat(product.specification().composition()).isEqualTo(linen);
        assertThat(product.specification().care().ironing()).isEqualTo(CareLabel.Ironing.IRON_LOW);
        assertThat(CareLabel.empty().noneGiven()).isTrue();
    }

    @Test
    void sizeChartNeedsColumnsValuesOnlyInColumnsAndValidRanges() {
        CategoryId dresses = CategoryId.newId();
        SizeChart chart = SizeChart.create(dresses, List.of(BodyMeasurement.BUST, BodyMeasurement.WAIST), Map.of(
                s36, Map.of(BodyMeasurement.BUST, new SizeChart.Range(new BigDecimal("84"), new BigDecimal("88"))),
                s38, Map.of()));

        assertThat(chart.rows()).as("rozmiar bez wartości jest pomijany").containsOnlyKeys(s36);
        assertThat(new SizeChart.Range(new BigDecimal("90"), new BigDecimal("90")).max())
                .as("równy zakres = jedna wartość").isNull();
        assertThatThrownBy(() -> new SizeChart.Range(new BigDecimal("90"), new BigDecimal("86")))
                .hasFieldOrPropertyWithValue("code", "catalog.size-chart.range");
        assertThatThrownBy(() -> chart.update(List.of(), Map.of()))
                .hasFieldOrPropertyWithValue("code", "catalog.size-chart.columns");
        assertThatThrownBy(() -> chart.update(List.of(BodyMeasurement.BUST),
                Map.of(s36, Map.of(BodyMeasurement.HIPS, new SizeChart.Range(BigDecimal.TEN, null)))))
                .hasFieldOrPropertyWithValue("code", "catalog.size-chart.columns");
        assertThatThrownBy(() -> chart.update(List.of(BodyMeasurement.BUST), Map.of(s36, Map.of())))
                .hasFieldOrPropertyWithValue("code", "catalog.size-chart.rows");
    }
}
