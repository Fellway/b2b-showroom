"use client";

import { useEffect } from "react";

/** Ostrzeżenie przeglądarki przed opuszczeniem strony (zamknięcie karty, odświeżenie), gdy są niezapisane zmiany. */
export function useUnsavedWarning(active: boolean) {
  useEffect(() => {
    if (!active) return;
    const warn = (event: BeforeUnloadEvent) => event.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [active]);
}
