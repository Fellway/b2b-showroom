package pl.wizytowka.catalog.domain;

/**
 * Wymiary gotowego wyrobu mierzone na płasko (D27) — w tabeli wymiarów konkretnego modelu. Szerokości to
 * pomiar w jednej warstwie (obwód ≈ 2 × szerokość); opisy sposobu pomiaru podaje frontend.
 */
public enum GarmentMeasurement {
    TOTAL_LENGTH,
    SHOULDER_WIDTH,
    BUST_WIDTH,
    WAIST_WIDTH,
    HIP_WIDTH,
    HEM_WIDTH,
    SLEEVE_LENGTH,
    INSIDE_LEG
}
