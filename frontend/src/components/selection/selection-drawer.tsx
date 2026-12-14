"use client";

import Image from "next/image";
import { useLocale, useTranslations } from "next-intl";
import { ArrowLeft, Download, Minus, Plus, X } from "lucide-react";
import { useMemo, useState, type FormEvent } from "react";
import { Sheet, SheetContent, SheetDescription, SheetTitle } from "@/components/ui/sheet";
import { Link, usePathname } from "@/i18n/navigation";
import { formatMoney } from "@/lib/format";
import { problemMessageKey } from "@/lib/problem";
import { BuyerApiError, buyerApi, useBuyerSession, usePricing } from "@/lib/buyer/api";
import type { CreatedLineSheet, SalesRepresentative } from "@/lib/types";
import { useHydrated } from "@/lib/use-hydrated";
import {
  lineKey,
  linePieces,
  MAX_PACKS,
  sizeRange,
  summarize,
  useSelection,
  type SelectionLine,
} from "@/store/selection";
import { RepresentativeContact } from "@/components/site/representative-contact";
import { track, visitorId } from "@/lib/analytics";

type Step = "lines" | "form";

export function SelectionDrawer({ representatives }: { representatives: SalesRepresentative[] }) {
  const t = useTranslations("selection");
  const open = useSelection((s) => s.drawerOpen);
  const setOpen = useSelection((s) => s.setDrawerOpen);
  const hydrated = useHydrated();
  const lines = useSelection((s) => s.lines);
  const [step, setStep] = useState<Step>("lines");
  // gotowe zestawienie razem z wyborem, z którego powstało: po każdej zmianie wyboru (paczki, kolory)
  // PDF jest nieaktualny, więc szuflada wraca do listy i pozwala wygenerować nowe zestawienie
  const [created, setCreated] = useState<{ sheet: CreatedLineSheet; lines: SelectionLine[] } | null>(null);

  const visibleLines = hydrated ? lines : [];
  const done = created !== null && created.lines === lines;

  function onOpenChange(next: boolean) {
    setOpen(next);
    if (!next && !done) setStep("lines");
  }

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent
        side="right"
        closeLabel={t("close")}
        className="w-full gap-0 border-line p-0 shadow-panel data-[side=right]:w-full data-[side=right]:sm:max-w-[480px]"
      >
        <div className="flex h-(--header-height) shrink-0 items-center border-b border-line px-6">
          <SheetTitle className="text-body font-medium">
            {t("title")}
            {visibleLines.length > 0 && !done && (
              <span className="tabular ml-2 font-normal text-ink-3">{visibleLines.length}</span>
            )}
          </SheetTitle>
          <SheetDescription className="sr-only">{t("empty")}</SheetDescription>
        </div>

        {done ? (
          <DoneStep
            created={created.sheet}
            representatives={representatives}
            onRestart={() => {
              useSelection.getState().clear();
              setCreated(null);
            }}
            onClose={() => onOpenChange(false)}
          />
        ) : visibleLines.length === 0 ? (
          <EmptyStep onClose={() => onOpenChange(false)} />
        ) : step === "form" ? (
          <FormStep
            lines={visibleLines}
            onBack={() => setStep("lines")}
            onCreated={(sheet) => {
              setCreated({ sheet, lines });
              setStep("lines");
            }}
          />
        ) : (
          <LinesStep lines={visibleLines} onContinue={() => setStep("form")} />
        )}
      </SheetContent>
    </Sheet>
  );
}

function EmptyStep({ onClose }: { onClose: () => void }) {
  const t = useTranslations("selection");
  return (
    <div className="flex flex-1 flex-col items-start gap-5 px-6 py-10">
      <p className="max-w-[40ch] text-ink-2">{t("empty")}</p>
      <Link href="/" onClick={onClose} className="underline underline-offset-4 hover:no-underline">
        {t("browse")}
      </Link>
    </div>
  );
}

