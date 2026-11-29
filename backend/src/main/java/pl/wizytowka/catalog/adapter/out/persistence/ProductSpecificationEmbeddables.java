package pl.wizytowka.catalog.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.util.UUID;

/** Wiersze tabel specyfikacji produktu (D27) — kolekcje elementów encji produktu. */
final class ProductSpecificationEmbeddables {

    private ProductSpecificationEmbeddables() {
    }

    /** Włókno w części wyrobu; {@code position} = kolejność na etykiecie (malejąco według udziału). */
    @Embeddable
    record CompositionRow(
            @Column(name = "part", nullable = false, length = 16) String part,
            @Column(name = "position", nullable = false) short position,
            @Column(name = "fiber", nullable = false, length = 32) String fiber,
            @Column(name = "percent", nullable = false) short percent) {
    }

    @Embeddable
    record MeasurementCell(
            @Column(name = "size_id", nullable = false) UUID sizeId,
            @Column(name = "measurement", nullable = false, length = 24) String measurement,
            @Column(name = "value_cm", nullable = false, precision = 5, scale = 1) BigDecimal valueCm) {
    }
}
