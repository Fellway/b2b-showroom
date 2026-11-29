"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter, useSearchParams } from "next/navigation";
import { useMemo, useState } from "react";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/admin/ui/confirm-dialog";
import { useFlash } from "@/components/admin/ui/flash";
import { NumberInput } from "@/components/admin/ui/field";
import { PageBody, PageHeader } from "@/components/admin/ui/page-header";
import { ErrorState, LoadingRows } from "@/components/admin/ui/states";
import { Table, Td, Th, Tr } from "@/components/admin/ui/table";
import { categoryName, useCategories, useSizes, type AdminCategory, type AdminSize } from "@/lib/admin/dictionaries";
import { bodyLabel } from "@/lib/admin/spec-labels";
import {
  deleteSizeChart,
  effectiveChart,
  parseRange,
  rangeText,
  saveSizeChart,
  sizeChartError,
  sizeChartsKey,
  useSizeCharts,
  type AdminSizeChart,
} from "@/lib/admin/size-charts";
import { BODY_MEASUREMENTS, type BodyMeasurement } from "@/lib/specs";
import { cn } from "@/lib/utils";

const DEFAULT_COLUMNS: BodyMeasurement[] = ["BUST", "WAIST", "HIPS"];

/**
 * Tabele rozmiarów marki (D27): wymiary ciała, dla których przeznaczony jest rozmiar. Jedna tabela na kategorię;
 * podkategoria bez własnej tabeli pokazuje tabelę kategorii nadrzędnej. Edycja w adresie (`?category=<id>`).
 */
export function SizeChartsView() {
  const router = useRouter();
  const editing = useSearchParams().get("category");
  const categories = useCategories();
  const sizes = useSizes();
  const charts = useSizeCharts();

  const pending = categories.isPending || sizes.isPending || charts.isPending;
  const error = categories.error ?? sizes.error ?? charts.error;

  if (editing && categories.data && sizes.data && charts.data) {
    const category = categories.data.find((c) => c.id === editing);
    if (category) {
      return (
        <ChartEditor
          key={`${editing}-${charts.data.find((c) => c.categoryId === editing)?.version ?? "new"}`}
          category={category}
          chart={charts.data.find((c) => c.categoryId === editing) ?? null}
          sizes={[...sizes.data].sort((a, b) => a.sortOrder - b.sortOrder || a.code.localeCompare(b.code, "pl"))}
          onClose={() => router.push("/admin/size-charts")}
        />
      );
    }
  }

  return (
    <>
      <PageHeader title="Tabele rozmiarów" />
      <PageBody>
        <p className="mb-6 max-w-[72ch] text-ink-2">
          Wymiary ciała, dla których przeznaczony jest każdy rozmiar — kupcy widzą tabelę na karcie produktu. Podkategoria
          bez własnej tabeli korzysta z tabeli kategorii nadrzędnej. Wymiary konkretnego modelu wpisujesz w jego edytorze
          (krok Specyfikacja).
        </p>
        {pending ? (
          <LoadingRows rows={4} />
        ) : error ? (
          <ErrorState message={sizeChartError(error)} onRetry={() => void Promise.all([categories.refetch(), sizes.refetch(), charts.refetch()])} />
        ) : (
          <Table>
            <thead>
              <tr>
                <Th>Kategoria</Th>
                <Th>Tabela</Th>
                <Th>Wymiary</Th>
                <Th>
                  <span className="sr-only">Akcje</span>
                </Th>
              </tr>
            </thead>
            <tbody>
              {orderedTree(categories.data!).map(({ category, depth }) => {
                const effective = effectiveChart(category.id, categories.data!, charts.data!);
                const open = () => router.push(`/admin/size-charts?category=${category.id}`);
                return (
                  <Tr key={category.id} interactive onClick={open}>
                    <Td>
                      <span style={{ paddingLeft: `${depth * 1.25}rem` }} className="font-medium">
                        {categoryName(category)}
                      </span>
                    </Td>
                    <Td className="text-ink-2">
                      {!effective
                        ? <span className="text-ink-3">brak</span>
                        : effective.inherited
                          ? `z kategorii: ${categoryName(categories.data!.find((c) => c.id === effective.fromCategoryId))}`
                          : "własna"}
                    </Td>
                    <Td className="text-ink-2">{effective ? effective.chart.columns.map(bodyLabel).join(", ") : "—"}</Td>
                    <Td className="text-right">
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          open();
                        }}
                        className="text-small text-ink-2 underline-offset-4 hover:text-foreground hover:underline"
                      >
                        {effective && !effective.inherited ? "Edytuj" : "Utwórz tabelę"}
                      </button>
                    </Td>
                  </Tr>
                );
              })}
            </tbody>
          </Table>
        )}
      </PageBody>
    </>
  );
}

