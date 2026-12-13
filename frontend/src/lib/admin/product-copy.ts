"use client";

import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { adminApi } from "./api";
import { LANGUAGES, type Language } from "./dictionaries";
import { errorMessage } from "./errors";
import type { ProductDraft, TranslationDraft } from "./product-editor";

/**
 * Propozycje opisów i tłumaczeń od AI (D39), `/api/v1/admin/product-copy`. Backend niczego nie zapisuje:
 * teksty trafiają do formularza, a zapisuje je człowiek.
 */

type Texts = { name: string | null; description: string | null; careInstructions: string | null };
type DraftResponse = { translations: Partial<Record<Language, Texts>> };
type Patch = Partial<Record<Language, Partial<TranslationDraft>>>;
type Translations = ProductDraft["translations"];

/** Limit jak w `DescribeCommand` na backendzie. */
export const KEYWORDS_MAX = 500;

const FIELDS: (keyof TranslationDraft)[] = ["name", "description", "careInstructions"];

/** `false` także podczas ładowania i przy błędzie: bez klucza API przyciski się nie pokazują. */
export function useProductCopyAvailable(): boolean {
  const { data } = useQuery({
    queryKey: ["admin", "product-copy"],
    queryFn: () => adminApi.get<{ available: boolean }>("/product-copy"),
    staleTime: Infinity,
  });
  return data?.available ?? false;
}

type Change = { before: Translations; patch: Patch };

/** Jedno zapytanie do AI naraz, wstawienie wyniku do formularza i cofnięcie go. */
export function useProductCopy(draft: ProductDraft, onChange: (update: (draft: ProductDraft) => ProductDraft) => void) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [change, setChange] = useState<Change | null>(null);
  // odpowiedź przychodzi po kilkunastu sekundach, w tym czasie formularz mógł się zmienić
  const latest = useRef(draft);
  useEffect(() => {
    latest.current = draft;
  }, [draft]);

  async function run(request: () => Promise<DraftResponse>) {
    setPending(true);
    setError(null);
    setChange(null);
    try {
      const patch = toPatch(await request());
      setChange({ before: latest.current.translations, patch });
      onChange((d) => ({ ...d, translations: applyPatch(d.translations, patch) }));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setPending(false);
    }
  }

  const { name, description, careInstructions } = draft.translations.pl;
  return {
    pending,
    error,
    done: change !== null,
    describe: (keywords: string) =>
      run(() =>
        adminApi.post<DraftResponse>("/product-copy/describe", {
          name: name.trim(),
          categoryId: draft.categoryId || null,
          keywords: keywords.trim(),
          careInstructions,
        }),
      ),
    translate: () =>
      run(() => adminApi.post<DraftResponse>("/product-copy/translate", { name: name.trim(), description, careInstructions })),
    undo: () => {
      if (!change) return;
      onChange((d) => ({ ...d, translations: revertPatch(d.translations, change) }));
      setChange(null);
    },
  };
}

/** Z polskiego tylko opis: nazwę i uwagę o pielęgnacji wpisał człowiek. Brak tekstu nie kasuje istniejącego. */
function toPatch({ translations }: DraftResponse): Patch {
  const patch: Patch = {};
  for (const language of LANGUAGES) {
    const texts = translations[language];
    if (!texts) continue;
    const fields = language === "pl" ? (["description"] as const) : FIELDS;
    patch[language] = Object.fromEntries(fields.filter((f) => texts[f]).map((f) => [f, texts[f]]));
  }
  return patch;
}

function applyPatch(current: Translations, patch: Patch): Translations {
  return Object.fromEntries(LANGUAGES.map((l) => [l, { ...current[l], ...patch[l] }])) as Translations;
}

/** Przywraca tylko pola, których nikt nie poprawił po wstawieniu. */
function revertPatch(current: Translations, { before, patch }: Change): Translations {
  return Object.fromEntries(
    LANGUAGES.map((l) => {
      const untouched = FIELDS.filter((f) => patch[l]?.[f] !== undefined && current[l][f] === patch[l][f]);
      return [l, { ...current[l], ...Object.fromEntries(untouched.map((f) => [f, before[l][f]])) }];
    }),
  ) as Translations;
}
