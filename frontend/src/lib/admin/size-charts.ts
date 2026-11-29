"use client";

import { useQuery } from "@tanstack/react-query";
import type { BodyMeasurement, Range } from "@/lib/specs";
import { adminApi, ApiError } from "./api";
import type { AdminCategory } from "./dictionaries";
import { errorMessage } from "./errors";

/** Tabele rozmiarów marki (D27) — `/api/v1/admin/size-charts`, jedna na kategorię. */
export type AdminSizeChart = {
  id: string;
  categoryId: string;
  columns: BodyMeasurement[];
  rows: { sizeId: string; values: Partial<Record<BodyMeasurement, Range>> }[];
  version: number;
};

export const sizeChartsKey = ["admin", "size-charts"] as const;

export const useSizeCharts = () =>
  useQuery({ queryKey: sizeChartsKey, queryFn: () => adminApi.get<AdminSizeChart[]>("/size-charts") });

export const saveSizeChart = (categoryId: string, body: Record<string, unknown>) =>
  adminApi.put<AdminSizeChart>(`/size-charts/${categoryId}`, body);

export const deleteSizeChart = (categoryId: string) => adminApi.delete(`/size-charts/${categoryId}`);

/** Komórka jako tekst: „84–88” albo „84”. */
export const rangeText = (range: Range | undefined) =>
  range ? (range.max == null ? fmt(range.min) : `${fmt(range.min)}–${fmt(range.max)}`) : "";

const fmt = (value: number) => String(value).replace(".", ",");

/** „84-88”, „84–88”, „84 – 88” albo „84”; `undefined` = pusta komórka, `null` = niepoprawny wpis. */
export function parseRange(text: string): Range | null | undefined {
  const trimmed = text.trim();
  if (!trimmed) return undefined;
  const match = /^(\d{1,3}(?:[.,]\d)?)\s*(?:[-–—]\s*(\d{1,3}(?:[.,]\d)?))?$/.exec(trimmed);
  if (!match) return null;
  const min = Number(match[1].replace(",", "."));
  const max = match[2] ? Number(match[2].replace(",", ".")) : null;
  if (min <= 0 || min > 500 || (max !== null && (max < min || max > 500))) return null;
  return { min, max: max === min ? null : max };
}

/** Która tabela obowiązuje kategorię: własna albo najbliższego przodka. */
export function effectiveChart(categoryId: string, categories: AdminCategory[], charts: AdminSizeChart[]) {
  const byCategory = new Map(charts.map((chart) => [chart.categoryId, chart]));
  const parents = new Map(categories.map((category) => [category.id, category.parentId]));
  let current: string | null | undefined = categoryId;
  for (let depth = 0; current && depth < 64; depth++) {
    const chart = byCategory.get(current);
    if (chart) return { chart, inherited: current !== categoryId, fromCategoryId: current };
    current = parents.get(current);
  }
  return null;
}

const MESSAGES: Record<string, string> = {
  "catalog.size-chart.columns": "Wybierz co najmniej jeden wymiar.",
  "catalog.size-chart.rows": "Wpisz wartości dla co najmniej jednego rozmiaru.",
  "catalog.size-chart.range": "Zakres: wartość „do” nie może być mniejsza niż „od”.",
  "catalog.size-chart.value": "Wymiar musi być większy od 0 i nie większy niż 500 cm.",
  "catalog.size-chart.exists": "Ta kategoria ma już tabelę — odśwież stronę.",
  "data.concurrent-modification": "Ktoś inny zmienił tę tabelę — odśwież stronę.",
};

export function sizeChartError(error: unknown) {
  return error instanceof ApiError && error.code && MESSAGES[error.code] ? MESSAGES[error.code] : errorMessage(error);
}
