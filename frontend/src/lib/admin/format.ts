/**
 * Formatowanie w panelu — jedno miejsce dla kwot, dat i nazw języków. Panel jest po polsku, a daty pokazujemy
 * w czasie warszawskim (niezależnie od strefy przeglądarki). Katalog dla kupców ma własne `@/lib/format` (4 języki).
 */

const LOCALE = "pl-PL";
const TIME_ZONE = "Europe/Warsaw";

export const formatDateTime = (iso: string | null | undefined) =>
  iso ? new Intl.DateTimeFormat(LOCALE, { dateStyle: "medium", timeStyle: "short", timeZone: TIME_ZONE }).format(new Date(iso)) : "—";

export const formatDate = (iso: string) =>
  new Intl.DateTimeFormat(LOCALE, { dateStyle: "medium", timeZone: TIME_ZONE }).format(new Date(iso));

export const formatMoney = (value: number, currency = "PLN") =>
  new Intl.NumberFormat(LOCALE, { style: "currency", currency }).format(value);

export const formatNumber = (value: number) => new Intl.NumberFormat(LOCALE).format(value);

/** Kwota do pola formularza, np. 149 → „149,00”. */
export const decimalText = (value: number) => value.toFixed(2).replace(".", ",");

/** Kwota wpisana po polsku lub angielsku („159,5”, „1 290,00”) → liczba; `null`, gdy niepoprawna, ≤ 0 lub ponad 2 miejsca po przecinku. */
export function parseMoney(text: string): number | null {
  const normalized = text.trim().replace(/\s/g, "").replace(",", ".");
  if (!/^\d{1,10}(\.\d{1,2})?$/.test(normalized)) return null;
  const value = Number(normalized);
  return value > 0 ? value : null;
}

export const LANGUAGE_NAME: Record<string, string> = {
  PL: "polski",
  EN: "angielski",
  CS: "czeski",
  UK: "ukraiński",
  pl: "polski",
  en: "angielski",
  cs: "czeski",
  uk: "ukraiński",
};
