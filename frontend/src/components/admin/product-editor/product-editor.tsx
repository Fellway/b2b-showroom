"use client";

import { plural } from "@/lib/admin/plural";
import { useQueryClient } from "@tanstack/react-query";
import { ExternalLink } from "lucide-react";
import { useRouter, useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/admin/ui/confirm-dialog";
import { useFlash } from "@/components/admin/ui/flash";
import { PageHeader } from "@/components/admin/ui/page-header";
import { ErrorState, LoadingRows } from "@/components/admin/ui/states";
import { StatusLabel, type ProductStatus } from "@/components/admin/ui/status-label";
import { adminApi, ApiError } from "@/lib/admin/api";
import { LANGUAGES } from "@/lib/admin/dictionaries";
import { errorMessage } from "@/lib/admin/errors";
import {
  isTranslationFilled,
  productKey,
  productListKey,
  useProduct,
  type AdminProduct,
  type StatusTransition,
} from "@/lib/admin/product-editor";
import { ActionBar } from "./action-bar";
import { DetailsSection, TranslationsSection } from "./details-sections";
import { ImagesSection } from "./images-section";
import { NewProduct } from "./new-product";
import { ProductWizard } from "./product-wizard";
import { StepNav, type Step } from "./step-nav";
import { SpecificationSection } from "./specification-section";
import { useProductForm } from "./use-product-form";
import { VariantsSection } from "./variants-section";
import { wizardStepOf } from "./wizard-steps";
import { useUnsavedWarning } from "@/lib/admin/use-unsaved-warning";

const TRANSITIONS: Record<ProductStatus, { transition: StatusTransition; label: string; primary?: boolean }[]> = {
  DRAFT: [
    { transition: "PUBLISH", label: "Publikuj", primary: true },
    { transition: "ARCHIVE", label: "Archiwizuj" },
  ],
  PUBLISHED: [{ transition: "HIDE", label: "Ukryj" }],
  HIDDEN: [
    { transition: "PUBLISH", label: "Publikuj ponownie", primary: true },
    { transition: "ARCHIVE", label: "Archiwizuj" },
  ],
  ARCHIVED: [{ transition: "RESTORE_TO_DRAFT", label: "Przywróć do szkicu" }],
};

const STATUS_DONE: Record<StatusTransition, string> = {
  PUBLISH: "Model opublikowany",
  HIDE: "Model ukryty",
  ARCHIVE: "Model zarchiwizowany",
  RESTORE_TO_DRAFT: "Model przywrócony do szkicu",
};

export function ProductEditor({ productId }: { productId?: string }) {
  if (!productId) return <NewProduct />;
  return <ExistingProductLoader productId={productId} />;
}

function ExistingProductLoader({ productId }: { productId: string }) {
  const wizardStep = wizardStepOf(useSearchParams().get("krok"));
  const product = useProduct(productId);
  if (product.isPending) {
    return (
      <>
        <PageHeader title="Model" back={{ href: "/admin/products", label: "Modele" }} />
        <div className="px-8 py-8">
          <LoadingRows />
        </div>
      </>
    );
  }
  if (product.isError) {
    return (
      <>
        <PageHeader title="Model" back={{ href: "/admin/products", label: "Modele" }} />
        <div className="px-8 py-8">
          <ErrorState message={errorMessage(product.error)} onRetry={() => product.refetch()} />
        </div>
      </>
    );
  }
  // kreator prowadzi tylko przez szkic; opublikowany model otwiera się zawsze w pełnym edytorze
  if (wizardStep && product.data.status === "DRAFT") return <ProductWizard product={product.data} step={wizardStep} />;
  return <ExistingProductEditor product={product.data} />;
}

function ExistingProductEditor({ product }: { product: AdminProduct }) {
  const router = useRouter();
  const client = useQueryClient();
  const flash = useFlash();
  const form = useProductForm(product);
  const { baseline, draft, dirty, errors, formError, saving, update, refresh } = form;
  const [statusPending, setStatusPending] = useState(false);
  const [headerError, setHeaderError] = useState<string | null>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);

  useUnsavedWarning(dirty);

  function save(event: FormEvent) {
    event.preventDefault();
    void form.save();
  }

  async function changeStatus(transition: StatusTransition) {
    setStatusPending(true);
    setHeaderError(null);
    try {
      await adminApi.post(`/products/${product.id}/status`, { transition, version: product.version });
      flash(STATUS_DONE[transition]);
      await refresh();
    } catch (error) {
      setHeaderError(errorMessage(error));
      if (error instanceof ApiError && error.code === "data.concurrent-modification") await refresh();
    } finally {
      setStatusPending(false);
    }
  }

  async function remove() {
    setStatusPending(true);
    try {
      await adminApi.delete(`/products/${product.id}`);
      client.removeQueries({ queryKey: productKey(product.id) });
      void client.invalidateQueries({ queryKey: productListKey });
      flash("Usunięto model");
      router.push("/admin/products");
    } catch (error) {
      setHeaderError(errorMessage(error));
      setConfirmDelete(false);
      setStatusPending(false);
    }
  }

  const missingTranslations = LANGUAGES.filter((l) => l !== "pl" && !isTranslationFilled(draft.translations[l])).length;
  const steps: Step[] = [
    { id: "dane", label: "Dane" },
    {
      id: "tlumaczenia",
      label: "Tłumaczenia",
      note: missingTranslations === 0 ? "komplet" : `brak ${missingTranslations} z 3`,
      attention: missingTranslations > 0,
    },
    {
      id: "warianty",
      label: "Kolory i rozmiary",
      note: product.variants.length === 0 ? "brak wariantów" : plural(product.variants.length, "wariant", "warianty", "wariantów"),
      attention: product.variants.length === 0,
    },
    {
      id: "specyfikacja",
      label: "Specyfikacja",
      note:
        product.specification.composition.length > 0 && product.specification.measurements.length > 0
          ? "skład i wymiary"
          : product.specification.composition.length > 0
            ? "brak wymiarów"
            : "brak składu",
      attention: product.specification.composition.length === 0,
    },
    {
      id: "zdjecia",
      label: "Zdjęcia",
      note: product.images.length === 0 ? "brak zdjęć" : plural(product.images.length, "zdjęcie", "zdjęcia", "zdjęć"),
      attention: product.images.length === 0,
    },
  ];

  const name = baseline.translations.pl.name || "Model bez nazwy";

  return (
    <>
      <PageHeader
        back={{ href: "/admin/products", label: "Modele" }}
        title={name}
        meta={
          <span className="inline-flex items-center gap-3">
            <span className="tabular">{product.styleCode}</span>
            <StatusLabel status={product.status} />
          </span>
        }
        actions={
          <>
            {product.status === "PUBLISHED" && (
              <a
                href={`/p/${product.slug}`}
                target="_blank"
                rel="noopener"
                className="inline-flex h-10 items-center gap-2 px-3 text-ink-2 hover:text-foreground"
              >
                <ExternalLink aria-hidden className="size-4" strokeWidth={1.5} />
                Zobacz w katalogu
              </a>
            )}
            <Button variant="danger" onClick={() => setConfirmDelete(true)} disabled={statusPending}>
              Usuń
            </Button>
            {TRANSITIONS[product.status].map((action) => (
              <Button
                key={action.transition}
                variant={action.primary && !dirty ? "primary" : "secondary"}
                disabled={statusPending || dirty}
                title={dirty ? "Najpierw zapisz lub odrzuć zmiany" : undefined}
                onClick={() => changeStatus(action.transition)}
              >
                {action.label}
              </Button>
            ))}
          </>
        }
      />
      {headerError && (
        <p role="alert" className="border-b border-line px-8 py-3 text-small text-danger">
          {headerError}
        </p>
      )}

      <div className="grid max-w-[1400px] gap-12 px-8 py-8 lg:grid-cols-[180px_minmax(0,1fr)]">
        <StepNav steps={steps} />
        <div className="min-w-0">
          <form id="product-form" onSubmit={save} noValidate>
            <DetailsSection draft={draft} errors={errors} onChange={update} />
            <TranslationsSection draft={draft} errors={errors} onChange={update} />
          </form>
          <VariantsSection product={product} />
          <SpecificationSection key={`${product.id}-${product.version}`} product={product} />
          <ImagesSection product={product} />
        </div>
      </div>

      {(dirty || formError) && (
        <ActionBar message={formError ?? "Niezapisane zmiany w danych lub tłumaczeniach."} error={Boolean(formError)}>
          <Button variant="text" onClick={form.discard} disabled={saving}>
            Odrzuć
          </Button>
          <Button type="submit" form="product-form" disabled={saving}>
            {saving ? "Zapisywanie…" : "Zapisz zmiany"}
          </Button>
        </ActionBar>
      )}

      <ConfirmDialog
        open={confirmDelete}
        onOpenChange={setConfirmDelete}
        title={`Usunąć model „${name}”?`}
        confirmLabel="Usuń model"
        pending={statusPending}
        onConfirm={remove}
      >
        Model zniknie z katalogu i panelu razem z wariantami i zdjęciami. Wysłane już zestawienia zachowują jego dane.
        Jeśli model ma wrócić w przyszłym sezonie, lepiej go zarchiwizować.
      </ConfirmDialog>
    </>
  );
}
