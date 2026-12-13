import { cn } from "@/lib/utils";

/** Kroki kreatora nowego modelu; `id` trafia do adresu (`?krok=`), więc odświeżenie strony nie gubi miejsca. */
export const WIZARD_STEPS = [
  { id: "dane", label: "Dane" },
  { id: "tlumaczenia", label: "Tłumaczenia" },
  { id: "warianty", label: "Kolory, rozmiary i zdjęcia" },
  { id: "specyfikacja", label: "Specyfikacja" },
] as const;

export type WizardStepId = (typeof WIZARD_STEPS)[number]["id"];

export const wizardStepOf = (value: string | null): WizardStepId | null =>
  WIZARD_STEPS.find((step) => step.id === value)?.id ?? null;

export const wizardHref = (productId: string, step: WizardStepId) => `/admin/products/${productId}?krok=${step}`;

export const wizardProgress = (current: WizardStepId) =>
  `Krok ${WIZARD_STEPS.findIndex((step) => step.id === current) + 1} z ${WIZARD_STEPS.length}`;

/** Lista kroków po lewej. Bez `onSelect` (model jeszcze nie istnieje) dalsze kroki są tylko zapowiedzią. */
export function WizardSteps({
  current,
  notes = {},
  disabled = false,
  onSelect,
}: {
  current: WizardStepId;
  notes?: Partial<Record<WizardStepId, string>>;
  disabled?: boolean;
  onSelect?: (step: WizardStepId) => void;
}) {
  return (
    <nav aria-label="Kroki dodawania modelu" className="sticky top-[calc(var(--header-height)+2rem)] hidden self-start lg:block">
      <ol className="flex flex-col border-l border-line">
        {WIZARD_STEPS.map((step, index) => {
          const active = step.id === current;
          return (
            <li key={step.id}>
              <button
                type="button"
                aria-current={active ? "step" : undefined}
                disabled={disabled || (!active && !onSelect)}
                onClick={() => !active && onSelect?.(step.id)}
                className={cn(
                  "-ml-px flex w-full gap-2 border-l py-2 pl-4 text-left transition-colors",
                  active ? "border-foreground text-foreground" : "border-transparent text-ink-2 enabled:hover:text-foreground disabled:text-ink-3",
                )}
              >
                <span className="tabular">{index + 1}</span>
                <span className="flex flex-col">
                  {step.label}
                  {notes[step.id] && <span className="text-meta text-ink-3">{notes[step.id]}</span>}
                </span>
              </button>
            </li>
          );
        })}
      </ol>
    </nav>
  );
}
