import type { Metadata } from "next";
import { Suspense } from "react";
import { SizeChartsView } from "@/components/admin/dictionaries/size-charts-view";

export const metadata: Metadata = { title: "Tabele rozmiarów" };

export default function Page() {
  return (
    <Suspense>
      <SizeChartsView />
    </Suspense>
  );
}
