"use client";

import { useLayoutEffect } from "react";
import { theme, THEME_SCRIPT } from "@/lib/theme";

/**
 * Pierwszy element `<body>`: skrypt ustawia motyw, zanim przeglądarka cokolwiek namaluje. Po stronie klienta React
 * nie uruchamia wstawionych skryptów (stąd `text/plain`), więc po zmianie układu, np. języka, motyw ustawia efekt.
 */
export function ThemeRoot() {
  useLayoutEffect(() => {
    theme.refresh();
    return theme.watch();
  }, []);

  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      dangerouslySetInnerHTML={{ __html: THEME_SCRIPT }}
    />
  );
}
