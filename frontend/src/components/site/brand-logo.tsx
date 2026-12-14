import Image from "next/image";
import { cn } from "@/lib/utils";

/** Logo marki jest czarne na przezroczystym tle; w ciemnym motywie staje się białe (DESIGN.md › Motyw ciemny). */
export function BrandLogo({ alt = "Fabian's Style", priority, className }: { alt?: string; priority?: boolean; className: string }) {
  return (
    <Image
      src="/brand/fabians-style-logo.png"
      alt={alt}
      width={866}
      height={191}
      priority={priority}
      className={cn("w-auto dark:brightness-0 dark:invert", className)}
    />
  );
}
