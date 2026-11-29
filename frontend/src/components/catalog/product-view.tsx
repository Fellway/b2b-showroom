"use client";

import Image from "next/image";
import { useSearchParams } from "next/navigation";
import { useLocale, useTranslations } from "next-intl";
import { ArrowLeft, ArrowRight, Check, Minus, Plus } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, usePathname, useRouter } from "@/i18n/navigation";
import { track } from "@/lib/analytics";
import { formatMarkup, formatMoney } from "@/lib/format";
import type { ColorOption, ProductDetail, SalesRepresentative } from "@/lib/types";
import { useHydrated } from "@/lib/use-hydrated";
import { cn } from "@/lib/utils";
import { MAX_LINES, useSelection } from "@/store/selection";
import { RepresentativeContact } from "@/components/site/representative-contact";
import { usePricing } from "@/lib/buyer/api";
import { PriceGate } from "./pricing";
import { CareList, CompositionList, MeasurementsTable, SizeChartTable } from "@/components/specs/product-specs";
import { CARE_GROUP_ORDER } from "@/lib/specs";

export function ProductView({
  product,
  representatives,
}: {
  product: ProductDetail;
  representatives: SalesRepresentative[];
}) {
  const t = useTranslations("product");
  const tSite = useTranslations("site");
  const tSpecs = useTranslations("specs");
  const tSelection = useTranslations("selection");
  const locale = useLocale();
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const hydrated = useHydrated();

  const initialColor =
    product.colors.find((c) => c.code === searchParams.get("color")) ?? product.colors[0];
  const [colorId, setColorId] = useState(initialColor?.id);
  const color = product.colors.find((c) => c.id === colorId) ?? product.colors[0];

  const pricingState = usePricing([product.id]);
  const pricing = pricingState.status === "ready" ? pricingState.byProduct.get(product.id) : undefined;
  const eanByVariant = new Map(pricing?.variants.map((v) => [v.variantId, v.ean]) ?? []);

  const lines = useSelection((s) => s.lines);
  const upsert = useSelection((s) => s.upsert);
  const removeLine = useSelection((s) => s.remove);
  const setDrawerOpen = useSelection((s) => s.setDrawerOpen);

  const saved = lines.find((line) => line.productId === product.id && line.colorId === color?.id);
  const limitReached = !saved && lines.length >= MAX_LINES;

  const [packs, setPacks] = useState(1);
  const [justAdded, setJustAdded] = useState(false);

  // po hydratacji i przy zmianie koloru formularz pokazuje liczbę paczek, która już jest w zestawieniu
  // (stan wyprowadzany podczas renderu zamiast efektu — bez dodatkowego cyklu renderowania)
  const syncKey = `${hydrated}:${color?.id}`;
  const [syncedKey, setSyncedKey] = useState(syncKey);
  if (syncedKey !== syncKey) {
    setSyncedKey(syncKey);
    setPacks(saved?.packs ?? 1);
    setJustAdded(false);
  }

  useEffect(() => {
    track({ type: "PRODUCT_VIEW", language: locale, productId: product.id });
  }, [product.id, locale]);

  if (!color) return null;

  const images = galleryFor(product, color);
  const sizes = color.variants.map((variant) => variant.size);
  const changed = !saved || saved.packs !== packs;

  function chooseColor(next: ColorOption) {
    setColorId(next.id);
    setJustAdded(false);
    const params = new URLSearchParams(searchParams);
    params.set("color", next.code);
    router.replace(`${pathname}?${params}`, { scroll: false });
  }

  /** Pełna rozmiarówka koloru × liczba paczek (D28) — pojedynczych rozmiarów nie wybieramy. */
  function commit() {
    // jedno zdarzenie na rozmiarówkę — statystyki liczą produkty dodawane do wyboru
    if (!saved) track({ type: "SELECTION_ADDED", language: locale, productId: product.id });
    upsert({
      productId: product.id,
      colorId: color.id,
      slug: product.slug,
      styleCode: product.styleCode,
      name: product.name,
      colorName: color.name,
      colorHex: color.hex,
      imageUrl: images[0]?.url ?? null,
      sizes,
      packs,
    });
    setJustAdded(true);
  }

  function removeFromSelection() {
    track({ type: "SELECTION_REMOVED", language: locale, productId: product.id });
    removeLine(product.id, color.id);
    setPacks(1);
    setJustAdded(false);
  }

  return (
    <div className="mx-auto max-w-[1600px] md:px-8 md:pt-8 lg:grid lg:grid-cols-12 lg:gap-12">
      <Gallery images={images} productName={product.name} colorName={color.name} />

      <section className="px-5 pt-6 md:px-0 lg:sticky lg:top-[calc(var(--header-height)+2rem)] lg:col-span-5 lg:self-start lg:pt-0">
        <Link href="/" className="inline-flex items-center gap-1.5 text-small text-ink-3 hover:text-foreground">
          <ArrowLeft aria-hidden className="size-4" strokeWidth={1.5} />
          {t("back")}
        </Link>

        <h1 className="mt-6 text-title font-medium text-balance md:text-[1.75rem] md:leading-[2.25rem]">{product.name}</h1>
        <p className="mt-1 text-small text-ink-3">
          {t("styleCode", { code: product.styleCode })} · {product.category.name}
        </p>

        {/* ceny i EAN tylko dla zalogowanego kupca (D23) — dociągane w przeglądarce */}
        {pricingState.status === "anonymous" ? (
          <PriceGate namespace="product" className="mt-6 sm:flex-col sm:items-start" />
        ) : pricing ? (
          <dl className="tabular mt-6 grid grid-cols-[auto_1fr] items-baseline gap-x-6 gap-y-1.5 border-y border-line py-4 text-small">
            <dt className="text-ink-3">{t("wholesale")}</dt>
            <dd className="text-right text-body font-medium">
              {formatMoney(pricing.price.wholesale, pricing.price.currency, locale)}
            </dd>
            <dt className="text-ink-3">{t("retail")}</dt>
            <dd className="text-right">{formatMoney(pricing.price.retail, pricing.price.currency, locale)}</dd>
            <dt className="text-ink-3">{t("markup")}</dt>
            <dd className="text-right">{formatMarkup(pricing.price.markup, locale)}</dd>
          </dl>
        ) : pricingState.status === "loading" ? (
          <div aria-hidden className="mt-6 flex flex-col gap-2.5 border-y border-line py-4">
            <div className="h-4 w-full bg-well" />
            <div className="h-3.5 w-2/3 bg-well" />
            <div className="h-3.5 w-1/3 bg-well" />
          </div>
        ) : null}

        <fieldset className="mt-6">
          <legend className="text-small">
            <span className="text-ink-3">{t("color")}: </span>
            {color.name}
          </legend>
          <div className="mt-3 flex flex-wrap gap-2">
            {product.colors.map((option) => {
              const active = option.id === color.id;
              const inSelection = lines.some((l) => l.productId === product.id && l.colorId === option.id);
              return (
                <button
                  key={option.id}
                  type="button"
                  aria-pressed={active}
                  aria-label={option.name}
                  title={option.name}
                  onClick={() => chooseColor(option)}
                  className={cn(
                    "relative size-10 border p-1 transition-colors",
                    active ? "border-foreground" : "border-edge hover:border-foreground",
                  )}
                >
                  <span className="block size-full border border-black/10" style={{ backgroundColor: option.hex ?? "transparent" }} />
                  {hydrated && inSelection && (
                    <span aria-hidden className="absolute -right-1 -top-1 size-2.5 rounded-full border-2 border-background bg-foreground" />
                  )}
                </button>
              );
            })}
          </div>
        </fieldset>

        <fieldset className="mt-6">
          <legend className="text-small text-ink-3">{t("sizes")}</legend>
          {/* rozmiary tylko do wglądu: kupiec zamawia całą rozmiarówkę koloru (D28) */}
          <ul className="mt-3 grid grid-cols-6 gap-1.5" aria-label={t("sizes")}>
            {sizes.map((size) => (
              <li
                key={size}
                className="tabular flex h-9 items-center justify-center bg-well text-small text-ink-2"
              >
                {size}
              </li>
            ))}
          </ul>
          <p className="mt-3 text-meta text-ink-3">{t("sizeRunNote")}</p>

          <div className="mt-4 flex flex-wrap items-center justify-between gap-x-4 gap-y-2 border-t border-line pt-4">
            <div className="min-w-0">
              <p className="text-small">{t("packs")}</p>
              <p className="tabular text-meta text-ink-3">
                {t("packInfo", { count: sizes.length, packs, pieces: sizes.length * packs })}
              </p>
            </div>
            <QuantityStepper
              value={packs}
              label={t("packs")}
              min={1}
              onChange={(q) => {
                setJustAdded(false);
                setPacks(Math.max(1, q ?? 1));
              }}
            />
          </div>
        </fieldset>

        {/* na telefonie, gdy kupiec wybrał rozmiary, przycisk przykleja się do dołu ekranu — nie trzeba go szukać pod listą */}
        <div
          className={cn(
            "mt-6 flex flex-col gap-3",
            changed &&
              (saved || packs > 1) &&
              "sticky bottom-0 z-10 -mx-5 border-t border-line bg-background px-5 pb-[max(0.75rem,env(safe-area-inset-bottom))] pt-3 md:static md:mx-0 md:border-0 md:p-0",
          )}
        >
          <button
            type="button"
            onClick={commit}
            disabled={!hydrated || !changed || limitReached || sizes.length === 0}
            className={cn(
              "flex h-12 items-center justify-center gap-2 px-6 text-small font-medium transition-colors",
              "bg-foreground text-background hover:bg-ink-2 disabled:cursor-not-allowed",
              !changed && !justAdded && "disabled:bg-well disabled:text-ink-3",
              limitReached && "disabled:bg-well disabled:text-ink-3",
              justAdded && "disabled:bg-foreground disabled:text-background",
            )}
          >
            {justAdded ? (
              <>
                <Check aria-hidden className="size-4 animate-in zoom-in-50 duration-300" strokeWidth={2} />
                {t("added")}
              </>
            ) : saved ? (
              t("update")
            ) : (
              t("add", { packs })
            )}
          </button>
          {hydrated && limitReached && (
            <p className="text-meta text-ink-3">{tSelection("limit", { max: MAX_LINES })}</p>
          )}
          {hydrated && saved && (
            <p className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 text-meta text-ink-3" aria-live="polite">
              <span className="tabular whitespace-nowrap">{t("inSelection", { packs: saved.packs })}</span>
              <span className="flex shrink-0 items-center gap-4">
                <button
                  type="button"
                  onClick={removeFromSelection}
                  className="underline underline-offset-4 hover:text-foreground"
                >
                  {t("removeFromSelection")}
                </button>
                <button
                  type="button"
                  onClick={() => setDrawerOpen(true)}
                  className="inline-flex items-center gap-1 text-foreground underline underline-offset-4 hover:no-underline"
                >
                  {tSite("selection")}
                  <ArrowRight aria-hidden className="size-3.5" strokeWidth={1.5} />
                </button>
              </span>
            </p>
          )}
        </div>

        <div className="mt-10 flex flex-col divide-y divide-line border-y border-line">
          {product.description && (
            <Detail title={t("description")} open>
              <p className="max-w-[62ch] whitespace-pre-line text-ink-2">{product.description}</p>
            </Detail>
          )}
          {product.measurements && (
            <Detail title={tSpecs("measurements")}>
              <MeasurementsTable table={product.measurements} />
            </Detail>
          )}
          {product.sizeChart && (
            <Detail title={tSpecs("sizeChart")}>
              <SizeChartTable chart={product.sizeChart} />
            </Detail>
          )}
          {product.composition.length > 0 && (
            <Detail title={tSpecs("composition")}>
              <CompositionList parts={product.composition} />
            </Detail>
          )}
          {(CARE_GROUP_ORDER.some((group) => product.care?.[group]) || product.careNote) && (
            <Detail title={tSpecs("care")}>
              <CareList care={product.care ?? {}} note={product.careNote} />
            </Detail>
          )}
          <Detail title={t("codes")}>
            <table className="tabular w-full text-small">
              <thead>
                <tr className="text-left text-meta text-ink-3">
                  <th className="pb-2 font-normal">{t("codesSize")}</th>
                  <th className="pb-2 font-normal">EAN</th>
                  <th className="pb-2 font-normal">SKU</th>
                </tr>
              </thead>
              <tbody>
                {color.variants.map((variant) => (
                  <tr key={variant.id} className="border-t border-line">
                    <td className="py-1.5">{variant.size}</td>
                    <td className={cn("py-1.5", eanByVariant.has(variant.id) ? "select-all" : "text-ink-3")}>
                      {eanByVariant.get(variant.id) ?? (pricingState.status === "anonymous" ? t("eanLocked") : "—")}
                    </td>
                    <td className="py-1.5 text-ink-2">{variant.sku}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Detail>
        </div>

        {representatives.length > 0 && (
          <div className="mt-8 bg-well p-5">
            <p className="text-small text-ink-2">{tSite("footer.contactLead")}</p>
            <div className="mt-4 flex flex-col gap-5">
              {representatives.map((rep) => (
                <RepresentativeContact key={rep.id} representative={rep} />
              ))}
            </div>
          </div>
        )}
      </section>
    </div>
  );
}

function galleryFor(product: ProductDetail, color: ColorOption) {
  const forColor = product.images.filter((image) => image.colorId === color.id || image.colorId === null);
  return forColor.length > 0 ? forColor : product.images;
}

function Gallery({
  images,
  productName,
  colorName,
}: {
  images: ProductDetail["images"];
  productName: string;
  colorName: string;
}) {
  const t = useTranslations("product");
  if (images.length === 0) {
    return <div className="aspect-[2/3] bg-well lg:col-span-7" />;
  }
  return (
    <div
      className={cn(
        "flex snap-x snap-mandatory overflow-x-auto [scrollbar-width:none] lg:col-span-7 lg:grid lg:gap-2 lg:overflow-visible",
        images.length > 1 ? "lg:grid-cols-2" : "lg:grid-cols-1",
      )}
    >
      {images.map((image, index) => (
        <figure
          key={image.id}
          className={cn(
            "relative aspect-[2/3] shrink-0 snap-start bg-well lg:w-auto",
            images.length > 1 ? "w-[86vw] sm:w-[60vw]" : "w-full sm:mx-auto sm:w-[70vw] lg:mx-0 lg:w-full",
            images.length > 1 && index === 0 && images.length % 2 === 1 && "lg:col-span-2 lg:mx-auto lg:w-2/3",
          )}
        >
          <Image
            src={image.url}
            alt={t("image", { name: productName, color: colorName, index: index + 1 })}
            fill
            priority={index < 2}
            sizes="(min-width: 1024px) 30vw, 86vw"
            className="object-cover"
          />
        </figure>
      ))}
    </div>
  );
}

function Detail({ title, open, children }: { title: string; open?: boolean; children: React.ReactNode }) {
  return (
    <details open={open} className="group py-4">
      <summary className="flex cursor-pointer list-none items-center justify-between text-small marker:hidden [&::-webkit-details-marker]:hidden">
        {title}
        <Plus aria-hidden className="size-4 transition-transform duration-300 group-open:rotate-45" strokeWidth={1.5} />
      </summary>
      <div className="pt-3">{children}</div>
    </details>
  );
}

function QuantityStepper({
  value,
  label,
  min = 0,
  onChange,
}: {
  value: number | null | undefined;
  label: string;
  min?: number;
  onChange: (value: number | null) => void;
}) {
  const current = value ?? 0;
  const set = (next: number) => onChange(next <= 0 ? null : Math.min(next, 9999));
  return (
    <div className="flex items-center border border-edge">
      <button
        type="button"
        aria-label={`${label} −`}
        onClick={() => set(current - 1)}
        disabled={current <= min}
        className="flex size-9 items-center justify-center text-ink-2 hover:text-foreground disabled:text-line"
      >
        <Minus aria-hidden className="size-3.5" strokeWidth={1.5} />
      </button>
      <input
        type="number"
        inputMode="numeric"
        min={min}
        max={9999}
        aria-label={label}
        value={value ?? ""}
        placeholder=""
        onChange={(e) => {
          const parsed = Number.parseInt(e.target.value, 10);
          onChange(Number.isFinite(parsed) && parsed > 0 ? Math.min(parsed, 9999) : null);
        }}
        className="tabular h-9 w-12 border-x border-line bg-transparent text-center text-small outline-none [appearance:textfield] focus-visible:bg-well [&::-webkit-inner-spin-button]:appearance-none"
      />
      <button
        type="button"
        aria-label={`${label} +`}
        onClick={() => set(current + 1)}
        className="flex size-9 items-center justify-center text-ink-2 hover:text-foreground"
      >
        <Plus aria-hidden className="size-3.5" strokeWidth={1.5} />
      </button>
    </div>
  );
}
