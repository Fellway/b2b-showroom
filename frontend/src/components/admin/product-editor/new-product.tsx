"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { useFlash } from "@/components/admin/ui/flash";
import { Button } from "@/components/ui/button";
import { adminApi } from "@/lib/admin/api";
import { errorMessage } from "@/lib/admin/errors";
import {
  emptyDraft,
  hasErrors,
  productListKey,
  sameDraft,
  toPayload,
  validateDraft,
  type DraftErrors,
  type ProductDraft,
} from "@/lib/admin/product-editor";
import { useUnsavedWarning } from "@/lib/admin/use-unsaved-warning";
import { DetailsSection } from "./details-sections";
import { INVALID_FORM, serverFieldErrors } from "./use-product-form";
import { WizardFrame } from "./wizard-frame";
import { wizardHref } from "./wizard-steps";

/** Pierwszy krok kreatora: same dane. Utworzenie szkicu otwiera kolejne kroki (`ProductWizard`). */
export function NewProduct() {
  const router = useRouter();
  const client = useQueryClient();
  const flash = useFlash();
  const [draft, setDraft] = useState<ProductDraft>(emptyDraft);
  const [showErrors, setShowErrors] = useState(false);
  const [serverErrors, setServerErrors] = useState<DraftErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useUnsavedWarning(!sameDraft(draft, emptyDraft()) && !saving);

  const errors = showErrors ? { ...validateDraft(draft), ...serverErrors } : serverErrors;
  const update = (change: (d: ProductDraft) => ProductDraft) => {
    setDraft(change);
    setServerErrors({});
    setFormError(null);
  };

  async function create(event: FormEvent) {
    event.preventDefault();
    setShowErrors(true);
    if (hasErrors(validateDraft(draft))) {
      setFormError(INVALID_FORM);
      return;
    }
    setSaving(true);
    setFormError(null);
    try {
      const { id } = await adminApi.post<{ id: string }>("/products", toPayload(draft));
      void client.invalidateQueries({ queryKey: productListKey });
      flash("Utworzono model");
      router.replace(wizardHref(id, "tlumaczenia"));
    } catch (error) {
      setServerErrors(serverFieldErrors(error));
      setFormError(errorMessage(error));
      setSaving(false);
    }
  }

  return (
    <WizardFrame
      title="Nowy model"
      steps={{ current: "dane" }}
      message="Model powstanie jako szkic, niewidoczny w katalogu."
      error={formError}
      actions={
        <>
          <Button variant="text" onClick={() => router.push("/admin/products")} disabled={saving}>
            Anuluj
          </Button>
          <Button type="submit" form="product-form" disabled={saving}>
            {saving ? "Tworzenie…" : "Utwórz model"}
          </Button>
        </>
      }
    >
      <form id="product-form" onSubmit={create} noValidate className="min-w-0">
        <DetailsSection draft={draft} errors={errors} onChange={update} collapseDisplayOptions />
      </form>
    </WizardFrame>
  );
}
