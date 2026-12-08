import type { Metadata } from "next";
import { Suspense } from "react";
import { EmailTemplatesPage } from "@/components/admin/email-templates/email-templates-page";

export const metadata: Metadata = { title: "E-maile" };

export default function Page() {
  return (
    <Suspense>
      <EmailTemplatesPage />
    </Suspense>
  );
}
