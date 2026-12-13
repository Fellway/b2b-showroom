"use client";

import { useState } from "react";
import { Field, TextInput } from "@/components/admin/ui/field";
import { Button } from "@/components/ui/button";
import { KEYWORDS_MAX, useProductCopy, useProductCopyAvailable } from "@/lib/admin/product-copy";
import type { ProductDraft } from "@/lib/admin/product-editor";

type Props = {
  draft: ProductDraft;
  onChange: (update: (draft: ProductDraft) => ProductDraft) => void;
};

const NAME_REQUIRED = "Najpierw wpisz nazwę po polsku.";

/** Opis ze słów kluczowych od razu w 4 językach (D39). Bez klucza API na serwerze nic nie renderuje. */
export function DescriptionAssistant({ draft, onChange }: Props) {
  const available = useProductCopyAvailable();
  const copy = useProductCopy(draft, onChange);
  const [keywords, setKeywords] = useState("");
  const [inputError, setInputError] = useState<string | null>(null);

  if (!available) return null;

  function submit() {
    if (copy.pending) return;
    const problem = !draft.translations.pl.name.trim()
      ? NAME_REQUIRED
      : !keywords.trim()
        ? "Wpisz kilka słów o modelu."
        : null;
    setInputError(problem);
    if (!problem) void copy.describe(keywords);
  }

  return (
    <div className="flex flex-col gap-2 md:col-span-2">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start">
        <Field
          label="Słowa kluczowe do opisu"
          requirement="optional"
          error={inputError}
          hint="AI napisze opis po polsku i przetłumaczy go razem z nazwą. Zastąpi obecne teksty, a Ty sprawdzisz je przed zapisaniem."
          className="min-w-0 flex-1"
        >
          <TextInput
            value={keywords}
            maxLength={KEYWORDS_MAX}
            placeholder="np. kopertowa, wiskoza, wiązanie w talii, na wesele"
            onChange={(e) => setKeywords(e.target.value)}
            onKeyDown={(e) => {
              if (e.key !== "Enter") return;
              e.preventDefault(); // Enter w tym polu nie zapisuje modelu
              submit();
            }}
          />
        </Field>
        <Button type="button" variant="secondary" className="sm:mt-[1.625rem] sm:min-w-36" disabled={copy.pending} onClick={submit}>
          {copy.pending ? "Pisanie…" : "Wygeneruj opis"}
        </Button>
      </div>
      <CopyStatus copy={copy} doneText="Wstawiono opis i tłumaczenia. Sprawdź je i zapisz zmiany." />
    </div>
  );
}

/** Tłumaczenie polskich tekstów na pozostałe języki jednym przyciskiem (D39). */
export function TranslationAssistant({ draft, onChange }: Props) {
  const available = useProductCopyAvailable();
  const copy = useProductCopy(draft, onChange);
  const [inputError, setInputError] = useState<string | null>(null);

  if (!available) return null;

  function submit() {
    const problem = draft.translations.pl.name.trim() ? null : NAME_REQUIRED;
    setInputError(problem);
    if (!problem) void copy.translate();
  }

  return (
    <div className="mb-6 flex flex-wrap items-center gap-x-4 gap-y-2">
      <Button type="button" variant="secondary" disabled={copy.pending} onClick={submit}>
        {copy.pending ? "Tłumaczenie…" : "Przetłumacz z polskiego"}
      </Button>
      {inputError ? (
        <p role="alert" className="text-meta text-danger">
          {inputError}
        </p>
      ) : (
        <CopyStatus
          copy={copy}
          idleText="AI uzupełni wszystkie 3 języki i zastąpi obecne tłumaczenia."
          doneText="Wstawiono tłumaczenia. Sprawdź je i zapisz zmiany."
        />
      )}
    </div>
  );
}

function CopyStatus({
  copy,
  idleText,
  doneText,
}: {
  copy: ReturnType<typeof useProductCopy>;
  idleText?: string;
  doneText: string;
}) {
  if (copy.error) {
    return (
      <p role="alert" className="text-meta text-danger">
        {copy.error}
      </p>
    );
  }
  const text = copy.pending ? "To potrwa kilkanaście sekund." : copy.done ? doneText : idleText;
  return (
    <div className="flex flex-wrap items-center gap-x-3">
      <p role="status" className="text-meta text-ink-3">
        {text}
      </p>
      {copy.done && (
        <button type="button" onClick={copy.undo} className="text-meta text-ink-2 underline underline-offset-4 hover:text-foreground">
          Cofnij
        </button>
      )}
    </div>
  );
}
