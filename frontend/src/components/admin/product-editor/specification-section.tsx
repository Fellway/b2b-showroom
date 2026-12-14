"use client";

import { Plus, X } from "lucide-react";
import { useEffect, useMemo, useRef, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { useFlash } from "@/components/admin/ui/flash";
import { Field, NumberInput, Select } from "@/components/admin/ui/field";
import { CareIcon } from "@/components/specs/care-icon";
import { adminApi } from "@/lib/admin/api";
import { useSizes } from "@/lib/admin/dictionaries";
import { errorMessage } from "@/lib/admin/errors";
import { useProductRefresh, type AdminProduct } from "@/lib/admin/product-editor";
import { careGroupLabel, careLabel, fiberLabel, garmentLabel, partLabel } from "@/lib/admin/spec-labels";
import {
  CARE_GROUP_ORDER,
  CARE_GROUPS,
  FIBERS,
  GARMENT_MEASUREMENTS,
  GARMENT_PARTS,
  type CareLabel,
  type Fiber,
  type GarmentMeasurement,
  type GarmentPart,
} from "@/lib/specs";
import { cn } from "@/lib/utils";
import { Section } from "./section";

type FiberRow = { fiber: Fiber | ""; percent: string };
type CompositionDraft = Partial<Record<GarmentPart, FiberRow[]>>;

const DEFAULT_COLUMNS: GarmentMeasurement[] = ["TOTAL_LENGTH", "BUST_WIDTH", "WAIST_WIDTH", "HIP_WIDTH"];

const cmText = (value: number) => String(value).replace(".", ",");
const parseCm = (text: string): number | null => {
  const normalized = text.trim().replace(",", ".");
  if (!/^\d{1,3}(\.\d)?$/.test(normalized)) return null;
  const value = Number(normalized);
  return value > 0 && value <= 500 ? value : null;
};

export const SPECIFICATION_FORM_ID = "specification-form";

/**
 * Specyfikacja modelu (D27): skład (włókna z udziałem % osobno dla materiału zasadniczego, podszewki, wstawek),
 * symbole konserwacji i wymiary gotowego wyrobu dla rozmiarów, w których model występuje. Zapis osobny od danych
 * modelu (`PUT /products/{id}/specification`).
 */
export function SpecificationSection({
  product,
  onDirtyChange,
  hideSave = false,
}: {
  product: AdminProduct;
  onDirtyChange?: (dirty: boolean) => void;
  /** kreator zapisuje z dolnego paska (`form={SPECIFICATION_FORM_ID}`) */
  hideSave?: boolean;
}) {
  const refresh = useProductRefresh(product.id);
  const flash = useFlash();
  const sizesQuery = useSizes();
  const spec = product.specification;

  const [composition, setComposition] = useState<CompositionDraft>(() => {
    const draft: CompositionDraft = {};
    spec.composition.forEach((part) => {
      draft[part.part] = part.fibers.map((f) => ({ fiber: f.fiber, percent: String(f.percent) }));
    });
    if (!draft.SHELL) draft.SHELL = [{ fiber: "", percent: "100" }];
    return draft;
  });
  const [care, setCare] = useState<CareLabel>(() => ({ ...spec.care }));
  const [columns, setColumns] = useState<GarmentMeasurement[]>(() => {
    const used = GARMENT_MEASUREMENTS.filter((m) => spec.measurements.some((row) => row.values[m] != null));
    return used.length > 0 ? used : DEFAULT_COLUMNS;
  });
  const [values, setValues] = useState<Record<string, Partial<Record<GarmentMeasurement, string>>>>(() =>
    Object.fromEntries(
      spec.measurements.map((row) => [
        row.sizeId,
        Object.fromEntries(Object.entries(row.values).map(([m, v]) => [m, cmText(v as number)])),
      ]),
    ),
  );
  const [dirty, setDirty] = useState(false);
  useEffect(() => onDirtyChange?.(dirty), [dirty, onDirtyChange]);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const errorMessageRef = useRef<HTMLParagraphElement>(null);

  // komunikat jest pod długim formularzem, a przycisk zapisu zawsze na ekranie
  useEffect(() => {
    if (error) errorMessageRef.current?.scrollIntoView({ block: "center" });
  }, [error]);

  /** Rozmiary, w których model występuje (warianty), w kolejności rozmiarówki. */
  const sizes = useMemo(() => {
    const order = new Map((sizesQuery.data ?? []).map((s, i) => [s.id, i]));
    const unique = new Map(product.variants.map((v) => [v.sizeId, v.size]));
    return [...unique.entries()]
      .map(([id, code]) => ({ id, code }))
      .sort((a, b) => (order.get(a.id) ?? 0) - (order.get(b.id) ?? 0) || a.code.localeCompare(b.code, "pl"));
  }, [product.variants, sizesQuery.data]);

  const touch = () => {
    setDirty(true);
    setError(null);
  };

  const updatePart = (part: GarmentPart, rows: FiberRow[] | undefined) => {
    setComposition((current) => ({ ...current, [part]: rows }));
    touch();
  };

  function validate(): string | null {
    for (const part of GARMENT_PARTS) {
      const rows = (composition[part] ?? []).filter((row) => row.fiber || row.percent.trim());
      // nowa część ma od razu wiersz „100%” bez włókna; dopóki nic nie wybrano, skład pozostaje niepodany
      if (rows.every((row) => !row.fiber)) continue;
      if (rows.some((row) => !row.fiber)) return `${partLabel(part)}: wybierz włókno w każdym wierszu.`;
      if (rows.some((row) => !/^\d{1,3}$/.test(row.percent.trim()) || Number(row.percent) < 1)) {
        return `${partLabel(part)}: udział to liczba całkowita od 1 do 100.`;
      }
      if (new Set(rows.map((row) => row.fiber)).size !== rows.length) return `${partLabel(part)}: każde włókno tylko raz.`;
      const sum = rows.reduce((total, row) => total + Number(row.percent), 0);
      if (sum !== 100) return `${partLabel(part)}: udziały sumują się do ${sum}%, a muszą do 100%.`;
    }
    for (const size of sizes) {
      for (const column of columns) {
        const text = values[size.id]?.[column]?.trim();
        if (text && parseCm(text) === null) {
          return `Rozmiar ${size.code}, ${garmentLabel(column).toLowerCase()}: podaj liczbę w cm, np. 98,5.`;
        }
      }
    }
    return null;
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    const problem = validate();
    if (problem) {
      setError(problem);
      return;
    }
    const payload = {
      version: product.version,
      composition: GARMENT_PARTS.flatMap((part) => {
        const rows = (composition[part] ?? []).filter((row) => row.fiber);
        return rows.length === 0 ? [] : [{ part, fibers: rows.map((row) => ({ fiber: row.fiber, percent: Number(row.percent) })) }];
      }),
      care: Object.fromEntries(CARE_GROUP_ORDER.map((group) => [group, care[group] || null])),
      measurements: sizes.flatMap((size) => {
        const row = Object.fromEntries(
          columns.flatMap((column) => {
            const value = parseCm(values[size.id]?.[column] ?? "");
            return value === null ? [] : [[column, value]];
          }),
        );
        return Object.keys(row).length === 0 ? [] : [{ sizeId: size.id, values: row }];
      }),
    };
    setPending(true);
    try {
      await adminApi.put(`/products/${product.id}/specification`, payload);
      setDirty(false);
      flash("Zapisano specyfikację");
      await refresh();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setPending(false);
    }
  }

  const usedParts = GARMENT_PARTS.filter((part) => composition[part] !== undefined);

  return (
    <Section
      id="specyfikacja"
      title="Specyfikacja"
      description="Skład, symbole prania i wymiary gotowego modelu. Kupcy widzą je na karcie produktu we wszystkich językach (tłumaczenia są automatyczne)."
      actions={
        !hideSave && (
          <Button type="submit" form={SPECIFICATION_FORM_ID} disabled={!dirty || pending}>
            {pending ? "Zapisywanie…" : "Zapisz specyfikację"}
          </Button>
        )
      }
    >
      <form id={SPECIFICATION_FORM_ID} onSubmit={save} noValidate className="grid grid-cols-1 gap-10">
        {/* skład */}
        <div>
          <h3 className="text-small font-medium">Skład</h3>
          <p className="mt-1 text-meta text-ink-3">
            Udziały w procentach, w każdej części razem 100%. Kolejność od największego udziału ustawi się sama.
          </p>
          <div className="mt-4 grid gap-6">
            {usedParts.map((part) => {
              const rows = composition[part] ?? [];
              const sum = rows.reduce((total, row) => total + (Number(row.percent) || 0), 0);
              return (
                <fieldset key={part} className="grid gap-2">
                  <legend className="mb-2 flex w-full items-center justify-between gap-4 text-small">
                    <span>{partLabel(part)}</span>
                    <span className={cn("tabular text-meta", sum === 100 ? "text-ink-3" : "text-danger")}>Razem {sum}%</span>
                  </legend>
                  {rows.map((row, index) => (
                    <div key={index} className="flex items-center gap-2">
                      <div className="min-w-0 flex-1">
                        <Select
                          aria-label={`${partLabel(part)}: włókno ${index + 1}`}
                          value={row.fiber}
                          onChange={(e) =>
                            updatePart(part, rows.map((r, i) => (i === index ? { ...r, fiber: e.target.value as Fiber } : r)))
                          }
                        >
                          <option value="">Wybierz włókno…</option>
                          {FIBERS.map((fiber) => (
                            <option key={fiber} value={fiber}>
                              {fiberLabel(fiber)}
                            </option>
                          ))}
                        </Select>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <NumberInput
                          aria-label={`${partLabel(part)}: udział ${index + 1} w %`}
                          inputMode="numeric"
                          className="w-20"
                          value={row.percent}
                          onChange={(e) =>
                            updatePart(part, rows.map((r, i) => (i === index ? { ...r, percent: e.target.value } : r)))
                          }
                        />
                        <span className="text-ink-3">%</span>
                      </div>
                      <Button
                        type="button"
                        variant="icon"
                        size="icon"
                        aria-label="Usuń włókno"
                        onClick={() => {
                          const next = rows.filter((_, i) => i !== index);
                          updatePart(part, next.length === 0 && part !== "SHELL" ? undefined : next);
                        }}
                      >
                        <X aria-hidden strokeWidth={1.5} />
                      </Button>
                    </div>
                  ))}
                  <div className="flex flex-wrap gap-4">
                    <button
                      type="button"
                      onClick={() => updatePart(part, [...rows, { fiber: "", percent: String(Math.max(0, 100 - sum)) }])}
                      className="inline-flex items-center gap-1.5 text-small text-ink-2 hover:text-foreground"
                    >
                      <Plus aria-hidden className="size-4" strokeWidth={1.5} />
                      Dodaj włókno
                    </button>
                    {part !== "SHELL" && (
                      <button
                        type="button"
                        onClick={() => updatePart(part, undefined)}
                        className="text-small text-ink-3 underline-offset-4 hover:text-foreground hover:underline"
                      >
                        Usuń część „{partLabel(part)}”
                      </button>
                    )}
                  </div>
                </fieldset>
              );
            })}
            <div className="flex flex-wrap gap-4">
              {GARMENT_PARTS.filter((part) => composition[part] === undefined).map((part) => (
                <button
                  key={part}
                  type="button"
                  onClick={() => updatePart(part, [{ fiber: "", percent: "100" }])}
                  className="inline-flex items-center gap-1.5 text-small text-ink-2 hover:text-foreground"
                >
                  <Plus aria-hidden className="size-4" strokeWidth={1.5} />
                  {partLabel(part)}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* symbole konserwacji */}
        <div className="border-t border-line pt-6">
          <h3 className="text-small font-medium">Pielęgnacja: symbole</h3>
          <p className="mt-1 text-meta text-ink-3">Jak na wszywce: po jednym symbolu z każdego rodzaju. Dodatkową uwagę wpiszesz w danych modelu.</p>
          <div className="mt-4 grid gap-4 md:grid-cols-2">
            {CARE_GROUP_ORDER.map((group) => {
              const current = care[group] ?? "";
              return (
                <div key={group} className="flex items-end gap-3">
                  <div className="flex size-10 items-center justify-center text-ink-2">
                    {current ? <CareIcon group={group} code={current} /> : <span className="size-7 border border-dashed border-line" />}
                  </div>
                  <Field label={careGroupLabel(group)} className="min-w-0 flex-1">
                    <Select
                      value={current}
                      onChange={(e) => {
                        setCare((c) => ({ ...c, [group]: e.target.value || null }));
                        touch();
                      }}
                    >
                      <option value="">nie podano</option>
                      {CARE_GROUPS[group].map((code) => (
                        <option key={code} value={code}>
                          {careLabel(group, code)}
                        </option>
                      ))}
                    </Select>
                  </Field>
                </div>
              );
            })}
          </div>
        </div>

        {/* wymiary */}
        <div className="border-t border-line pt-6">
          <h3 className="text-small font-medium">Wymiary gotowego modelu (cm)</h3>
          <p className="mt-1 text-meta text-ink-3">
            Mierzone na płasko. Wiersze to rozmiary, w których model występuje. Nowy rozmiar dodasz w kroku Kolory i rozmiary.
          </p>
          <fieldset className="mt-4">
            <legend className="sr-only">Wymiary w tabeli</legend>
            <div className="flex flex-wrap gap-2">
              {GARMENT_MEASUREMENTS.map((measurement) => {
                const active = columns.includes(measurement);
                return (
                  <button
                    key={measurement}
                    type="button"
                    aria-pressed={active}
                    onClick={() => {
                      setColumns((current) =>
                        active ? current.filter((m) => m !== measurement) : GARMENT_MEASUREMENTS.filter((m) => m === measurement || current.includes(m)),
                      );
                      touch();
                    }}
                    className={cn(
                      "h-8 border px-3 text-meta transition-colors",
                      active ? "border-foreground bg-foreground text-background" : "border-edge text-ink-2 hover:border-foreground",
                    )}
                  >
                    {garmentLabel(measurement)}
                  </button>
                );
              })}
            </div>
          </fieldset>
          {sizes.length === 0 ? (
            <p className="mt-4 text-small text-ink-3">Model nie ma jeszcze wariantów. Dodaj rozmiary, aby wpisać wymiary.</p>
          ) : columns.length === 0 ? (
            <p className="mt-4 text-small text-ink-3">Wybierz wymiary, które chcesz podać.</p>
          ) : (
            <div className="mt-4 overflow-x-auto">
              {/* na telefonie każdy rozmiar to osobna grupa pól z podpisami zamiast przewijanej tabeli */}
              <table className="w-full border-collapse text-small max-md:block">
                <thead className="max-md:hidden">
                  <tr className="text-left align-bottom text-meta text-ink-3">
                    <th scope="col" className="pb-2 pr-3 font-normal">Rozmiar</th>
                    {columns.map((column) => (
                      <th key={column} scope="col" className="px-1.5 pb-2 font-normal">
                        {garmentLabel(column)}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="max-md:block">
                  {sizes.map((size) => (
                    <tr key={size.id} className="border-t border-line max-md:grid max-md:grid-cols-2 max-md:gap-3 max-md:py-4">
                      <th scope="row" className="tabular py-1.5 pr-3 text-left font-normal max-md:col-span-2 max-md:p-0 max-md:font-medium">
                        <span className="md:hidden">Rozmiar </span>
                        {size.code}
                      </th>
                      {columns.map((column) => (
                        <td key={column} className="px-1.5 py-1.5 max-md:flex max-md:flex-col max-md:justify-end max-md:gap-1.5 max-md:p-0">
                          <span aria-hidden className="text-meta text-ink-3 md:hidden">
                            {garmentLabel(column)}
                          </span>
                          <NumberInput
                            aria-label={`Rozmiar ${size.code}: ${garmentLabel(column)} w cm`}
                            className="md:w-24"
                            value={values[size.id]?.[column] ?? ""}
                            onChange={(e) => {
                              const text = e.target.value;
                              setValues((current) => ({ ...current, [size.id]: { ...current[size.id], [column]: text } }));
                              touch();
                            }}
                          />
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {error && (
          <p ref={errorMessageRef} role="alert" className="text-small text-danger">
            {error}
          </p>
        )}
      </form>
    </Section>
  );
}