function orderedTree(categories: AdminCategory[]) {
  const sorted = [...categories].sort((a, b) => a.sortOrder - b.sortOrder || a.slug.localeCompare(b.slug));
  const result: { category: AdminCategory; depth: number }[] = [];
  const visit = (parentId: string | null, depth: number) => {
    sorted.filter((c) => c.parentId === parentId).forEach((category) => {
      result.push({ category, depth });
      if (depth < 8) visit(category.id, depth + 1);
    });
  };
  visit(null, 0);
  return result;
}

function ChartEditor({
  category,
  chart,
  sizes,
  onClose,
}: {
  category: AdminCategory;
  chart: AdminSizeChart | null;
  sizes: AdminSize[];
  onClose: () => void;
}) {
  const client = useQueryClient();
  const flash = useFlash();
  const [columns, setColumns] = useState<BodyMeasurement[]>(chart?.columns ?? DEFAULT_COLUMNS);
  const [cells, setCells] = useState<Record<string, Partial<Record<BodyMeasurement, string>>>>(() =>
    Object.fromEntries(
      (chart?.rows ?? []).map((row) => [
        row.sizeId,
        Object.fromEntries(Object.entries(row.values).map(([m, range]) => [m, rangeText(range)])),
      ]),
    ),
  );
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);

  const invalid = useMemo(() => {
    const found = new Set<string>();
    Object.entries(cells).forEach(([sizeId, row]) =>
      Object.entries(row).forEach(([m, text]) => {
        if (columns.includes(m as BodyMeasurement) && parseRange(text ?? "") === null) found.add(`${sizeId}:${m}`);
      }),
    );
    return found;
  }, [cells, columns]);

  async function save() {
    if (columns.length === 0) {
      setError("Wybierz co najmniej jeden wymiar.");
      return;
    }
    if (invalid.size > 0) {
      setError("Popraw zaznaczone pola: wpisz liczbę (np. 88) albo zakres (np. 84–88), w cm.");
      return;
    }
    const rows = sizes.flatMap((size) => {
      const values = Object.fromEntries(
        columns.flatMap((m) => {
          const range = parseRange(cells[size.id]?.[m] ?? "");
          return range ? [[m, range]] : [];
        }),
      );
      return Object.keys(values).length === 0 ? [] : [{ sizeId: size.id, values }];
    });
    if (rows.length === 0) {
      setError("Wpisz wartości dla co najmniej jednego rozmiaru.");
      return;
    }
    setPending(true);
    setError(null);
    try {
      await saveSizeChart(category.id, { version: chart?.version ?? null, columns, rows });
      await client.invalidateQueries({ queryKey: sizeChartsKey });
      flash(`Zapisano tabelę rozmiarów: ${categoryName(category)}`);
      onClose();
    } catch (e) {
      setError(sizeChartError(e));
    } finally {
      setPending(false);
    }
  }

  async function remove() {
    setPending(true);
    try {
      await deleteSizeChart(category.id);
      await client.invalidateQueries({ queryKey: sizeChartsKey });
      flash("Usunięto tabelę rozmiarów");
      onClose();
    } catch (e) {
      setError(sizeChartError(e));
      setConfirmDelete(false);
    } finally {
      setPending(false);
    }
  }

  return (
    <>
      <PageHeader
        title={`Tabela rozmiarów — ${categoryName(category)}`}
        back={{ href: "/admin/size-charts", label: "Tabele rozmiarów" }}
        actions={
          <>
            <Button variant="text" onClick={onClose}>
              Anuluj
            </Button>
            <Button onClick={() => void save()} disabled={pending}>
              {pending ? "Zapisywanie…" : "Zapisz tabelę"}
            </Button>
          </>
        }
      />
      <PageBody>
        <p className="mb-6 max-w-[72ch] text-ink-2">
          Wpisz wymiary ciała w cm: liczbę (np. 88) albo zakres (np. 84–88). Puste pola i rozmiary bez wartości nie pojawią
          się w katalogu.
        </p>
        <fieldset>
          <legend className="mb-2 text-meta text-ink-3">Wymiary w tabeli</legend>
          <div className="flex flex-wrap gap-2">
            {BODY_MEASUREMENTS.map((measurement) => {
              const active = columns.includes(measurement);
              return (
                <button
                  key={measurement}
                  type="button"
                  aria-pressed={active}
                  onClick={() =>
                    setColumns((current) =>
                      active ? current.filter((m) => m !== measurement) : BODY_MEASUREMENTS.filter((m) => m === measurement || current.includes(m)),
                    )
                  }
                  className={cn(
                    "h-8 border px-3 text-meta transition-colors",
                    active ? "border-foreground bg-foreground text-background" : "border-edge text-ink-2 hover:border-foreground",
                  )}
                >
                  {bodyLabel(measurement)}
                </button>
              );
            })}
          </div>
        </fieldset>

        {columns.length > 0 && (
          <div className="mt-6 overflow-x-auto">
            <table className="border-collapse text-small">
              <thead>
                <tr className="text-left align-bottom text-meta text-ink-3">
                  <th scope="col" className="pb-2 pr-4 font-normal">Rozmiar</th>
                  {columns.map((m) => (
                    <th key={m} scope="col" className="px-1.5 pb-2 font-normal">
                      {bodyLabel(m)}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {sizes.map((size) => (
                  <tr key={size.id} className="border-t border-line">
                    <th scope="row" className="tabular py-1.5 pr-4 text-left font-normal">
                      {size.code}
                    </th>
                    {columns.map((m) => (
                      <td key={m} className="px-1.5 py-1.5">
                        <NumberInput
                          aria-label={`Rozmiar ${size.code}: ${bodyLabel(m)} w cm`}
                          aria-invalid={invalid.has(`${size.id}:${m}`) || undefined}
                          inputMode="text"
                          placeholder="84–88"
                          className="w-28"
                          value={cells[size.id]?.[m] ?? ""}
                          onChange={(e) => {
                            const text = e.target.value;
                            setCells((current) => ({ ...current, [size.id]: { ...current[size.id], [m]: text } }));
                            setError(null);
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

        {error && (
          <p role="alert" className="mt-6 text-small text-danger">
            {error}
          </p>
        )}
        {chart && (
          <div className="mt-10 border-t border-line pt-5">
            <Button variant="danger" onClick={() => setConfirmDelete(true)}>
              Usuń tabelę
            </Button>
          </div>
        )}
      </PageBody>
      <ConfirmDialog
        open={confirmDelete}
        onOpenChange={setConfirmDelete}
        title="Usunąć tabelę rozmiarów?"
        confirmLabel="Usuń tabelę"
        pending={pending}
        onConfirm={() => void remove()}
      >
        Kategoria „{categoryName(category)}” i jej podkategorie bez własnej tabeli przestaną pokazywać tabelę rozmiarów
        (chyba że ma ją kategoria nadrzędna).
      </ConfirmDialog>
    </>
  );
}
