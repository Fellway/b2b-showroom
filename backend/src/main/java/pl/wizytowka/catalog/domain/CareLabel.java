package pl.wizytowka.catalog.domain;

/**
 * Symbole konserwacji (D27) — po jednym z pięciu rodzajów, jak na wszywce: pranie, wybielanie, suszenie
 * w bębnie, prasowanie, czyszczenie profesjonalne. Każdy rodzaj opcjonalny ({@code null} = nie podano).
 * Opisy symboli w językach interfejsu podaje frontend (komunikaty {@code specs.care.*}).
 */
public record CareLabel(Washing washing, Bleaching bleaching, Drying drying, Ironing ironing,
                        ProfessionalCleaning professional) {

    public enum Washing { WASH_95, WASH_60, WASH_60_GENTLE, WASH_40, WASH_40_GENTLE, WASH_40_VERY_GENTLE, WASH_30,
        WASH_30_GENTLE, WASH_30_VERY_GENTLE, HAND_WASH, DO_NOT_WASH }

    public enum Bleaching { ANY_BLEACH, OXYGEN_ONLY, DO_NOT_BLEACH }

    /** Suszenie w suszarce bębnowej. */
    public enum Drying { TUMBLE_NORMAL, TUMBLE_LOW, DO_NOT_TUMBLE_DRY }

    public enum Ironing { IRON_HIGH, IRON_MEDIUM, IRON_LOW, DO_NOT_IRON }

    public enum ProfessionalCleaning { DRY_CLEAN_P, DRY_CLEAN_P_GENTLE, DRY_CLEAN_F, DRY_CLEAN_F_GENTLE, WET_CLEAN,
        DO_NOT_DRY_CLEAN }

    public static CareLabel empty() {
        return new CareLabel(null, null, null, null, null);
    }

    /** Nazwa bez przedrostka {@code is} — rekord trafia do JSON-a, a {@code isX()} Jackson uznałby za pole. */
    public boolean noneGiven() {
        return washing == null && bleaching == null && drying == null && ironing == null && professional == null;
    }
}
