"use client";

import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { useFlash } from "@/components/admin/ui/flash";
import { Button } from "@/components/ui/button";
import { adminApi } from "@/lib/admin/api";
import { LANGUAGES } from "@/lib/admin/dictionaries";
import { errorMessage } from "@/lib/admin/errors";
import { plural } from "@/lib/admin/plural";
import { isTranslationFilled, type AdminProduct } from "@/lib/admin/product-editor";
import { useUnsavedWarning } from "@/lib/admin/use-unsaved-warning";
import { DetailsSection, TranslationsSection } from "./details-sections";
import { ImagesSection } from "./images-section";
import { SPECIFICATION_FORM_ID, SpecificationSection } from "./specification-section";
import { useProductForm } from "./use-product-form";
import { VariantsSection } from "./variants-section";
import { WizardFrame } from "./wizard-frame";
import { WIZARD_STEPS, wizardHref, type WizardStepId } from "./wizard-steps";

const FORM_ID = "wizard-form";

/**
 * Kreator nowego modelu po utworzeniu szkicu: jeden krok na ekranie. Wszystkie kroki są zamontowane i tylko ukryte,
 * więc przejście dalej nie przerywa wysyłania zdjęć ani nie gubi niezapisanej specyfikacji.
 */
export function ProductWizard({ product, step }: { product: AdminProduct; step: WizardStepId }) {
  const router = useRouter();
  const flash = useFlash();
  const form = useProductForm(product);
  const [specificationDirty, setSpecificationDirty] = useState(false);
  const [finishing, setFinishing] = useState(false);
  const [finishError, setFinishError] = useState<string | null>(null);
  const content = useRef<HTMLDivElement>(null);
  const shownStep = useRef(step);

  useUnsavedWarning(form.dirty || specificationDirty);

  // po zmianie kroku czytnik ekranu i klawiatura zaczynają od nowej treści
  useEffect(() => {
    if (shownStep.current === step) return;
    shownStep.current = step;
    content.current?.focus({ preventScroll: true });
    window.scrollTo({ top: 0 });
  }, [step]);

  const index = WIZARD_STEPS.findIndex((s) => s.id === step);
  const last = index === WIZARD_STEPS.length - 1;
  const busy = form.saving || finishing;
  const translated = LANGUAGES.filter((l) => l !== "pl" && isTranslationFilled(form.draft.translations[l])).length;
  const publishable = product.variants.some((v) => v.active);

  async function goTo(target: WizardStepId) {
    setFinishError(null);
    if (form.dirty && !(await form.save())) return;
    router.push(wizardHref(product.id, target));
  }

  async function finish(publish: boolean) {
    setFinishing(true);
    setFinishError(null);
    try {
      if (publish) {
        await adminApi.post(`/products/${product.id}/status`, { transition: "PUBLISH", version: product.version });
        flash("Model opublikowany");
      } else {
        flash("Model zapisany jako szkic");
      }
      router.push("/admin/products");
      await form.refresh();
    } catch (error) {
      setFinishError(errorMessage(error));
      setFinishing(false);
      await form.refresh();
    }
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!busy && !last) void goTo(WIZARD_STEPS[index + 1].id);
  }

  const unsaved = form.dirty
    ? "Masz niezapisane zmiany w danych lub tłumaczeniach. Wróć do tego kroku i przejdź dalej, aby je zapisać."
    : specificationDirty
      ? "Zapisz specyfikację, zanim zakończysz."
      : null;

  const messages: Record<WizardStepId, string> = {
    dane: "Zmiany zapiszą się po przejściu dalej.",
    tlumaczenia: "Tłumaczenia możesz dodać też później. Bez nich katalog pokazuje tekst polski.",
    warianty: publishable
      ? "Kolory, rozmiary i zdjęcia zapisują się od razu."
      : "Do publikacji potrzebny jest przynajmniej jeden kolor z rozmiarem.",
    specyfikacja:
      unsaved ?? (publishable ? "Model możesz opublikować teraz albo zostawić jako szkic." : "Bez koloru z rozmiarem model zostanie szkicem."),
  };

  const nextLabel = form.saving
    ? "Zapisywanie…"
    : step === "tlumaczenia" && form.dirty
      ? "Dodaj tłumaczenia"
      : step === "tlumaczenia" && translated === 0
        ? "Pomiń na razie"
        : form.dirty
          ? "Zapisz i dalej"
          : "Dalej";

  const actions = (
    <>
      {index > 0 && (
        <Button variant="text" onClick={() => void goTo(WIZARD_STEPS[index - 1].id)} disabled={busy}>
          Wstecz
        </Button>
      )}
      {last && specificationDirty ? (
        <Button type="submit" form={SPECIFICATION_FORM_ID} disabled={busy}>
          Zapisz specyfikację
        </Button>
      ) : last ? (
        <>
          <Button variant="secondary" onClick={() => void finish(false)} disabled={busy || unsaved !== null}>
            Zostaw jako szkic
          </Button>
          <Button onClick={() => void finish(true)} disabled={busy || unsaved !== null || !publishable}>
            {finishing ? "Zapisywanie…" : "Publikuj"}
          </Button>
        </>
      ) : (
        <Button type="submit" form={FORM_ID} disabled={busy}>
          {nextLabel}
        </Button>
      )}
    </>
  );

  return (
    <WizardFrame
      title={form.baseline.translations.pl.name || "Nowy model"}
      steps={{
        current: step,
        disabled: busy,
        onSelect: (target) => void goTo(target),
        notes: {
          tlumaczenia: translated === 3 ? "komplet" : `${translated} z 3`,
          warianty: [
            plural(product.variants.length, "wariant", "warianty", "wariantów"),
            plural(product.images.length, "zdjęcie", "zdjęcia", "zdjęć"),
          ].join(", "),
          specyfikacja: product.specification.composition.length > 0 ? "uzupełniona" : "opcjonalna",
        },
      }}
      message={messages[step]}
      error={form.formError ?? finishError}
      actions={actions}
    >
      <div ref={content} tabIndex={-1} className="min-w-0 outline-none">
        <form id={FORM_ID} onSubmit={submit} noValidate>
          <div hidden={step !== "dane"}>
            <DetailsSection draft={form.draft} errors={form.errors} onChange={form.update} collapseDisplayOptions />
          </div>
          <div hidden={step !== "tlumaczenia"}>
            <TranslationsSection draft={form.draft} errors={form.errors} onChange={form.update} />
          </div>
        </form>
        <div hidden={step !== "warianty"}>
          <VariantsSection product={product} />
          <ImagesSection product={product} />
        </div>
        <div hidden={step !== "specyfikacja"}>
          <SpecificationSection product={product} onDirtyChange={setSpecificationDirty} hideSave />
        </div>
      </div>
    </WizardFrame>
  );
}
