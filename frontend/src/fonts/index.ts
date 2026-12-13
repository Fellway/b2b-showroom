import localFont from "next/font/local";

/**
 * Golos Text (licencja OFL) z repozytorium, żeby build nie zależał od serwerów Google. Jeden plik zmienny obejmuje
 * łacinę z polskimi i czeskimi znakami oraz cyrylicę; używamy grubości 400 i 500.
 */
export const golos = localFont({
  src: "./GolosText-Variable.ttf",
  weight: "400 900",
  variable: "--font-golos",
  display: "swap",
});
