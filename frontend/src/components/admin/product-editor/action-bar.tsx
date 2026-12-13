import type { ReactNode } from "react";

/** Przyklejony dolny pasek edytora i kreatora: komunikat po lewej, akcje po prawej. Na telefonie stoi nad dolnym menu panelu. */
export function ActionBar({ message, error = false, children }: { message: string; error?: boolean; children: ReactNode }) {
  return (
    <div className="sticky bottom-[calc(3.5rem+env(safe-area-inset-bottom))] z-20 border-t border-line bg-background animate-in slide-in-from-bottom-2 fade-in-0 duration-300 lg:bottom-0">
      <div className="flex max-w-[1400px] flex-wrap items-center gap-x-4 gap-y-2 px-5 py-3 md:px-8 lg:pl-[calc(2rem+180px+3rem)]">
        <p
          role={error ? "alert" : "status"}
          className={error ? "basis-full sm:flex-1 sm:basis-0 text-small text-danger" : "basis-full sm:flex-1 sm:basis-0 text-small text-ink-2"}
        >
          {message}
        </p>
        <div className="ml-auto flex items-center gap-3">{children}</div>
      </div>
    </div>
  );
}
