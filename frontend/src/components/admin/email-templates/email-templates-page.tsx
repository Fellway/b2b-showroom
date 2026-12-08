"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/admin/ui/confirm-dialog";
import { Field, TextArea, TextInput } from "@/components/admin/ui/field";
import { useFlash } from "@/components/admin/ui/flash";
import { PageBody, PageHeader } from "@/components/admin/ui/page-header";
import { ErrorState, LoadingRows } from "@/components/admin/ui/states";
import { Table, Td, Th, Tr } from "@/components/admin/ui/table";
import { useSession } from "@/lib/admin/use-session";
import {
  EMAIL_LANGUAGE_LABEL,
  EMAIL_LIMITS,
  EMAIL_TEMPLATE_INFO,
  EMAIL_VARIABLE_INFO,
  emailTemplateError,
  emailTemplatesKey,
  previewEmail,
  resetEmailContent,
  sameContent,
  saveEmailContent,
  sendTestEmail,
  toRequest,
  useEmailTemplate,
  useEmailTemplates,
  type EmailContent,
  type EmailLanguage,
  type EmailTemplate,
  type EmailTemplateSlug,
  type EmailTemplateSummary,
  type RenderedEmail,
} from "@/lib/admin/email-templates";
import { cn } from "@/lib/utils";

const dateTime = (iso: string | null) =>
  iso ? new Intl.DateTimeFormat("pl", { dateStyle: "medium", timeStyle: "short" }).format(new Date(iso)) : "—";

const BACK = { href: "/admin/emails", label: "E-maile" };

/**
 * E-maile transakcyjne kont kupców (D23, D34): lista wiadomości i edytor treści per język z podglądem na żywo.
 * Treść to pola strukturalne (bez HTML-a) — układ, link przycisku i stopkę wstawia serwer. Zmienia ADMIN,
 * EDITOR widzi treść i podgląd.
 */
export function EmailTemplatesPage() {
  const router = useRouter();
  const editing = useSearchParams().get("edit") as EmailTemplateSlug | null;
  return editing && editing in EMAIL_TEMPLATE_INFO ? (
    <Editor kind={editing} onClose={() => router.push("/admin/emails")} />
  ) : (
    <Overview />
  );
}

// ------------------------------------------------------------------ lista

function Overview() {
  const { data, isPending, isError, error, refetch } = useEmailTemplates();
  return (
    <>
      <PageHeader title="E-maile" />
      <PageBody>
        <p className="mb-8 max-w-[72ch] text-ink-2">
          Wiadomości, które showroom wysyła automatycznie w sprawie kont kupców. Możesz zmienić ich treść w każdym języku —
          układ, przycisk z linkiem i stopkę z danymi marki dodaje system. Język bez własnej treści używa wzoru.
        </p>
        {isPending ? (
          <LoadingRows rows={7} />
        ) : isError ? (
          <ErrorState message={emailTemplateError(error)} onRetry={() => void refetch()} />
        ) : (
          <div className="grid gap-12">
            <TemplateGroup title="Do kupców" templates={data.filter((t) => t.audience === "BUYER")} />
            <TemplateGroup title="Do zespołu marki" templates={data.filter((t) => t.audience === "STAFF")} />
          </div>
        )}
      </PageBody>
    </>
  );
}

function TemplateGroup({ title, templates }: { title: string; templates: EmailTemplateSummary[] }) {
  return (
    <section>
      <h2 className="border-b border-line pb-3 text-body font-medium">{title}</h2>
      <Table className="mt-2">
        <thead>
          <tr>
            <Th>Wiadomość</Th>
            <Th className="hidden md:table-cell">Treść</Th>
            <Th className="hidden lg:table-cell">Ostatnia zmiana</Th>
          </tr>
        </thead>
        <tbody>
          {templates.map((template) => {
            const info = EMAIL_TEMPLATE_INFO[template.kind];
            return (
              <Tr key={template.kind} interactive>
                <Td>
                  <Link href={`/admin/emails?edit=${template.kind}`} className="font-medium underline-offset-4 hover:underline">
                    {info.title}
                  </Link>
                  <p className="mt-0.5 max-w-[60ch] text-meta text-ink-3">{info.when}</p>
                </Td>
                <Td className="hidden align-top text-ink-2 md:table-cell">{contentStatus(template)}</Td>
                <Td className="tabular hidden align-top text-ink-2 lg:table-cell">
                  {template.customized.length > 0 ? dateTime(template.updatedAt) : "—"}
                </Td>
              </Tr>
            );
          })}
        </tbody>
      </Table>
    </section>
  );
}