function LinesStep({ lines, onContinue }: { lines: SelectionLine[]; onContinue: () => void }) {
  const t = useTranslations("selection");
  const locale = useLocale();
  const setPacks = useSelection((s) => s.setPacks);
  const remove = useSelection((s) => s.remove);
  const setOpen = useSelection((s) => s.setDrawerOpen);
  const productIds = useMemo(() => [...new Set(lines.map((line) => line.productId))], [lines]);
  const pricing = usePricing(productIds);
  const prices = useMemo(
    () =>
      pricing.status === "ready"
        ? new Map([...pricing.byProduct].map(([id, value]) => [id, value.price]))
        : undefined,
    [pricing],
  );
  const totals = summarize(lines, prices);

  const removeTracked = (line: SelectionLine) => {
    // analityka liczy produkty dodawane do wyboru — wariantów linia nie zna, wystarcza produkt
    track({ type: "SELECTION_REMOVED", language: locale, productId: line.productId });
    remove(line.productId, line.colorId);
  };

  return (
    <>
      <ul className="flex-1 divide-y divide-line overflow-y-auto">
        {lines.map((line) => (
          <li key={lineKey(line)} className="flex gap-4 px-6 py-5">
            <Link
              href={`/p/${line.slug}`}
              onClick={() => setOpen(false)}
              className="relative aspect-[2/3] w-16 shrink-0 self-start bg-well"
            >
              {line.imageUrl && <Image src={line.imageUrl} alt="" fill sizes="64px" className="object-cover" />}
            </Link>
            <div className="min-w-0 flex-1">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <p className="truncate text-small font-medium">{line.name}</p>
                  <p className="mt-0.5 flex items-center gap-1.5 text-meta text-ink-3">
                    <span
                      aria-hidden
                      className="inline-block size-2.5 border border-swatch-edge"
                      style={{ backgroundColor: line.colorHex ?? "transparent" }}
                    />
                    {line.colorName} · {line.styleCode}
                  </p>
                </div>
                <button
                  type="button"
                  aria-label={t("remove", { name: line.name, color: line.colorName })}
                  onClick={() => removeTracked(line)}
                  className="-mr-2 -mt-1.5 flex size-8 shrink-0 items-center justify-center text-ink-3 hover:text-foreground"
                >
                  <X aria-hidden className="size-4" strokeWidth={1.5} />
                </button>
              </div>
              <div className="mt-3 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
                <span className="tabular text-meta text-ink-3">
                  {t("sizeRun", { range: sizeRange(line.sizes), pieces: linePieces(line) })}
                </span>
                <MiniStepper
                  value={line.packs}
                  label={line.name}
                  onChange={(packs) => setPacks(line.productId, line.colorId, packs)}
                />
              </div>
            </div>
          </li>
        ))}
      </ul>

      <div className="shrink-0 border-t border-line px-6 pb-6 pt-4">
        <dl className="tabular grid grid-cols-[1fr_auto] gap-y-1 text-small">
          <dt className="text-ink-3">{t("summary.lines")}</dt>
          <dd className="text-right">{totals.lines}</dd>
          <dt className="text-ink-3">{t("summary.packs")}</dt>
          <dd className="text-right">{totals.packs}</dd>
          <dt className="text-ink-3">{t("summary.units")}</dt>
          <dd className="text-right">{totals.units}</dd>
          {totals.hasValue && (
            <>
              <dt className="text-ink-3">{t("summary.value")}</dt>
              <dd className="text-right font-medium">{formatMoney(totals.value, totals.currency, locale)}</dd>
            </>
          )}
        </dl>
        <button
          type="button"
          onClick={onContinue}
          className="mt-4 flex h-12 w-full items-center justify-center bg-foreground px-6 text-small font-medium text-background transition-colors hover:bg-ink-2"
        >
          {t("continue")}
        </button>
      </div>
    </>
  );
}

