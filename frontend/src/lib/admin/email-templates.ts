"use client";

import { useQuery } from "@tanstack/react-query";
import { adminApi, ApiError } from "./api";
import { errorMessage } from "./errors";

/** Treści e-maili transakcyjnych kont kupców (D34) — `/api/v1/admin/email-templates`. */

export type EmailLanguage = "pl" | "en" | "cs" | "uk";

export const EMAIL_LANGUAGE_LABEL: Record<EmailLanguage, string> = {
  pl: "Polski",
  en: "Angielski",
  cs: "Czeski",
  uk: "Ukraiński",
};

export type EmailTemplateSlug =
  | "verify-email"
  | "account-exists"
  | "account-approved"
  | "account-rejected"
  | "password-reset"
  | "account-deleted"
  | "staff-pending-buyer";

export type EmailAudience = "BUYER" | "STAFF";

export type EmailContent = {
  subject: string;
  heading: string;
  body: string;
  buttonLabel: string;
  footnote: string | null;
};

export type EmailTemplateSummary = {
  kind: EmailTemplateSlug;
  audience: EmailAudience;
  languages: EmailLanguage[];
  customized: EmailLanguage[];
  updatedAt: string | null;
};

export type EmailTemplate = {
  kind: EmailTemplateSlug;
  audience: EmailAudience;
  variables: string[];
  contents: { language: EmailLanguage; customized: boolean; content: EmailContent; defaultContent: EmailContent }[];
  updatedAt: string | null;
  version: number;
};

export type RenderedEmail = { subject: string; html: string; text: string };

/** Nazwa i opis „kiedy wychodzi” — kolejność listy w panelu. */
export const EMAIL_TEMPLATE_INFO: Record<EmailTemplateSlug, { title: string; when: string }> = {
  "verify-email": {
    title: "Potwierdzenie adresu e-mail",
    when: "Zaraz po rejestracji i przy ponownej prośbie o link. Link ważny przez określony czas.",
  },
  "account-exists": {
    title: "Konto już istnieje",
    when: "Gdy ktoś rejestruje się na adres, który ma już konto — formularz tego nie zdradza, informujemy właściciela adresu.",
  },
  "account-approved": { title: "Konto zaakceptowane", when: "Po akceptacji wniosku w sekcji „Kupcy”." },
  "account-rejected": { title: "Wniosek odrzucony", when: "Po odrzuceniu wniosku w sekcji „Kupcy”." },
  "password-reset": {
    title: "Reset hasła",
    when: "Gdy kupiec prosi o nowe hasło. Link jest jednorazowy i ważny przez określony czas.",
  },
  "account-deleted": { title: "Konto usunięte", when: "Gdy kupiec sam usuwa konto (potwierdzenie usunięcia danych)." },
  "staff-pending-buyer": {
    title: "Nowy wniosek o konto",
    when: "Do zespołu marki, gdy kupiec potwierdzi adres i czeka na akceptację. Tylko po polsku, bez danych kupca.",
  },
};

export const EMAIL_VARIABLE_INFO: Record<string, string> = {
  "{brand}": "nazwa marki",
  "{validity}": "czas ważności linku, np. „48 h”",
};

export const EMAIL_LIMITS = { subject: 150, heading: 150, body: 3000, buttonLabel: 60, footnote: 1500 } as const;

export const emailTemplatesKey = ["admin", "email-templates"] as const;

export const useEmailTemplates = () =>
  useQuery({
    queryKey: [...emailTemplatesKey, "overview"],
    queryFn: () => adminApi.get<EmailTemplateSummary[]>("/email-templates"),
  });

export const useEmailTemplate = (kind: EmailTemplateSlug | null) =>
  useQuery({
    queryKey: [...emailTemplatesKey, "template", kind],
    queryFn: () => adminApi.get<EmailTemplate>(`/email-templates/${kind}`),
    enabled: kind !== null,
  });

export const saveEmailContent = (kind: EmailTemplateSlug, language: EmailLanguage, version: number, content: EmailContent) =>
  adminApi.put<EmailTemplate>(`/email-templates/${kind}/${language}`, { version, content });

export const resetEmailContent = (kind: EmailTemplateSlug, language: EmailLanguage, version: number) =>
  adminApi.post<EmailTemplate>(`/email-templates/${kind}/${language}/reset`, { version });

export const previewEmail = (kind: EmailTemplateSlug, language: EmailLanguage, content: EmailContent) =>
  adminApi.post<RenderedEmail>(`/email-templates/${kind}/preview`, { language, content });

export const sendTestEmail = (kind: EmailTemplateSlug, language: EmailLanguage, content: EmailContent) =>
  adminApi.post<{ recipient: string; delivered: boolean }>(`/email-templates/${kind}/test`, { language, content });

const MESSAGES: Record<string, string> = {
  "identity.email-template.variable":
    "Treść używa zmiennej, której ten e-mail nie obsługuje. Dozwolone zmienne są wymienione nad formularzem.",
  "identity.email-template.subject": "Temat jest wymagany, w jednym wierszu (do 150 znaków).",
  "identity.email-template.heading": "Nagłówek jest wymagany, w jednym wierszu (do 150 znaków).",
  "identity.email-template.body": "Treść jest wymagana (do 3000 znaków).",
  "identity.email-template.button": "Tekst przycisku jest wymagany, w jednym wierszu (do 60 znaków).",
  "identity.email-template.footnote": "Uwaga pod przyciskiem może mieć do 1500 znaków.",
  "identity.email-template.language": "Ten e-mail nie jest wysyłany w tym języku.",
  "identity.email-template.not-found": "Nie ma takiego e-maila.",
  "data.concurrent-modification": "Ktoś inny zmienił ten e-mail w międzyczasie — odśwież stronę, aby zobaczyć aktualną treść.",
  "request.rate-limited": "Za dużo wiadomości testowych w krótkim czasie — spróbuj za chwilę.",
};

export function emailTemplateError(error: unknown) {
  if (error instanceof ApiError && error.status === 403) return "Treść e-maili zmienia i testuje administrator.";
  if (error instanceof ApiError && error.code === "identity.email-template.variable" && error.detail) {
    const variables = error.detail.split(":").slice(1).join(":").trim();
    if (variables) return `Niedozwolone zmienne w tym e-mailu: ${variables}. Usuń je albo użyj zmiennych z listy.`;
  }
  return error instanceof ApiError && error.code && MESSAGES[error.code] ? MESSAGES[error.code] : errorMessage(error);
}

/** Pola formularza w kształcie API — pusta uwaga to brak uwagi. */
export const toRequest = (content: EmailContent): EmailContent => ({
  subject: content.subject.trim(),
  heading: content.heading.trim(),
  body: content.body,
  buttonLabel: content.buttonLabel.trim(),
  footnote: content.footnote?.trim() ? content.footnote : null,
});

export const sameContent = (a: EmailContent, b: EmailContent) => {
  const x = toRequest(a);
  const y = toRequest(b);
  return (
    x.subject === y.subject &&
    x.heading === y.heading &&
    x.body.trim() === y.body.trim() &&
    x.buttonLabel === y.buttonLabel &&
    (x.footnote ?? "").trim() === (y.footnote ?? "").trim()
  );
};
