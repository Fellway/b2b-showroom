import pl from "../../../messages/pl.json";
import type { BodyMeasurement, CareGroup, Fiber, GarmentMeasurement, GarmentPart } from "@/lib/specs";

/**
 * Polskie nazwy kodów specyfikacji dla panelu (D27) — z tych samych komunikatów co katalog (`messages/pl.json`),
 * żeby panel i strona kupca zawsze nazywały włókna i symbole tak samo.
 */
const specs = pl.specs;

export const fiberLabel = (fiber: Fiber) => (specs.fiber as Record<string, string>)[fiber] ?? fiber;
export const partLabel = (part: GarmentPart) => (specs.part as Record<string, string>)[part] ?? part;
export const garmentLabel = (m: GarmentMeasurement) => (specs.garment as Record<string, string>)[m] ?? m;
export const bodyLabel = (m: BodyMeasurement) => (specs.body as Record<string, string>)[m] ?? m;
export const careGroupLabel = (group: CareGroup) => (specs.careSymbol.group as Record<string, string>)[group] ?? group;
export const careLabel = (group: CareGroup, code: string) =>
  ((specs.careSymbol as unknown as Record<CareGroup, Record<string, string>>)[group] ?? {})[code] ?? code;