function contentStatus(template: EmailTemplateSummary) {
  if (template.customized.length === 0) return "Wzór";
  if (template.customized.length === template.languages.length) return "Własna";
  return `Własna: ${template.customized.map((code) => code.toUpperCase()).join(", ")} · pozostałe — wzór`;
}

// ------------------------------------------------------------------ edytor

function Editor({ kind, onClose }: { kind: EmailTemplateSlug; onClose: () => void }) {
  const { data, isPending, isError, error, refetch } = useEmailTemplate(kind);
  const title = EMAIL_TEMPLATE_INFO[kind].title;
  // wybrany język przeżywa przeładowanie formularza po zapisie (nowa wersja = nowy klucz)
  const [language, setLanguage] = useState<EmailLanguage>("pl");
  if (isPending || isError) {
    return (
      <>
        <PageHeader title={title} back={BACK} />
        <PageBody>
          {isPending ? <LoadingRows rows={6} /> : <ErrorState message={emailTemplateError(error)} onRetry={() => void refetch()} />}
        </PageBody>
      </>
    );
  }
  return (
    <EditorForm
      key={`${data.kind}-${data.version}`}
      template={data}
      language={language}
      onLanguageChange={setLanguage}
      onClose={onClose}
    />
  );
}

type Drafts = Partial<Record<EmailLanguage, EmailContent>>;

