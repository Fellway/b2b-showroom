import type { Metadata, Viewport } from "next";
import type { ReactNode } from "react";
import { AdminProviders } from "@/components/admin/providers";
import { ThemeRoot } from "@/components/theme/theme-root";
import { golos } from "@/fonts";
import "../globals.css";

export const metadata: Metadata = {
  title: { default: "Panel · Fabian's Style", template: "%s · Panel · Fabian's Style" },
  robots: { index: false, follow: false },
  icons: { icon: "/brand/favicon.png", apple: "/pwa/apple-touch-icon.png" },
  // panel instalowany na telefonie otwiera się na zestawieniach (osobny manifest, zakres /admin/)
  manifest: "/admin.webmanifest",
  appleWebApp: { capable: true, title: "FS Panel", statusBarStyle: "default" },
};

export const viewport: Viewport = {
  // motyw urządzenia; własny wybór nadpisuje `src/lib/theme.ts`
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#ffffff" },
    { media: "(prefers-color-scheme: dark)", color: "#111110" },
  ],
  viewportFit: "cover",
};

export default function AdminRootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="pl" className={golos.variable} suppressHydrationWarning>
      <body className="min-h-dvh bg-background text-small">
        <ThemeRoot />
        <AdminProviders>{children}</AdminProviders>
      </body>
    </html>
  );
}
