import { getTranslations } from "next-intl/server";
import { Link } from "@/i18n/navigation";
import type { Category } from "@/lib/types";
import { BrandLogo } from "./brand-logo";
import { CategoryNav } from "./category-nav";
import { LocaleSwitcher } from "./locale-switcher";
import { SelectionButton } from "@/components/selection/selection-button";
import { AccountLink } from "@/components/account/account-link";
import { ThemeToggle } from "@/components/theme/theme-toggle";

export async function SiteHeader({ categories }: { categories: Category[] }) {
  const t = await getTranslations("site");
  return (
    <header className="sticky top-0 z-30 border-b border-line bg-background">
      <div className="mx-auto flex h-(--header-height) max-w-[1600px] items-center gap-2 px-5 sm:gap-4 md:gap-8 md:px-8">
        <Link href="/" aria-label={t("home")} className="shrink-0">
          <BrandLogo priority className="h-[26px] md:h-[30px]" />
        </Link>
        <CategoryNav categories={categories} className="hidden lg:flex" />
        <div className="-mr-2 ml-auto flex items-center sm:mr-0 sm:gap-1">
          <LocaleSwitcher />
          <ThemeToggle />
          <AccountLink />
          <SelectionButton />
        </div>
      </div>
      <CategoryNav
        categories={categories}
        className="flex overflow-x-auto border-t border-line px-5 md:px-8 lg:hidden [scrollbar-width:none] [mask-image:linear-gradient(to_right,black_85%,transparent)]"
      />
    </header>
  );
}
