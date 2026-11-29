import type { ReactNode } from "react";
import type { CareGroup } from "@/lib/specs";

/**
 * Symbol konserwacji (D27) narysowany prostymi kształtami w 24 × 24, kreską w kolorze tekstu: balia (pranie),
 * trójkąt (wybielanie), kwadrat z kołem (suszenie w bębnie), żelazko, koło z literą (czyszczenie profesjonalne).
 * Kreski pod symbolem = program delikatny / bardzo delikatny, przekreślenie = zakaz. Opis zawsze obok ikony.
 */
const STROKE = { fill: "none", stroke: "currentColor", strokeWidth: 1.4, strokeLinecap: "round", strokeLinejoin: "round" } as const;

const Cross = () => <path {...STROKE} d="M3.5 3.5 20.5 20.5M20.5 3.5 3.5 20.5" />;

/** Kreski pod symbolem: 1 = łagodnie, 2 = bardzo łagodnie. */
const Bars = ({ count }: { count: number }) => (
  <>
    {count >= 1 && <path {...STROKE} d="M5 21.2h14" />}
    {count >= 2 && <path {...STROKE} d="M5 23h14" />}
  </>
);

const Label = ({ children, y = 15.6, size = 6.5 }: { children: ReactNode; y?: number; size?: number }) => (
  <text x="12" y={y} textAnchor="middle" fontSize={size} fontWeight={500} fill="currentColor" fontFamily="inherit">
    {children}
  </text>
);

const Dots = ({ count, y, gap = 3 }: { count: number; y: number; gap?: number }) => (
  <>
    {Array.from({ length: count }, (_, i) => (
      <circle key={i} cx={12 + (i - (count - 1) / 2) * gap} cy={y} r={0.9} fill="currentColor" />
    ))}
  </>
);

function washing(code: string) {
  const tub = (
    <>
      <path {...STROKE} d="M3 7.5 5 18.5h14l2-11" />
      <path {...STROKE} d="M3 7.5c1.5-1.6 3-1.6 4.5 0s3 1.6 4.5 0 3-1.6 4.5 0 3 1.6 4.5 0" />
    </>
  );
  if (code === "DO_NOT_WASH") return <>{tub}<Cross /></>;
  if (code === "HAND_WASH") {
    return (
      <>
        {tub}
        <path {...STROKE} d="M9.5 15.5v-3.2M11.3 15.5v-4M13.1 15.5v-3.6M14.9 15.5v-2.4M9.5 15.5c.4 1.6 4.6 1.8 5.4 0" />
      </>
    );
  }
  const [, temperature, mode] = /^WASH_(\d+)(?:_(GENTLE|VERY_GENTLE))?$/.exec(code) ?? [];
  return (
    <>
      {tub}
      <Label>{temperature}</Label>
      <Bars count={mode === "VERY_GENTLE" ? 2 : mode === "GENTLE" ? 1 : 0} />
    </>
  );
}

function bleaching(code: string) {
  const triangle = <path {...STROKE} d="M12 3.5 21 19.5H3Z" />;
  if (code === "OXYGEN_ONLY") return <>{triangle}<path {...STROKE} d="M9.5 17.5 12.5 10M12.5 17.5 15.5 10" /></>;
  if (code === "DO_NOT_BLEACH") return <>{triangle}<Cross /></>;
  return triangle;
}

function drying(code: string) {
  const machine = (
    <>
      <rect {...STROKE} x="3.5" y="3.5" width="17" height="17" />
      <circle {...STROKE} cx="12" cy="12" r="6" />
    </>
  );
  if (code === "DO_NOT_TUMBLE_DRY") return <>{machine}<Cross /></>;
  return <>{machine}<Dots count={code === "TUMBLE_NORMAL" ? 2 : 1} y={12} /></>;
}

function ironing(code: string) {
  const iron = <path {...STROKE} d="M3 17.5h18l-1.6-7H10c-3.5 0-6 2.8-7 7ZM9 10.5V8h8.5" />;
  if (code === "DO_NOT_IRON") return <>{iron}<Cross /></>;
  const dots = code === "IRON_HIGH" ? 3 : code === "IRON_MEDIUM" ? 2 : 1;
  return <>{iron}<Dots count={dots} y={14.5} gap={2.8} /></>;
}

function professional(code: string) {
  const circle = <circle {...STROKE} cx="12" cy="11" r="7.5" />;
  if (code === "DO_NOT_DRY_CLEAN") return <>{circle}<Cross /></>;
  const letter = code === "WET_CLEAN" ? "W" : code.startsWith("DRY_CLEAN_F") ? "F" : "P";
  return (
    <>
      {circle}
      <Label y={13.8} size={8}>{letter}</Label>
      <Bars count={code.endsWith("_GENTLE") ? 1 : 0} />
    </>
  );
}

const DRAW: Record<CareGroup, (code: string) => ReactNode> = { washing, bleaching, drying, ironing, professional };

export function CareIcon({ group, code, className }: { group: CareGroup; code: string; className?: string }) {
  return (
    <svg viewBox="0 0 24 24" aria-hidden className={className ?? "size-7 shrink-0"}>
      {DRAW[group](code)}
    </svg>
  );
}