function EditorForm({
  template,
  language: requestedLanguage,
  onLanguageChange: setLanguage,
  onClose,
}: {
  template: EmailTemplate;
  language: EmailLanguage;
  onLanguageChange: (language: EmailLanguage) => void;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const flash = useFlash();
  const session = useSession();
  const isAdmin = session.status === "authenticated" && session.admin.role === "ADMIN";
  const info = EMAIL_TEMPLATE_INFO[template.kind];

  const saved = Object.fromEntries(template.contents.map((c) => [c.language, c])) as Record<
    EmailLanguage,
    EmailTemplate["contents"][number]
  >;
  const languages = template.contents.map((c) => c.language);
  const language = languages.includes(requestedLanguage) ? requestedLanguage : languages[0];
  const [drafts, setDrafts] = useState<Drafts>(() => Object.fromEntries(template.contents.map((c) => [c.language, c.content])));
  const [version, setVersion] = useState(template.version);
  const [error, setError] = useState<string | null>(null);
  const [confirmReset, setConfirmReset] = useState(false);

  const content = drafts[language]!;
  const isDirty = (code: EmailLanguage) => !sameContent(drafts[code]!, saved[code].content);
  const dirtyLanguages = languages.filter(isDirty);
  const differsFromDefault = !sameContent(content, saved[language].defaultContent);

  const update = (patch: Partial<EmailContent>) => setDrafts((current) => ({ ...current, [language]: { ...current[language]!, ...patch } }));

  const refresh = () => queryClient.invalidateQueries({ queryKey: emailTemplatesKey });

  const save = useMutation({
    mutationFn: async () => {
      let current = version;
      for (const code of dirtyLanguages) {
        const result = await saveEmailContent(template.kind, code, current, toRequest(drafts[code]!));
        current = result.version;
        setVersion(current);
      }
    },
    onSuccess: async () => {
      flash(dirtyLanguages.length > 1 ? `Zapisano treść w ${dirtyLanguages.length} językach` : "Zapisano treść e-maila");
      await refresh();
    },
    onError: (e) => setError(emailTemplateError(e)),
  });

  const reset = useMutation({
    mutationFn: () => resetEmailContent(template.kind, language, version),
    onSuccess: async () => {
      setConfirmReset(false);
      flash(`Przywrócono wzór: ${EMAIL_LANGUAGE_LABEL[language].toLowerCase()}`);
      await refresh();
    },
    onError: (e) => {
      setConfirmReset(false);
      setError(emailTemplateError(e));
    },
  });

  const test = useMutation({
    mutationFn: () => sendTestEmail(template.kind, language, toRequest(content)),
    onSuccess: (result) =>
      flash(
        result.delivered
          ? `Wysłano wiadomość testową na ${result.recipient}`
          : "Wysyłka e-maili jest wyłączona — wiadomość testowa trafiła tylko do logu serwera",
      ),
    onError: (e) => setError(emailTemplateError(e)),
  });

  // ostrzeżenie przed opuszczeniem strony z niezapisanymi zmianami
  useEffect(() => {
    if (dirtyLanguages.length === 0) return;
    const warn = (event: BeforeUnloadEvent) => event.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirtyLanguages.length]);

  return (
    <>
      <PageHeader
        title={info.title}
        meta={dirtyLanguages.length > 0 ? "Niezapisane zmiany" : undefined}
        back={BACK}
        actions={
          isAdmin ? (
            <>
              <Button variant="text" onClick={onClose}>
                Wróć
              </Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setError(null);
                  test.mutate();
                }}
                disabled={test.isPending}
                title="Wiadomość z bieżącą treścią (także niezapisaną) na Twój adres e-mail"
              >
                {test.isPending ? "Wysyłanie…" : "Wyślij test do siebie"}
              </Button>
              <Button
                onClick={() => {
                  setError(null);
                  save.mutate();
                }}
                disabled={save.isPending || dirtyLanguages.length === 0}
              >
                {save.isPending ? "Zapisywanie…" : "Zapisz"}
              </Button>
            </>
          ) : undefined
        }
      />
      <PageBody>
        <div className="mb-6 grid max-w-[80ch] gap-2 text-small text-ink-2">
          <p>{info.when}</p>
          {!isAdmin && <p>Treść zmienia administrator — możesz ją przejrzeć i zobaczyć podgląd.</p>}
        </div>

        {languages.length > 1 && (
          <div role="tablist" aria-label="Język" className="flex flex-wrap gap-x-6 border-b border-line">
            {languages.map((code) => (
              <button
                key={code}
                type="button"
                role="tab"
                aria-selected={language === code}
                onClick={() => setLanguage(code)}
                className={cn(
                  "-mb-px border-b-2 py-2.5 text-small",
                  language === code ? "border-foreground font-medium" : "border-transparent text-ink-2 hover:text-foreground",
                )}
              >
                {EMAIL_LANGUAGE_LABEL[code]}
                <span className="ml-1.5 font-normal text-ink-3">
                  · {isDirty(code) ? "niezapisane" : saved[code].customized ? "własna" : "wzór"}
                </span>
              </button>
            ))}
          </div>
        )}

        <div className="mt-6 grid gap-8 xl:grid-cols-[minmax(0,5fr)_minmax(0,6fr)] xl:gap-10">
          <fieldset disabled={!isAdmin} className="grid content-start gap-5">
            <Variables variables={template.variables} />
            <Field label="Temat">
              <TextInput maxLength={EMAIL_LIMITS.subject} value={content.subject} onChange={(e) => update({ subject: e.target.value })} />
            </Field>
            <Field label="Nagłówek" hint="Duży tytuł na górze wiadomości.">
              <TextInput maxLength={EMAIL_LIMITS.heading} value={content.heading} onChange={(e) => update({ heading: e.target.value })} />
            </Field>
            <Field label="Treść" hint="Akapity oddziel pustą linią. Bez HTML-a — tekst zostanie pokazany dosłownie.">
              <TextArea rows={9} maxLength={EMAIL_LIMITS.body} value={content.body} onChange={(e) => update({ body: e.target.value })} />
            </Field>
            <Field label="Tekst przycisku" hint="Adres linku dodaje system — w potwierdzeniu adresu i resecie hasła z jednorazowym tokenem.">
              <TextInput
                maxLength={EMAIL_LIMITS.buttonLabel}
                value={content.buttonLabel}
                onChange={(e) => update({ buttonLabel: e.target.value })}
              />
            </Field>
            <Field label="Uwaga pod przyciskiem" hint="Drobny tekst, np. ważność linku. Opcjonalna.">
              <TextArea
                rows={3}
                maxLength={EMAIL_LIMITS.footnote}
                value={content.footnote ?? ""}
                onChange={(e) => update({ footnote: e.target.value })}
              />
            </Field>
            {error && (
              <p role="alert" className="text-small text-danger">
                {error}
              </p>
            )}
            {isAdmin && (
              <div className="flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-line pt-5">
                <Button
                  variant="danger"
                  onClick={() => setConfirmReset(true)}
                  disabled={!saved[language].customized && !differsFromDefault}
                >
                  Przywróć wzór
                </Button>
                {isDirty(language) && (
                  <Button variant="danger" onClick={() => update(saved[language].content)}>
                    Cofnij niezapisane zmiany
                  </Button>
                )}
              </div>
            )}
          </fieldset>

          <Preview kind={template.kind} language={language} content={content} />
        </div>
      </PageBody>

      <ConfirmDialog
        open={confirmReset}
        onOpenChange={setConfirmReset}
        title="Przywrócić wzór?"
        confirmLabel="Przywróć wzór"
        pending={reset.isPending}
        onConfirm={() => {
          if (!saved[language].customized) {
            // nic nie zapisano — wystarczy wrócić do wzoru w formularzu
            update(saved[language].defaultContent);
            setConfirmReset(false);
            return;
          }
          reset.mutate();
        }}
      >
        Własna treść w języku: {EMAIL_LANGUAGE_LABEL[language].toLowerCase()} zostanie usunięta, a e-mail wróci do treści
        wzorcowej. Pozostałe języki się nie zmienią.
      </ConfirmDialog>
    </>
  );
}

