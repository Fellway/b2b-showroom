package pl.wizytowka.catalog.domain;

/**
 * Włókna tekstylne według nazw z załącznika I rozporządzenia (UE) nr 1007/2011 (D27). Nazwy w językach
 * interfejsu podaje frontend (komunikaty {@code specs.fiber.*}) — w bazie i API tylko kod.
 * Lista obejmuje włókna spotykane w odzieży damskiej; rozszerzenie = nowa stała (bez migracji).
 */
public enum Fiber {
    COTTON,
    LINEN,
    HEMP,
    SILK,
    WOOL,
    CASHMERE,
    ALPACA,
    MOHAIR,
    ANGORA,
    CAMEL,
    VISCOSE,
    MODAL,
    LYOCELL,
    CUPRO,
    ACETATE,
    TRIACETATE,
    POLYESTER,
    POLYAMIDE,
    ACRYLIC,
    MODACRYLIC,
    ELASTANE,
    ELASTODIENE,
    POLYPROPYLENE,
    METAL,
    METALLISED,
    OTHER
}
