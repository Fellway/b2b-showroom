"use client";

import { useState } from "react";
import { useFlash } from "@/components/admin/ui/flash";
import { adminApi, ApiError } from "@/lib/admin/api";
import { errorMessage } from "@/lib/admin/errors";
import {
  draftFrom,
  hasErrors,
  sameDraft,
  toPayload,
  useProductRefresh,
  validateDraft,
  type AdminProduct,
  type DraftErrors,
  type ProductDraft,
} from "@/lib/admin/product-editor";

export const INVALID_FORM = "Popraw zaznaczone pola.";

/** Kody błędów API, które dotyczą konkretnego pola formularza danych. */
const FIELD_OF_CODE: Record<string, keyof DraftErrors> = {
  "catalog.product.slug-taken": "name",
  "catalog.product.slug": "name",
  "catalog.product.style-code-taken": "styleCode",
  "catalog.product.style-code": "styleCode",
  "i18n.default-language-required": "name",
  "catalog.product.name": "name",
  "pricing.non-positive": "wholesale",
  "pricing.precision": "wholesale",
  "pricing.too-large": "wholesale",
};

export function serverFieldErrors(error: unknown): DraftErrors {
  if (error instanceof ApiError && error.code && FIELD_OF_CODE[error.code]) {
    return { [FIELD_OF_CODE[error.code]]: errorMessage(error) } as DraftErrors;
  }
  return {};
}

/** Dane i tłumaczenia istniejącego modelu: wersja robocza, walidacja i zapis. Wspólne dla edytora i kreatora. */
export function useProductForm(product: AdminProduct) {
  const flash = useFlash();
  const refresh = useProductRefresh(product.id);
  const [baseline, setBaseline] = useState(() => draftFrom(product));
  const [draft, setDraft] = useState(baseline);
  const [syncedVersion, setSyncedVersion] = useState(product.version);
  const [showErrors, setShowErrors] = useState(false);
  const [serverErrors, setServerErrors] = useState<DraftErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const dirty = !sameDraft(draft, baseline);

  // zmiany kolorów, wariantów i zdjęć podbijają wersję modelu — dane formularza pozostają, wzorzec się aktualizuje
  if (syncedVersion !== product.version) {
    setSyncedVersion(product.version);
    const fresh = draftFrom(product);
    setBaseline(fresh);
    if (!dirty) setDraft(fresh);
  }

  const update = (change: (d: ProductDraft) => ProductDraft) => {
    setDraft(change);
    setServerErrors({});
    setFormError(null);
  };

  const discard = () => {
    setDraft(baseline);
    setShowErrors(false);
    setServerErrors({});
    setFormError(null);
  };

  /** Zwraca `true`, gdy zmiany są zapisane. */
  async function save(): Promise<boolean> {
    setShowErrors(true);
    if (hasErrors(validateDraft(draft))) {
      setFormError(INVALID_FORM);
      return false;
    }
    setSaving(true);
    setFormError(null);
    try {
      await adminApi.put(`/products/${product.id}`, toPayload(draft, product.version));
      setBaseline(draft);
      setShowErrors(false);
      flash("Zapisano zmiany");
      await refresh();
      return true;
    } catch (error) {
      setServerErrors(serverFieldErrors(error));
      setFormError(errorMessage(error));
      if (error instanceof ApiError && error.code === "data.concurrent-modification") await refresh();
      return false;
    } finally {
      setSaving(false);
    }
  }

  return {
    baseline,
    draft,
    dirty,
    errors: showErrors ? { ...validateDraft(draft), ...serverErrors } : serverErrors,
    formError,
    saving,
    update,
    discard,
    save,
    refresh,
  };
}