function Variables({ variables }: { variables: string[] }) {
  return (
    <div className="bg-well px-4 py-3 text-meta text-ink-2">
      <p>Zmienne, które możesz wstawić w dowolne pole:</p>
      <ul className="mt-1.5 grid gap-1">
        {variables.map((variable) => (
          <li key={variable}>
            <code className="bg-background px-1 text-foreground">{variable}</code> — {EMAIL_VARIABLE_INFO[variable] ?? variable}
          </li>
        ))}
      </ul>
    </div>
  );
}

// ------------------------------------------------------------------ podgląd

/** Podgląd składa serwer — ten sam szablon co prawdziwa wiadomość; odświeżany chwilę po zakończeniu pisania. */
function Preview({ kind, language, content }: { kind: EmailTemplateSlug; language: EmailLanguage; content: EmailContent }) {
  const [rendered, setRendered] = useState<RenderedEmail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [mode, setMode] = useState<"html" | "text">("html");
  const request = JSON.stringify(toRequest(content));

  useEffect(() => {
    let cancelled = false;
    const timer = setTimeout(async () => {
      try {
        const result = await previewEmail(kind, language, JSON.parse(request) as EmailContent);
        if (!cancelled) {
          setRendered(result);
          setError(null);
        }
      } catch (e) {
        if (!cancelled) setError(emailTemplateError(e));
      }
    }, 400);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [kind, language, request]);

  return (
    <section aria-label="Podgląd wiadomości" className="min-w-0">
      <div className="flex items-baseline justify-between gap-4">
        <p className="text-meta text-ink-3">Podgląd</p>
        <div role="tablist" aria-label="Wersja podglądu" className="flex gap-4 text-meta">
          {(["html", "text"] as const).map((value) => (
            <button
              key={value}
              type="button"
              role="tab"
              aria-selected={mode === value}
              onClick={() => setMode(value)}
              className={cn(mode === value ? "text-foreground underline underline-offset-4" : "text-ink-2 hover:text-foreground")}
            >
              {value === "html" ? "Wiadomość" : "Wersja tekstowa"}
            </button>
          ))}
        </div>
      </div>
      <div className="mt-3 border border-line">
        <div className="border-b border-line px-4 py-3">
          <p className="text-meta text-ink-3">Temat</p>
          <p className="mt-0.5 truncate text-small font-medium">{rendered?.subject ?? "—"}</p>
        </div>
        {error && (
          <p role="alert" className="border-b border-line px-4 py-3 text-small text-danger">
            {error}
          </p>
        )}
        {rendered ? (
          mode === "html" ? (
            <iframe
              title="Podgląd wiadomości e-mail"
              srcDoc={rendered.html}
              sandbox=""
              className={cn("block h-[760px] w-full bg-well transition-opacity", error && "opacity-50")}
            />
          ) : (
            <pre className="max-h-[760px] overflow-auto whitespace-pre-wrap px-4 py-4 font-mono text-meta text-ink-2">{rendered.text}</pre>
          )
        ) : (
          !error && <LoadingRows rows={8} className="p-4" />
        )}
      </div>
      <p className="mt-2 text-meta text-ink-3">
        Linki w podglądzie i w wiadomości testowej mają przykładowy token, więc nie zadziałają.
      </p>
    </section>
  );
}
