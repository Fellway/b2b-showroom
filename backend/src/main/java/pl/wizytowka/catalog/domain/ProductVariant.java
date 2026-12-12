package pl.wizytowka.catalog.domain;

import java.util.Objects;

/** Pozycja handlowa: kolor x rozmiar, identyfikowana przez SKU (marka nie używa EAN, D37). Część agregatu {@link Product}. */
public final class ProductVariant {

    private final VariantId id;
    private final ColorId colorId;
    private final SizeId sizeId;
    private Sku sku;
    private boolean active;

    private ProductVariant(VariantId id, ColorId colorId, SizeId sizeId, Sku sku, boolean active) {
        this.id = Objects.requireNonNull(id);
        this.colorId = Objects.requireNonNull(colorId);
        this.sizeId = Objects.requireNonNull(sizeId);
        this.sku = Objects.requireNonNull(sku);
        this.active = active;
    }

    static ProductVariant create(ColorId colorId, SizeId sizeId, Sku sku) {
        return new ProductVariant(VariantId.newId(), colorId, sizeId, sku, true);
    }

    public static ProductVariant restore(VariantId id, ColorId colorId, SizeId sizeId, Sku sku, boolean active) {
        return new ProductVariant(id, colorId, sizeId, sku, active);
    }

    void update(Sku sku, boolean active) {
        this.sku = Objects.requireNonNull(sku);
        this.active = active;
    }

    public VariantId id() {
        return id;
    }

    public ColorId colorId() {
        return colorId;
    }

    public SizeId sizeId() {
        return sizeId;
    }

    public Sku sku() {
        return sku;
    }

    public boolean isActive() {
        return active;
    }
}
