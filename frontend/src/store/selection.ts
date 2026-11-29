"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import type { Price } from "@/lib/types";

/** Maksymalna liczba pozycji (model × kolor) — zgodna z limitem backendu (LineSheet.MAX_SIZE_RUNS). */
export const MAX_LINES = 50;
/** Górna granica liczby paczek jednej rozmiarówki (CreateLineSheetCommand.MAX_PACKS). */
export const MAX_PACKS = 9999;

/**
 * Jedna pozycja zestawienia = pełna rozmiarówka modelu w kolorze × liczba paczek (D28). Pojedynczych rozmiarów
 * nie wybieramy — backend sam rozwija pozycję na wszystkie aktywne rozmiary koloru, każdy w ilości = liczba paczek.
 * `sizes` to migawka rozmiarówki z chwili dodania (do podglądu); PDF składa backend z aktualnego katalogu.
 *
 * Wybór działa także dla gościa (lookbook), dlatego pozycja nie przechowuje cen ani EAN — te zna tylko zalogowany
 * kupiec (D23) i są dociągane z API przy wyświetlaniu podsumowania.
 */
export type SelectionLine = {
  productId: string;
  colorId: string;
  slug: string;
  styleCode: string;
  name: string;
  colorName: string;
  colorHex: string | null;
  imageUrl: string | null;
  sizes: string[];
  packs: number;
};

export const lineKey = (line: Pick<SelectionLine, "productId" | "colorId">) => `${line.productId}:${line.colorId}`;

/** Liczba sztuk pozycji: każdy rozmiar rozmiarówki × liczba paczek. */
export const linePieces = (line: SelectionLine) => line.sizes.length * line.packs;

/** Rozmiarówka do wyświetlenia, np. „36–46”. */
export const sizeRange = (sizes: string[]) =>
  sizes.length > 1 ? `${sizes[0]}–${sizes[sizes.length - 1]}` : (sizes[0] ?? "");

type SelectionState = {
  lines: SelectionLine[];
  drawerOpen: boolean;
  /** Dodaje albo aktualizuje rozmiarówkę koloru (wybór na karcie produktu). */
  upsert: (line: SelectionLine) => void;
  setPacks: (productId: string, colorId: string, packs: number) => void;
  remove: (productId: string, colorId: string) => void;
  clear: () => void;
  setDrawerOpen: (open: boolean) => void;
};

const clampPacks = (packs: number) => Math.min(MAX_PACKS, Math.max(1, Math.floor(packs) || 1));

export const useSelection = create<SelectionState>()(
  persist(
    (set) => ({
      lines: [],
      drawerOpen: false,
      upsert: (incoming) =>
        set((state) => {
          const line = { ...incoming, packs: clampPacks(incoming.packs) };
          const index = state.lines.findIndex((l) => lineKey(l) === lineKey(line));
          if (index >= 0) {
            return { lines: state.lines.map((l, i) => (i === index ? line : l)) };
          }
          return state.lines.length >= MAX_LINES ? state : { lines: [...state.lines, line] };
        }),
      setPacks: (productId, colorId, packs) =>
        set((state) => ({
          lines: state.lines.map((l) =>
            l.productId === productId && l.colorId === colorId ? { ...l, packs: clampPacks(packs) } : l,
          ),
        })),
      remove: (productId, colorId) =>
        set((state) => ({
          lines: state.lines.filter((l) => !(l.productId === productId && l.colorId === colorId)),
        })),
      clear: () => set({ lines: [] }),
      setDrawerOpen: (drawerOpen) => set({ drawerOpen }),
    }),
    {
      name: "fs-line-sheet",
      version: 3,
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({ lines: state.lines }),
      // v1–v2: pozycja = pojedynczy rozmiar z opcjonalną ilością; od v3 (D28) — rozmiarówka koloru × paczki.
      // Stare rozmiary jednego koloru łączymy w jedną pozycję; liczba paczek = największa podana ilość (min. 1).
      migrate: (persisted, version) => {
        const stored = (persisted as { lines?: unknown[] } | undefined)?.lines ?? [];
        if (version >= 3) return { lines: stored as SelectionLine[] };
        const merged = new Map<string, SelectionLine & { order: number[] }>();
        for (const raw of stored as LegacyLine[]) {
          const key = lineKey(raw);
          const existing = merged.get(key);
          const quantity = raw.quantity ?? 1;
          if (existing) {
            existing.sizes.push(raw.size);
            existing.order.push(raw.sizeOrder);
            existing.packs = Math.max(existing.packs, quantity);
          } else {
            merged.set(key, {
              productId: raw.productId,
              colorId: raw.colorId,
              slug: raw.slug,
              styleCode: raw.styleCode,
              name: raw.name,
              colorName: raw.colorName,
              colorHex: raw.colorHex,
              imageUrl: raw.imageUrl,
              sizes: [raw.size],
              order: [raw.sizeOrder],
              packs: quantity,
            });
          }
        }
        const lines: SelectionLine[] = [...merged.values()].slice(0, MAX_LINES).map(({ order, sizes, ...line }) => ({
          ...line,
          packs: clampPacks(line.packs),
          sizes: sizes.map((size, i) => ({ size, at: order[i] })).sort((a, b) => a.at - b.at).map((s) => s.size),
        }));
        return { lines };
      },
    },
  ),
);

type LegacyLine = {
  productId: string;
  colorId: string;
  slug: string;
  styleCode: string;
  name: string;
  colorName: string;
  colorHex: string | null;
  imageUrl: string | null;
  size: string;
  sizeOrder: number;
  quantity: number | null;
};

/**
 * Podsumowanie wyboru. Wartość hurtowa jest liczona tylko, gdy znamy ceny (zalogowany kupiec) — `prices` po `productId`.
 */
export function summarize(lines: SelectionLine[], prices?: Map<string, Price>) {
  const priced = prices ? lines.filter((l) => prices.has(l.productId)) : [];
  return {
    lines: lines.length,
    packs: lines.reduce((sum, l) => sum + l.packs, 0),
    units: lines.reduce((sum, l) => sum + linePieces(l), 0),
    value: priced.reduce((sum, l) => sum + linePieces(l) * (prices?.get(l.productId)?.wholesale ?? 0), 0),
    hasValue: priced.length > 0,
    currency: (priced[0] && prices?.get(priced[0].productId)?.currency) ?? "PLN",
  };
}