function FormStep({
  lines,
  onBack,
  onCreated,
}: {
  lines: SelectionLine[];
  onBack: () => void;
  onCreated: (result: CreatedLineSheet) => void;
}) {
  const t = useTranslations("selection");
  const tErrors = useTranslations("errors");
  const locale = useLocale();
  const session = useBuyerSession();
  const setOpen = useSelection((s) => s.setDrawerOpen);
  const [message, setMessage] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (session.status !== "authenticated") {
    return <SignInStep onBack={onBack} loading={session.status === "loading"} />;
  }
  const buyer = session.buyer;

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const created = await buyerApi.post<CreatedLineSheet>(`/line-sheets?lang=${locale}`, {
        items: lines.map((line) => ({ productId: line.productId, colorId: line.colorId, packs: line.packs })),
        message: message.trim() === "" ? null : message.trim(),
        visitorId: visitorId() ?? null,
      });
      onCreated(created);
    } catch (failure) {
      if (!(failure instanceof BuyerApiError)) {
        setError(tErrors("network"));
      } else if (failure.status === 429) {
        setError(tErrors("rateLimited", { seconds: failure.retryAfter ?? 60 }));
      } else if (failure.status === 401) {
        setError(tErrors("sessionExpired"));
      } else if (failure.problem.code === "linesheet.buyer.not-active") {
        setError(tErrors("notActive"));
      } else {
        setError(tErrors(problemMessageKey(failure.problem).key));
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} className="flex min-h-0 flex-1 flex-col">
      <div className="flex-1 overflow-y-auto px-6 py-6">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-1.5 text-small text-ink-3 hover:text-foreground"
        >
          <ArrowLeft aria-hidden className="size-4" strokeWidth={1.5} />
          {t("form.back")}
        </button>
        <h3 className="mt-5 text-body font-medium">{t("form.title")}</h3>
        <p className="mt-1 text-small text-ink-2">{t("form.lead")}</p>

        <dl className="mt-6 grid grid-cols-[auto_1fr] gap-x-6 gap-y-1.5 border-y border-line py-4 text-small">
          <dt className="text-ink-3">{t("form.company")}</dt>
          <dd>{buyer.companyName}</dd>
          <dt className="text-ink-3">{t("form.taxId")}</dt>
          <dd className="tabular">
            {buyer.countryCode} {buyer.taxId}
          </dd>
          <dt className="text-ink-3">{t("form.contactName")}</dt>
          <dd>{buyer.contactName}</dd>
          <dt className="text-ink-3">{t("form.email")}</dt>
          <dd className="break-all">{buyer.email}</dd>
          <dt className="text-ink-3">{t("form.phone")}</dt>
          <dd className="tabular">{buyer.phone}</dd>
        </dl>
        <Link
          href="/account"
          onClick={() => setOpen(false)}
          className="mt-2 inline-block text-meta text-ink-3 underline underline-offset-4 hover:text-foreground"
        >
          {t("form.editProfile")}
        </Link>

        <label className="mt-6 grid gap-1.5">
          <span className="text-meta text-ink-3">{t("form.message")}</span>
          <textarea
            rows={3}
            maxLength={2000}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            className="resize-y border border-edge bg-transparent px-3 py-2 text-small outline-none focus-visible:border-foreground focus-visible:outline-none"
          />
        </label>
      </div>

      <div className="shrink-0 border-t border-line px-6 pb-6 pt-4">
        {error && (
          <p className="mb-3 text-small text-danger" role="alert">
            {error}
          </p>
        )}
        <button
          type="submit"
          disabled={submitting}
          className="flex h-12 w-full items-center justify-center bg-foreground px-6 text-small font-medium text-background transition-colors hover:bg-ink-2 disabled:cursor-wait disabled:bg-ink-2"
        >
          {submitting ? t("form.submitting") : t("form.submit")}
        </button>
      </div>
    </form>
  );
}

/** Gość dochodzi do PDF z wyborem w ręku — logowanie wraca na tę samą stronę i otwiera zestawienie. */
function SignInStep({ onBack, loading }: { onBack: () => void; loading: boolean }) {
  const t = useTranslations("selection");
  const pathname = usePathname();
  const setOpen = useSelection((s) => s.setDrawerOpen);
  const query = { next: pathname, selection: "1" };
  return (
    <div className="flex flex-1 flex-col px-6 py-6">
      <button type="button" onClick={onBack} className="inline-flex items-center gap-1.5 self-start text-small text-ink-3 hover:text-foreground">
        <ArrowLeft aria-hidden className="size-4" strokeWidth={1.5} />
        {t("form.back")}
      </button>
      {!loading && (
        <>
          <h3 className="mt-5 text-body font-medium">{t("form.signInTitle")}</h3>
          <p className="mt-1 text-small text-ink-2">{t("form.signInLead")}</p>
          <Link
            href={{ pathname: "/account/login", query }}
            onClick={() => setOpen(false)}
            className="mt-6 flex h-12 items-center justify-center bg-foreground px-6 text-small font-medium text-background transition-colors hover:bg-ink-2"
          >
            {t("form.signIn")}
          </Link>
          <Link
            href={{ pathname: "/account/register", query }}
            onClick={() => setOpen(false)}
            className="mt-4 self-start text-small underline underline-offset-4 hover:no-underline"
          >
            {t("form.register")}
          </Link>
        </>
      )}
    </div>
  );
}

