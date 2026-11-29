package pl.wizytowka.catalog.domain;

import pl.wizytowka.shared.domain.InvalidValueException;

import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Skład surowcowy wyrobu (D27): dla każdej części (materiał zasadniczy, podszewka, wstawki) lista włókien
 * z udziałem procentowym. Udziały są liczbami całkowitymi 1–100 i w każdej części sumują się do 100;
 * włókna są uporządkowane malejąco według udziału (tak podaje się je na etykiecie). Brak składu = pusta mapa.
 */
public record Composition(Map<GarmentPart, List<Share>> parts) {

    public record Share(Fiber fiber, int percent) {

        public Share {
            Objects.requireNonNull(fiber, "fiber");
            if (percent < 1 || percent > 100) {
                throw new InvalidValueException("catalog.composition.percent", "Fiber share must be between 1 and 100");
            }
        }
    }

    public Composition {
        Objects.requireNonNull(parts, "parts");
        Map<GarmentPart, List<Share>> normalized = new EnumMap<>(GarmentPart.class);
        parts.forEach((part, shares) -> {
            Objects.requireNonNull(part, "part");
            if (shares == null || shares.isEmpty()) {
                return;
            }
            Set<Fiber> fibers = new HashSet<>();
            int sum = 0;
            for (Share share : shares) {
                if (!fibers.add(share.fiber())) {
                    throw new InvalidValueException("catalog.composition.duplicate-fiber",
                            "Each fiber may appear only once in a garment part");
                }
                sum += share.percent();
            }
            if (sum != 100) {
                throw new InvalidValueException("catalog.composition.sum",
                        "Fiber shares of " + part + " must add up to 100% (got " + sum + "%)");
            }
            normalized.put(part, shares.stream()
                    .sorted(Comparator.comparingInt(Share::percent).reversed().thenComparing(Share::fiber))
                    .toList());
        });
        parts = Collections.unmodifiableMap(normalized);
    }

    public static Composition empty() {
        return new Composition(Map.of());
    }

    public boolean noneGiven() {
        return parts.isEmpty();
    }
}
