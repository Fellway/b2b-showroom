import type { ComponentProps, ReactNode } from "react";
import { PageHeader } from "@/components/admin/ui/page-header";
import { ActionBar } from "./action-bar";
import { wizardProgress, WizardSteps } from "./wizard-steps";

/** Wspólny układ kroków kreatora: nagłówek z postępem, lista kroków, treść i pasek akcji zawsze na dole okna. */
export function WizardFrame({
  title,
  steps,
  message,
  error,
  actions,
  children,
}: {
  title: string;
  steps: ComponentProps<typeof WizardSteps>;
  message: string;
  error: string | null;
  actions: ReactNode;
  children: ReactNode;
}) {
  return (
    <div className="flex flex-col lg:min-h-dvh">
      <PageHeader back={{ href: "/admin/products", label: "Modele" }} title={title} meta={wizardProgress(steps.current)} />
      <div className="grid w-full max-w-[1400px] flex-1 gap-12 px-5 py-6 md:px-8 md:py-8 lg:grid-cols-[180px_minmax(0,1fr)]">
        <WizardSteps {...steps} />
        {children}
      </div>
      <ActionBar message={error ?? message} error={error !== null}>
        {actions}
      </ActionBar>
    </div>
  );
}