function DoneStep({
  created,
  representatives,
  onRestart,
  onClose,
}: {
  created: CreatedLineSheet;
  representatives: SalesRepresentative[];
  onRestart: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("selection");
  const tErrors = useTranslations("errors");
  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function download() {
    setError(null);
    setDownloading(true);
    try {
      // PDF zawiera ceny — pobierany z tokenem kupca (fetch → plik), nie zwykłym linkiem
      await buyerApi.download(created.pdfUrl, `${created.referenceNumber}.pdf`);
    } catch {
      setError(tErrors("download"));
    } finally {
      setDownloading(false);
    }
  }

  return (
    <div className="flex flex-1 flex-col overflow-y-auto px-6 py-8">
      <h3 className="tabular text-title font-medium text-balance">
        {t.rich("done.title", {
          reference: created.referenceNumber,
          ref: (chunks) => <span className="whitespace-nowrap">{chunks}</span>,
        })}
      </h3>
      <p className="mt-3 text-small text-ink-2">{t("done.lead")}</p>
      <button
        type="button"
        onClick={download}
        disabled={downloading}
        className="mt-6 flex h-12 items-center justify-center gap-2 bg-foreground px-6 text-small font-medium text-background transition-colors hover:bg-ink-2 disabled:cursor-wait"
      >
        <Download aria-hidden className="size-4" strokeWidth={1.5} />
        {downloading ? t("done.downloading") : t("done.download")}
      </button>
      {error && (
        <p className="mt-3 text-small text-danger" role="alert">
          {error}
        </p>
      )}
      {representatives.length > 0 && (
        <div className="mt-8 flex flex-col gap-5 border-t border-line pt-6">
          {representatives.map((rep) => (
            <RepresentativeContact key={rep.id} representative={rep} />
          ))}
        </div>
      )}
      <div className="mt-auto flex flex-wrap gap-x-6 gap-y-2 pt-10 text-small">
        <button type="button" onClick={onClose} className="underline underline-offset-4 hover:no-underline">
          {t("done.keep")}
        </button>
        <Link href="/account" onClick={onClose} className="underline underline-offset-4 hover:no-underline">
          {t("done.mySheets")}
        </Link>
        <button type="button" onClick={onRestart} className="text-ink-3 underline underline-offset-4 hover:text-foreground">
          {t("done.newSheet")}
        </button>
      </div>
    </div>
  );
}
/** Liczba paczek: co najmniej 1 — pozycję usuwa się krzyżykiem, nie zerem. */
function MiniStepper({
  value,
  label,
  onChange,
}: {
  value: number;
  label: string;
  onChange: (value: number) => void;
}) {
  const t = useTranslations("selection");
  // pole może być chwilowo puste w trakcie wpisywania; do magazynu trafia tylko poprawna liczba
  const [draft, setDraft] = useState<string | null>(null);
  const set = (next: number) => onChange(Math.min(Math.max(next, 1), MAX_PACKS));
  return (
    <div className="flex items-center border border-edge">
      <button
        type="button"
        aria-label={t("decrease", { name: label })}
        onClick={() => set(value - 1)}
        disabled={value <= 1}
        className="flex size-8 items-center justify-center text-ink-2 hover:text-foreground disabled:text-line"
      >
        <Minus aria-hidden className="size-3.5" strokeWidth={1.5} />
      </button>
      <input
        type="number"
        inputMode="numeric"
        min={1}
        max={MAX_PACKS}
        aria-label={`${t("quantity")} ${label}`}
        value={draft ?? value}
        onChange={(e) => {
          setDraft(e.target.value);
          const parsed = Number.parseInt(e.target.value, 10);
          if (Number.isFinite(parsed) && parsed > 0) set(parsed);
        }}
        onBlur={() => setDraft(null)}
        className="tabular h-8 w-11 border-x border-line bg-transparent text-center text-small outline-none [appearance:textfield] focus-visible:bg-well [&::-webkit-inner-spin-button]:appearance-none"
      />
      <button
        type="button"
        aria-label={t("increase", { name: label })}
        onClick={() => set(value + 1)}
        className="flex size-8 items-center justify-center text-ink-2 hover:text-foreground"
      >
        <Plus aria-hidden className="size-3.5" strokeWidth={1.5} />
      </button>
    </div>
  );
}
