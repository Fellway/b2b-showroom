"use client";

import { useSyncExternalStore } from "react";

/**
 * Motyw interfejsu (D41). Bez własnego wyboru obowiązuje ustawienie urządzenia. Wybór zapisujemy tylko wtedy,
 * gdy różni się od urządzenia, więc powrót do jego motywu wraca też do podążania za nim.
 * Paleta: `globals.css` (`[data-theme="dark"]`); kolory paska przeglądarki muszą odpowiadać `--background`.
 */
export type Theme = "light" | "dark";

const KEY = "fs-theme";
const DARK_QUERY = "(prefers-color-scheme: dark)";
const BROWSER_BAR = { light: "#ffffff", dark: "#111110" } as const;

const listeners = new Set<() => void>();

const systemTheme = (): Theme => (matchMedia(DARK_QUERY).matches ? "dark" : "light");

function storedTheme(): Theme | null {
  try {
    const value = localStorage.getItem(KEY);
    return value === "light" || value === "dark" ? value : null;
  } catch {
    return null;
  }
}

function apply(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.querySelectorAll('meta[name="theme-color"]').forEach((meta) => meta.setAttribute("content", BROWSER_BAR[theme]));
  listeners.forEach((listener) => listener());
}

/** Ustawia motyw przed pierwszym malowaniem strony; odpowiednik `refresh` wykonywany, zanim wczyta się React. */
export const THEME_SCRIPT = `(function(){var t=null;try{t=localStorage.getItem("${KEY}")}catch(e){}if(t!=="light"&&t!=="dark")t=matchMedia("${DARK_QUERY}").matches?"dark":"light";document.documentElement.dataset.theme=t})()`;

export const theme = {
  refresh: () => apply(storedTheme() ?? systemTheme()),
  toggle() {
    const next: Theme = document.documentElement.dataset.theme === "dark" ? "light" : "dark";
    try {
      if (next === systemTheme()) localStorage.removeItem(KEY);
      else localStorage.setItem(KEY, next);
    } catch {
      // przeglądarka bez dostępu do pamięci: motyw obowiązuje do końca wizyty
    }
    apply(next);
  },
  /** Zmiana ustawienia urządzenia albo wybór w innej karcie. */
  watch() {
    const system = matchMedia(DARK_QUERY);
    const onStorage = (event: StorageEvent) => {
      if (event.key === KEY || event.key === null) theme.refresh();
    };
    system.addEventListener("change", theme.refresh);
    addEventListener("storage", onStorage);
    return () => {
      system.removeEventListener("change", theme.refresh);
      removeEventListener("storage", onStorage);
    };
  },
};

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useTheme(): Theme {
  return useSyncExternalStore<Theme>(
    subscribe,
    () => (document.documentElement.dataset.theme === "dark" ? "dark" : "light"),
    () => "light",
  );
}
