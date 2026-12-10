"use client";

import { useLocale, useTranslations } from "next-intl";
import type { ProductDetail } from "@/lib/types";
import { CARE_GROUP_ORDER, CARE_GROUPS, formatCm, formatRange, type CareLabel, type CompositionPart } from "@/lib/specs";
import { CareIcon } from "./care-icon";

/** Skład (D27): „Materiał zasadniczy: 95% wiskoza, 5% elastan” — nazwy włókien w języku strony. */
export function CompositionList({ parts }: { parts: CompositionPart[] }) {
  const t = useTranslations("specs");
  const locale = useLocale();
  const percent = new Intl.NumberFormat(locale, { style: "percent" });
  const single = parts.length === 1 && parts[0].part === "SHELL";
  return (
    <dl className="grid gap-1.5 text-ink-2">
      {parts.map((part) => (
        <div key={part.part} className={single ? undefined : "grid gap-0.5 sm:grid-cols-[10rem_1fr] sm:gap-3"}>
          {!single && <dt className="text-ink-3">{t(`part.${part.part}`)}</dt>}
          <dd>
            {part.fibers.map((share) => `${percent.format(share.percent / 100)} ${t(`fiber.${share.fiber}`)}`).join(", ")}
          </dd>
        </div>
      ))}
    </dl>
  );
}

/** Symbole konserwacji z opisem; dodatkowa uwaga marki pod spodem. */
export function CareList({ care, note }: { care: CareLabel; note: string | null }) {
  const t = useTranslations("specs.careSymbol");
  const symbols = CARE_GROUP_ORDER.flatMap((group) => {
    const code = care[group];
    return code && (CARE_GROUPS[group] as readonly string[]).includes(code) ? [{ group, code }] : [];
  });
  return (
    <div className="grid gap-3 text-ink-2">
      {symbols.length > 0 && (
        <ul className="grid gap-2.5">
          {symbols.map(({ group, code }) => (
            <li key={group} className="flex items-center gap-3">
              <CareIcon group={group} code={code} />
              <span>{t(`${group}.${code}`)}</span>
            </li>
          ))}
        </ul>
      )}
      {note && <p className="whitespace-pre-line">{note}</p>}
    </div>
  );
}

const cell = "px-3 py-1.5 first:pl-0 last:pr-0";

/** Wymiary gotowego modelu (cm), wiersz na rozmiar. */
export function MeasurementsTable({ table }: { table: NonNullable<ProductDetail["measurements"]> }) {
  const t = useTranslations("specs");
  const locale = useLocale();
  return (
    <div className="grid gap-3">
      <div className="-mx-1 overflow-x-auto px-1">
        <table className="tabular w-full text-small">
          <thead>
            <tr className="text-left align-bottom text-meta text-ink-3">
              <th className={`${cell} pb-2 font-normal`}>{t("size")}</th>
              {table.columns.map((column) => (
                <th key={column} className={`${cell} pb-2 text-right font-normal`}>
                  {t(`garment.${column}`)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {table.rows.map((row) => (
              <tr key={row.sizeCode} className="border-t border-line">
                <td className={cell}>{row.sizeCode}</td>
                {table.columns.map((column) => {
                  const value = row.values[column];
                  return (
                    <td key={column} className={`${cell} text-right text-ink-2`}>
                      {value == null ? "-" : formatCm(value, locale)}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className="text-meta text-ink-3">{t("measurementsHint")}</p>
    </div>
  );
}

/** Tabela rozmiarów marki: wymiary ciała (cm) dla rozmiarów. */
export function SizeChartTable({ chart }: { chart: NonNullable<ProductDetail["sizeChart"]> }) {
  const t = useTranslations("specs");
  const locale = useLocale();
  return (
    <div className="grid gap-3">
      <div className="-mx-1 overflow-x-auto px-1">
        <table className="tabular w-full text-small">
          <thead>
            <tr className="text-left align-bottom text-meta text-ink-3">
              <th className={`${cell} pb-2 font-normal`}>{t("size")}</th>
              {chart.columns.map((column) => (
                <th key={column} className={`${cell} pb-2 text-right font-normal`}>
                  {t(`body.${column}`)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {chart.rows.map((row) => (
              <tr key={row.sizeCode} className="border-t border-line">
                <td className={cell}>{row.sizeCode}</td>
                {chart.columns.map((column) => {
                  const range = row.values[column];
                  return (
                    <td key={column} className={`${cell} whitespace-nowrap text-right text-ink-2`}>
                      {range ? formatRange(range, locale) : "-"}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className="text-meta text-ink-3">{t("sizeChartHint", { category: chart.categoryName })}</p>
    </div>
  );
}
