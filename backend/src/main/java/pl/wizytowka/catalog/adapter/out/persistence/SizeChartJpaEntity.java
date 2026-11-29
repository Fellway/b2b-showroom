package pl.wizytowka.catalog.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Tabela rozmiarów marki (D27): kolumny (wymiary) i komórki rozmiar × wymiar → zakres w cm. */
@Entity
@Table(name = "size_chart")
class SizeChartJpaEntity {

    @Id
    UUID id;

    @Column(name = "category_id", nullable = false, updatable = false)
    UUID categoryId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    Long version;

    @ElementCollection
    @CollectionTable(name = "size_chart_column", joinColumns = @JoinColumn(name = "size_chart_id"))
    Set<ColumnRow> columns = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "size_chart_value", joinColumns = @JoinColumn(name = "size_chart_id"))
    Set<ValueCell> values = new HashSet<>();

    protected SizeChartJpaEntity() {
    }

    SizeChartJpaEntity(UUID id, UUID categoryId) {
        this.id = id;
        this.categoryId = categoryId;
    }

    @Embeddable
    record ColumnRow(@Column(name = "position", nullable = false) short position,
                     @Column(name = "measurement", nullable = false, length = 24) String measurement) {
    }

    @Embeddable
    record ValueCell(@Column(name = "size_id", nullable = false) UUID sizeId,
                     @Column(name = "measurement", nullable = false, length = 24) String measurement,
                     @Column(name = "min_cm", nullable = false, precision = 5, scale = 1) BigDecimal minCm,
                     @Column(name = "max_cm", precision = 5, scale = 1) BigDecimal maxCm) {
    }
}
