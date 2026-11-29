/**
 * Specyfikacja modelu (D27): kody włókien, części wyrobu, wymiarów i symboli konserwacji — w tej samej kolejności
 * co w backendzie. Nazwy w językach interfejsu są w komunikatach `specs.*` (także w panelu — z `messages/pl.json`).
 */

export const FIBERS = [
  "COTTON", "LINEN", "HEMP", "SILK", "WOOL", "CASHMERE", "ALPACA", "MOHAIR", "ANGORA", "CAMEL", "VISCOSE", "MODAL",
  "LYOCELL", "CUPRO", "ACETATE", "TRIACETATE", "POLYESTER", "POLYAMIDE", "ACRYLIC", "MODACRYLIC", "ELASTANE",
  "ELASTODIENE", "POLYPROPYLENE", "METAL", "METALLISED", "OTHER",
] as const;
export type Fiber = (typeof FIBERS)[number];

export const GARMENT_PARTS = ["SHELL", "LINING", "TRIM"] as const;
export type GarmentPart = (typeof GARMENT_PARTS)[number];

export const GARMENT_MEASUREMENTS = [
  "TOTAL_LENGTH", "SHOULDER_WIDTH", "BUST_WIDTH", "WAIST_WIDTH", "HIP_WIDTH", "HEM_WIDTH", "SLEEVE_LENGTH", "INSIDE_LEG",
] as const;
export type GarmentMeasurement = (typeof GARMENT_MEASUREMENTS)[number];

export const BODY_MEASUREMENTS = ["HEIGHT", "BUST", "UNDERBUST", "WAIST", "HIPS", "INSIDE_LEG"] as const;
export type BodyMeasurement = (typeof BODY_MEASUREMENTS)[number];

/** Rodzaje symboli konserwacji w kolejności jak na wszywce. */
export const CARE_GROUPS = {
  washing: [
    "WASH_95", "WASH_60", "WASH_60_GENTLE", "WASH_40", "WASH_40_GENTLE", "WASH_40_VERY_GENTLE", "WASH_30",
    "WASH_30_GENTLE", "WASH_30_VERY_GENTLE", "HAND_WASH", "DO_NOT_WASH",
  ],
  bleaching: ["ANY_BLEACH", "OXYGEN_ONLY", "DO_NOT_BLEACH"],
  drying: ["TUMBLE_NORMAL", "TUMBLE_LOW", "DO_NOT_TUMBLE_DRY"],
  ironing: ["IRON_HIGH", "IRON_MEDIUM", "IRON_LOW", "DO_NOT_IRON"],
  professional: ["DRY_CLEAN_P", "DRY_CLEAN_P_GENTLE", "DRY_CLEAN_F", "DRY_CLEAN_F_GENTLE", "WET_CLEAN", "DO_NOT_DRY_CLEAN"],
} as const;
export type CareGroup = keyof typeof CARE_GROUPS;
export const CARE_GROUP_ORDER: CareGroup[] = ["washing", "bleaching", "drying", "ironing", "professional"];

export type CareLabel = Partial<Record<CareGroup, string | null>>;

export type FiberShare = { fiber: Fiber; percent: number };
export type CompositionPart = { part: GarmentPart; fibers: FiberShare[] };

export type Range = { min: number; max: number | null };

/** Wymiar w cm w języku strony: „98,5”. */
export const formatCm = (value: number, locale: string) =>
  new Intl.NumberFormat(locale, { maximumFractionDigits: 1 }).format(value);

/** Zakres w cm: „84–88” albo pojedyncza wartość. */
export const formatRange = (range: Range, locale: string) =>
  range.max == null ? formatCm(range.min, locale) : `${formatCm(range.min, locale)}–${formatCm(range.max, locale)}`;
