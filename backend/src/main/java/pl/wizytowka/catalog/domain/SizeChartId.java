package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.Uuids;

import java.util.Objects;
import java.util.UUID;

public record SizeChartId(UUID value) {

    public SizeChartId {
        Objects.requireNonNull(value, "SizeChartId value");
    }

    public static SizeChartId newId() {
        return new SizeChartId(Uuids.v7());
    }

    public static SizeChartId of(UUID value) {
        return new SizeChartId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
