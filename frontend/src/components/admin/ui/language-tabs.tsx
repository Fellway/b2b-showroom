"use client";

import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

export type LanguageTab<T extends string> = {
  code: T;
  label: string;
  /** Krótki stan obok nazwy, np. „· niezapisane” — kolor i treść decyduje wywołujący. */
  note?: ReactNode;
};

/** Zakładki języków treści (pl/en/cs/uk) w edytorach panelu — e-maile, dokumenty prawne. */
export function LanguageTabs<T extends string>({
  tabs,
  value,
  onChange,
  label = "Język",
}: {
  tabs: LanguageTab<T>[];
  value: T;
  onChange: (code: T) => void;
  label?: string;
}) {
  return (
    <div role="tablist" aria-label={label} className="flex flex-wrap gap-x-6 border-b border-line">
      {tabs.map((tab) => (
        <button
          key={tab.code}
          type="button"
          role="tab"
          aria-selected={value === tab.code}
          onClick={() => onChange(tab.code)}
          className={cn(
            "-mb-px border-b-2 py-2.5 text-small",
            value === tab.code ? "border-foreground font-medium" : "border-transparent text-ink-2 hover:text-foreground",
          )}
        >
          {tab.label}
          {tab.note}
        </button>
      ))}
    </div>
  );
}
