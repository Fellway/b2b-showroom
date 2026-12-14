"use client";

import { Moon, Sun } from "lucide-react";
import { useTranslations } from "next-intl";
import { theme, useTheme } from "@/lib/theme";

/** Ikona pokazuje motyw, na który przełącza; widoczność ikon ustala CSS, więc nie miga przed hydratacją. */
export function ThemeIcon({ className }: { className: string }) {
  return (
    <span aria-hidden>
      <Moon className={`${className} dark:hidden`} strokeWidth={1.5} />
      <Sun className={`${className} hidden dark:block`} strokeWidth={1.5} />
    </span>
  );
}

/** Przełącznik w nagłówku katalogu; na ekranach poniżej 360 px brak miejsca, obowiązuje motyw urządzenia. */
export function ThemeToggle() {
  const t = useTranslations("site");
  const label = useTheme() === "dark" ? t("themeLight") : t("themeDark");
  return (
    <button
      type="button"
      onClick={theme.toggle}
      aria-label={label}
      title={label}
      className="flex h-11 min-w-10 items-center justify-center text-ink-2 transition-colors hover:text-foreground max-[360px]:hidden sm:h-10"
    >
      <ThemeIcon className="size-[18px] sm:size-4" />
    </button>
  );
}
