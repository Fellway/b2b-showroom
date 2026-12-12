package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.Guard;

import java.util.Locale;
import java.util.Objects;

/** Słownik rozmiarów. Kolejność na rozmiarówce wynika z kodu ({@link SizeOrder}, D37), bez ręcznego numeru. */
public final class Size {

    private final SizeId id;
    private String code;
    private final long version;

    private Size(SizeId id, String code, long version) {
        this.id = Objects.requireNonNull(id);
        this.version = version;
        update(code);
    }

    public static Size create(String code) {
        return new Size(SizeId.newId(), code, 0);
    }

    public static Size restore(SizeId id, String code, long version) {
        return new Size(id, code, version);
    }

    public void update(String code) {
        this.code = Guard.requiredText(code, 16, "catalog.size.code").toUpperCase(Locale.ROOT);
    }

    public SizeId id() {
        return id;
    }

    public String code() {
        return code;
    }

    public long version() {
        return version;
    }
}
