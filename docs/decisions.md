# Rejestr decyzji

Każda decyzja: **co** postanowiono, **dlaczego** i **co z tego wynika**. Decyzje oznaczone *(użytkownik)* podjął
właściciel projektu — nie zmieniamy ich bez pytania. Pozostałe to decyzje techniczne podjęte w trakcie pracy;
można je rewidować, jeśli zmienią się okoliczności. Nowe decyzje dopisuj na końcu.

---

## D1. Katalog publiczny, bez kont i tokenów dla kupców *(użytkownik, 2026-10-05)*
> **Zmienione przez D23 (2026-11-24):** katalog nadal publiczny, ale ceny i EAN tylko dla zalogowanych, zaakceptowanych kupców.
- **Dlaczego:** najprostsza ścieżka dla kupca; link z tokenem per klient świadomie odłożony.
- **Skutki:** ceny hurtowe są publiczne; ochrona publicznych POST-ów przez rate limiting (D13). Tabela kont dotyczy tylko adminów.

## D2. Ceny tylko na poziomie modelu *(użytkownik, 2026-10-05)*
- Cena hurtowa netto + sugerowana detaliczna brutto (MSRP), waluta PLN (model wspiera ISO 4217). Brak cen per wariant.
  *Zmienione przez D33: tylko cena hurtowa.*

## D3. Tłumaczenia w tabelach `*_translation`, `pl` jako język bazowy *(użytkownik, 2026-10-05)*
- **Dlaczego:** spójność wymuszana kluczami, łatwe dodanie języka, wyszukiwanie per język.
- **Skutki:** każda treść musi mieć `pl`; brakujący język = fallback do `pl` (backend i PDF).

## D4. Niezależność od infrastruktury Empiku *(użytkownik, 2026-10-05 i 2026-10-06)*
- Maven wyłącznie z Maven Central przez `backend/.mvn/settings.xml` (podpięty w `.mvn/maven.config`), osobne repozytorium lokalne `~/.m2/b2b-showroom-repository`, Maven Wrapper 3.9.16.
- Git: lokalna tożsamość `Mateusz Skrzypczyk <mateusz.skrzypczyk@hotmail.com>` (od 2026-11-24; wcześniej adres noreply GitHuba), GitHub: Fellway, repozytorium `Fellway/b2b-showroom` (publiczne). Nigdy maila z Empiku.
- npm: publiczny rejestr (`frontend/.npmrc`), obrazy Dockera z Docker Huba.

## D5. Flyway 11.20.x zamiast domyślnego 11.7 *(użytkownik, 2026-10-05)*
- **Dlaczego:** oficjalne wsparcie PostgreSQL 18 (wcześniej ostrzeżenie przy starcie).

## D6. Architektura heksagonalna z czystą domeną *(użytkownik, 2026-10-05)*
- Domena bez Springa/JPA/Jacksona; encje JPA i mappery w adapterach; granice pilnuje ArchUnit (`HexagonalArchitectureTest`).
- **Skutek techniczny:** identyfikatory nadaje domena (UUIDv7), żeby agregat nie czekał na id z bazy. Migrację V1 przepisano przed wdrożeniem; **od 2026-10-06 V1 traktujemy jako wdrożoną** — zmiany schematu tylko nowymi migracjami.

## D7. Panel: bezstanowy JWT + rotowany refresh token *(użytkownik, 2026-10-05)*
- Access token HS256 15 min tylko w pamięci frontendu; refresh token 14 dni w ciasteczku HttpOnly/Secure/SameSite=Strict (`Path=/api/v1/admin/auth`), w bazie tylko hash SHA-256; ponowne użycie zużytego tokenu unieważnia całą rodzinę (wykrycie kradzieży).
- CSRF dla endpointów auth: nagłówek `X-Requested-With: XMLHttpRequest` (wybrany zamiast sprawdzania Origin, bo reverse proxy przepisuje nagłówki).
- **Skutek dla frontendu:** odświeżanie musi być single-flight (dwa równoległe refresh-e = wylogowanie).

## D8. Frontend i API na jednej domenie *(użytkownik, 2026-10-05)*
- Reverse proxy: `/` → Next.js, `/api` → Spring Boot. Brak CORS, ciasteczka first-party. Lokalnie odwzorowuje to rewrite w `next.config.ts`.

## D9. Hasła: PBKDF2-HMAC-SHA256 (600 000 iteracji) zamiast bcrypt (2026-10-05)
- **Dlaczego:** bcrypt obcina hasło po 72 bajtach, a polityka dopuszcza 12–128 znaków; Argon2 wymagałby BouncyCastle.

## D10. Błędy jako `sealed DomainException` ze stabilnym kodem (2026-10-05)
- API zwraca RFC 9457 Problem Details + `code` (np. `catalog.variant.ean-taken`); frontend tłumaczy po kodzie, nigdy po treści.

## D11. Wariant dostępny w zestawieniu tylko w widocznej kategorii (2026-10-05)
- **Dlaczego:** produkt w ukrytej kategorii jest dla kupca niewidoczny, więc nie może trafić do zestawienia.

## D12. Aplikacja nie wysyła żadnych e-maili *(użytkownik, 2026-10-06)*
> **Zmienione przez D23 (2026-11-24):** dopuszczone wyłącznie e-maile transakcyjne związane z kontem kupca.
> Zestawienia nadal tylko do pobrania — żadnej wysyłki PDF ani marketingu.
- Kupiec tylko pobiera PDF; kontakt z opiekunem przez widoczny e-mail/telefon. Usunięto port mailera, stan wysyłki i endpoint resend (migracja V2).
- **Dlaczego:** zero ryzyka wysyłki spamu z domeny marki przez publiczny endpoint.

## D13. Rate limiting publicznych i wrażliwych POST-ów (2026-10-06)
- Bucket4j w pamięci, klucz = adres klienta (IPv6 per /64), filtr przed Spring Security:
  zestawienia 5/min i 30/h, analityka 60/min, logowanie 10/min i 50/h, refresh 30/min.
- Za proxy: `server.forward-headers-strategy=native` (X-Forwarded-For tylko od zaufanych proxy).
- **Ograniczenie:** jedna instancja; przy skalowaniu potrzebny wspólny backend (Bucket4j JCache/Redis).

## D14. PDF: szablon Thymeleaf → OpenHTMLtoPDF, kompaktowa tabela *(układ: użytkownik, 2026-10-06)*
- A4 poziomo, wiersz na wariant z miniaturą; etykiety w 4 językach; font Noto Sans (OFL).
- Thymeleaf to sam rdzeń (bez widoków MVC) — służy tylko do składania HTML dokumentu z automatycznym escapowaniem.
- Renderer nie pobiera żadnych zasobów zewnętrznych (tylko `data:` URI i fonty z classpath).

## D15. Marka i treści *(użytkownik, 2026-10-06)*
- Marka **Fabian's Style** (odzież damska; wyróżniki: szyte w Polsce, autorski design, atrakcyjna marża). Rynki: PL, potem CZ/UA, EN dla pozostałych; ton profesjonalny i bezpośredni.
- Zdjęcia wygenerowane przez AI są używane na równi ze zdjęciami z sesji, także przy produktach.
- Dane produktów na razie demonstracyjne i oznaczone jako przykładowe (`NEXT_PUBLIC_DEMO_NOTICE`). Nie wymyślamy opinii, nagród, certyfikatów ani składu materiałów.

## D16. Kierunek wizualny: standard kategorii na poziomie COS / Arket *(użytkownik, 2026-10-06)*
- Wybrany zamiast wylosowanych kierunków (m.in. „Stół krojczy”). Biel, czerń logo jako jedyny kolor interfejsu, zdjęcia 2:3, jedna groteska z cyrylicą (Golos Text).
- Ryzyka wskazane przez użytkownika: nie może wyglądać jak sklep detaliczny, arkusz kalkulacyjny ani przekrzykiwać printów.
- System opisuje `DESIGN.md`; przebieg procesu — [design-process.md](design-process.md).

## D17. Panel: „sekcje + pełnoekranowy edytor” *(użytkownik, 2026-10-09)*
- Jedna osoba, często; najczęstsze zadania: nowe modele ze zdjęciami, ceny i ukrywanie, przegląd zestawień, statystyki.
- Tłumaczenia EN/CS/UK przychodzą z zewnątrz i są wklejane → panel pokazuje braki (`missingLanguages` w API).
- Panel po polsku, poza routingiem językowym.

## D18. Desktop teraz, mobile i aplikacja później *(użytkownik, 2026-10-09)*
- Logika wyłącznie w REST API (gotowe pod aplikację mobilną), układy projektowane tak, by dało się je przeskładać.

## D19. Akcje nieodwracalne to tekst, nie kolor (2026-10-09)
- Czerwień (`danger`) wyłącznie dla błędów; „Usuń” jako podkreślony tekst + potwierdzenie z czarnym przyciskiem i konkretnym czasownikiem.
- Krawędzie kontrolek w spoczynku: token `edge` (#8a8782, kontrast 3,6:1 — WCAG 1.4.11).

## D20. Baner zgody na analitykę *(użytkownik, 2026-10-09)*
- Bez zgody zdarzenia w pełni anonimowe — nic nie zapisujemy w przeglądarce. Po zgodzie: losowy identyfikator odwiedzającego (localStorage, odnawiany po 13 mies.) i sesji.
- Równorzędne „Akceptuję / Odrzucam”, nieblokujący, decyzja ważna 12 miesięcy, zmiana z linku w stopce; wycofanie lub wygaśnięcie usuwa identyfikatory.
- Identyfikator nazywamy „losowym”, nie „anonimowym” (jest pseudonimowy — ważne dla świadomej zgody).
- Statystyki liczą unikalnych odwiedzających tylko wśród osób ze zgodą.

## D21. Paczki rozmiarowe: automatyczna pełna rozmiarówka, tylko jako skrót *(użytkownik, 2026-10-09; zastąpione przez D28)*
- Na karcie produktu wiersz „Pełna rozmiarówka (np. 36–46)” z liczbą paczek: jedno kliknięcie dodaje każdy dostępny
  rozmiar koloru w ilości = liczba paczek. Bez konfiguracji w panelu (bez szablonów proporcji typu 1-2-2-1).
- Pojedyncze rozmiary i ilości nadal dostępne — paczka nie jest minimum zamówienia.
- W zestawieniu przy każdym modelu i kolorze „Wszystkie” ustawia jedną ilość dla wszystkich rozmiarów.
- Tylko frontend: zestawienie i PDF już przechowują ilość przy wariancie, więc backend bez zmian.
- **Możliwe rozszerzenie:** szablony proporcji (np. 1-2-2-1) definiowane w panelu.

## D22. Wdrożenie: jeden VPS z Docker Compose, obrazy z GHCR *(użytkownik, 2026-11-24)*
- **Hosting:** jeden serwer VPS, `deploy/compose.yml`: Caddy (automatyczny HTTPS z Let's Encrypt) → frontend
  (Next.js standalone) i backend (Spring Boot) → PostgreSQL 18. Na zewnątrz tylko porty 80/443. Odrzucone: PaaS
  (Railway/Render/Fly.io) — kilkukrotnie droższy przy tej skali, a routing jednej domeny (D8) trzeba by dopasowywać.
- **Pliki na dysku serwera na start** (wolumen `showroom_storage`), kopie razem z bazą (`deploy/backup.sh`, cron).
  Adapter S3 dla portu `FileStorage` dopiero, gdy będzie potrzebny (kilka instancji, brak miejsca).
- **CI/CD:** GitHub Actions — testy backendu i typy/lint/build frontendu przy każdym pushu; na `main` obrazy
  do GitHub Container Registry (`latest` + `sha-<commit>`). Wdrożenie ręcznie na serwerze (`docker compose pull && up -d`),
  wycofanie przez `IMAGE_TAG=sha-…`. Automatyczne wdrożenie po pushu odłożone (wymaga kluczy SSH w sekretach).
- **Domena** jeszcze nie wybrana — `SHOWROOM_DOMAIN` w `deploy/.env`; na próbę `<ip>.sslip.io`.
- Zmienne `NEXT_PUBLIC_*` i rewrite `/api` są wpisywane w obraz frontendu przy buildzie — ustawiane jako
  zmienne repozytorium (Settings → Variables → Actions), zmiana wymaga ponownego zbudowania obrazu.

## D23. Konta kupców: ceny i EAN tylko po zalogowaniu, rejestracja z akceptacją marki *(użytkownik, 2026-11-24)*
> **Zmienione przez D37 (2026-12-10):** EAN usunięty z aplikacji; po zalogowaniu chronione są ceny i zestawienia.

- **Dlaczego:** wymaganie biznesu — ceny hurtowe nie mogą być publiczne (konkurencja, klienci detaliczni).
- **Bez logowania:** katalog dalej publiczny jako wizytówka (zdjęcia, opisy, kolory, rozmiary, kontakt, widoczny
  w wyszukiwarkach), ale **bez cen, bez EAN i bez zestawień PDF**. Ukrywa to **API** (anonimowa
  odpowiedź w ogóle nie zawiera tych pól), nie tylko interfejs; strony z cenami nie trafiają do współdzielonego cache'u.
- **Rejestracja → akceptacja:** kupiec zakłada konto (firma, NIP / numer VAT UE, osoba kontaktowa, e-mail, telefon,
  zgody); konto czeka na zatwierdzenie przez markę w panelu (ADMIN/EDITOR); dopiero zaakceptowane widzi ceny.
- **E-maile transakcyjne dopuszczone** (zmiana D12): potwierdzenie adresu, „konto zaakceptowane/odrzucone”, reset
  hasła, powiadomienie marki o nowym wniosku. Przez zewnętrznego dostawcę SMTP za portem — dostawca do wyboru przy wdrożeniu.
  Ryzyko z D12 (spam z domeny marki przez publiczny endpoint) ograniczamy: rate limiting rejestracji i resetu,
  e-mail tylko na adres, którego dotyczy konto, stałe szablony **bez treści wpisanych przez użytkownika**.
- **Konta kupców osobno od kont panelu:** osobna sesja (ciasteczko, ścieżka), ta sama mechanika co D7/D9
  (rotowany refresh token, PBKDF2, blokada po nieudanych logowaniach).
- **Skutki:** zestawienia przypisane do konta (dane kontaktowe z konta, historia „Moje zestawienia”); model kont
  zostawia miejsce na ceny indywidualne / grupy cenowe w przyszłości.
- **Realizacja techniczna (etap 6a, 2026-11-24):**
  - Konta kupców w module `identity` (nie osobny moduł) — wspólne porty hashowania haseł, generatora tokenów i blokad
    bez łamania reguł ArchUnit; `RefreshToken` uogólniony do `subjectId` (osobne tabele sesji panelu i kupców).
  - Ceny i EAN tylko z `GET /api/v1/buyer/catalog/pricing` (dociągane w przeglądarce), zamiast warunkowego
    serializowania publicznych odpowiedzi — strony katalogu zostają współdzielone i cache'owane, a nie ma ryzyka, że
    strona z cenami trafi do wspólnego cache. Sortowanie po cenie zostaje dostępne publicznie (ujawnia kolejność, nie kwoty).
  - Zestawienia tylko dla zalogowanego kupca (`/api/v1/buyer/line-sheets`), PDF tylko dla właściciela z tokenem
    (wcześniejszy publiczny link z `publicId` usunięty) i dla panelu po id.
  - Logowanie na nieaktywne konto: `403` ze stanem konta dopiero po poprawnym haśle; złe hasło/nieznany e-mail — `401`
    bez rozróżnienia.
  - Brak potwierdzonego adresu blokuje akceptację; link z resetu hasła też potwierdza adres.
  - E-maile: zwykły tekst w 4 językach, wysyłka asynchroniczna po commicie, w dev (`showroom.mail.enabled=false`) tylko log.
  - **Dostawca SMTP: Brevo** *(użytkownik, 2026-11-25)* — darmowy plan (300 maili/dzień), firma z UE, zwykłe SMTP
    (`smtp-relay.brevo.com:587`, STARTTLS), bez zmian w kodzie. Własny serwer pocztowy odrzucony (zablokowany port 25
    na VPS, reputacja IP, utrzymanie). Dopóki nadawcą jest adres z darmowej poczty, Brevo podmienia domenę w „From”
    na `…brevosend.com` — na produkcji potrzebna własna domena z DKIM/DMARC w Brevo (*Senders, Domains*).

## D24. Telefon z numerem kierunkowym i podpowiedź kraju *(użytkownik, 2026-11-25)*
- **Dlaczego:** bez numeru kierunkowego opiekun handlowy nie wie, do jakiego kraju dzwoni.
- Pole telefonu (rejestracja, „Moje konto”) = kraj wybierany z listy z flagą i numerem kierunkowym (wyszukiwanie po
  nazwie, kodzie kraju i numerze) + numer krajowy; zapisujemy postać międzynarodową (`+48 600 111 222`).
  Biblioteki: `libphonenumber-js` (numery kierunkowe, sprawdzenie, czy numer może istnieć), `country-flag-icons`
  (flagi SVG — Windows nie wyświetla emoji flag). Starsze numery bez `+` czytamy jako krajowe w kraju firmy.
- **Podpowiedź kraju** (kraj firmy i numer kierunkowy w rejestracji) bez zewnętrznej geolokalizacji — adres IP nie
  opuszcza serwera: nagłówek kraju od proxy/CDN (`CF-IPCountry`, `X-Country-Code`), potem region z
  `Accept-Language`, na końcu język strony. Kupiec zawsze może zmienić wybór.
- Backend sprawdza telefon jak dotąd (format, min. 6 cyfr) — dokładniejsza walidacja jest po stronie formularza.

## D25. Regulamin, polityka prywatności i rejestr zgód *(użytkownik, 2026-11-25)*
- **Dlaczego:** zbieramy dane firm i osób kontaktowych; RODO (art. 7 ust. 1, art. 5 ust. 2) wymaga, żeby dało się
  wykazać, **którą wersję** dokumentu kupiec zaakceptował — same daty przy koncie (`terms_accepted_at`,
  `privacy_accepted_at`) tego nie dawały, a dokumentów nie było.
- **Dokumenty w panelu, z wersjami** (moduł `legal`): marka edytuje szkic (4 języki, Markdown w ograniczonym
  zakresie, renderowany bez HTML-a) i publikuje go jako kolejną wersję. Opublikowana treść jest niezmienna (także na
  poziomie adaptera), poprzednie wersje zostają publiczne (`/terms?version=…`). Szkic edytuje ADMIN i EDITOR,
  publikuje tylko ADMIN. Publikacja wymaga treści we wszystkich językach.
- **Regulamin ≠ polityka prywatności:** regulamin to umowa — kupiec go *akceptuje*; polityka to obowiązek informacyjny
  (art. 13) — kupiec ją *przyjmuje do wiadomości*. Nowa wersja regulaminu oznaczona jako istotna **blokuje ceny,
  EAN i zestawienia** (także w API — filtr `BuyerTermsGateFilter`, `403 identity.buyer.terms-acceptance-required`),
  dopóki kupiec jej nie zaakceptuje; poprawka redakcyjna nie wymaga ponownej akceptacji. Nowa polityka = pasek
  z informacją („Rozumiem” zapisuje przyjęcie do wiadomości). Pobranie danych i usunięcie konta działają zawsze.
- **Rejestr zgód** (`buyer_consent`, tylko dopisywany): konto, dokument, wersja, data, język, okoliczność
  (rejestracja / nowa wersja) — bez IP i User-Agenta. Rejestracja wysyła identyfikatory wersji pokazanych w formularzu;
  gdy w międzyczasie opublikowano nowszą — `409`, formularz prosi o odświeżenie. Migracja V4 usuwa stare kolumny
  dat; konta sprzed rejestru akceptują obowiązującą wersję przy najbliższym logowaniu (dane wyłącznie deweloperskie).
- **Wzory treści** (PL + EN/CS/UK) w `backend/src/main/resources/legal/templates`, publikowane jako wersja 1 przy pustej
  bazie (`showroom.legal.seed-templates`). Opisują faktyczne działanie aplikacji (dane konta, zestawienia, rejestr,
  sesja, statystyki za zgodą, Brevo jako odbiorca), mają pola w `[nawiasach]` i uwagę o weryfikacji prawnej —
  **przed produkcją treść musi zatwierdzić prawnik marki**. To nie jest porada prawna.
- **Prawa z RODO w „Moim koncie”:** historia zgód, pobranie danych (JSON: konto, zgody, zestawienia — art. 15 i 20),
  usunięcie konta z hasłem (art. 17) + e-mail z potwierdzeniem. Usunięcie (przez kupca albo markę) publikuje zdarzenie
  `BuyerAccountDeleted`; moduł zestawień w tej samej transakcji usuwa z zestawień kupca dane osoby kontaktowej,
  wiadomość i plik PDF — zestawienie zostaje jako ślad oferty (numer, data, pozycje, firma i numer podatkowy).
- Zmienna `NEXT_PUBLIC_PRIVACY_POLICY_URL` usunięta — linki w stopce, banerze zgody i rejestracji prowadzą do `/terms`
  i `/privacy`.
- **Do uzupełnienia przez markę:** dane administratora, okresy przechowywania (konta niepotwierdzone/odrzucone,
  zestawienia, statystyki — dziś bez automatycznego usuwania), dostawca hostingu.

## D26. Wersja mobilna: strona responsywna + PWA *(użytkownik, 2026-11-26)*
- **Dlaczego:** nowi kupcy przychodzą z mediów społecznościowych na telefonie, a marka chce reagować na wnioski
  i zestawienia w biegu. Aplikacja natywna odłożona — jedna baza kodu, bez sklepów z aplikacjami, API jest gotowe,
  gdyby była potrzebna później.
- **Zakres (użytkownik):** część dla kupców dopracowana na telefonie (nagłówek z ikonami konta i zestawienia,
  zawijany wiersz karty produktu, przyklejony przycisk dodania na karcie produktu, safe-area). W panelu wygodne na
  telefonie trzy czynności: **akceptacja kupców, zestawienia (leady), szybkie zmiany modeli** (publikacja / ukrycie,
  cena hurtowa). Edytor modelu, słowniki i statystyki działają, ale zostają projektowane pod komputer.
- **Panel poniżej `lg`:** górny pasek z menu, przyklejony dolny pasek (Zestawienia, Kupcy z licznikiem wniosków,
  Modele, Więcej), pełna nawigacja w wysuwanym panelu; poniżej `md` tabele zestawień, kupców i modeli jako listy
  kart (kontakt z kupcem jednym dotknięciem: Zadzwoń / E-mail).
- **PWA:** dwa manifesty — katalog (`app/manifest.ts`, start `/`) i panel (`public/admin.webmanifest`, start
  `/admin/line-sheets`, zakres `/admin/`), ikony z logotypu w `public/pwa` (zwykłe, maskable, Apple),
  `viewport-fit=cover`. **Bez service workera i trybu offline** — ceny, zestawienia i decyzje zawsze z aktualnego API;
  współczesne przeglądarki nie wymagają service workera do instalacji. Powiadomienia push — ewentualnie później
  (np. o nowym wniosku kupca).
- **Do poprawy, gdy marka dostarczy logo w SVG:** ikony PWA (dziś wygenerowane z rastrowego logotypu).

## D27. Wymiary, skład i pielęgnacja modeli *(użytkownik, 2026-11-27)*
- **Dlaczego:** kupcy hurtowi zamawiają bez przymierzania — potrzebują wymiarów, składu i zasad pielęgnacji,
  a dotychczasowy skład i pielęgnacja były wolnym tekstem wpisywanym osobno w 4 językach.
- **Wymiary — oba rodzaje (użytkownik):**
  - *tabela rozmiarów marki* (wymiary ciała: wzrost, biust, pod biustem, talia, biodra, długość nogi) — jedna na
    kategorię, zakres („84–88”) albo pojedyncza wartość; produkt pokazuje tabelę swojej kategorii albo najbliższego
    przodka; panel → Słowniki → Tabele rozmiarów;
  - *wymiary modelu* (długość, szerokości na płasko, rękaw, nogawka) dla każdego rozmiaru — tylko dla rozmiarów,
    w których model ma wariant (reguła agregatu); wspólne dla kolorów; publicznie tylko rozmiary z aktywnym wariantem.
  - Wartości w cm z dokładnością do 0,1 (zaokrąglane), 0 < x ≤ 500.
- **Skład strukturalnie (użytkownik):** części wyrobu (materiał zasadniczy, podszewka, wstawki), w każdej włókna
  z listy zgodnej z nazwami z rozporządzenia (UE) nr 1007/2011 i udział w % (liczby całkowite, suma 100%, kolejność
  malejąca). Nazwy w 4 językach z komunikatów `specs.*` — panel używa tych samych (`messages/pl.json`).
  Tekstowe pole składu usunięte (migracja V5) — dane były wyłącznie deweloperskie.
- **Pielęgnacja (użytkownik):** po jednym symbolu z pięciu rodzajów (pranie, wybielanie, suszenie w bębnie,
  prasowanie, czyszczenie profesjonalne) z opisem w 4 językach; dotychczasowy tekst pielęgnacji zostaje jako
  „dodatkowa uwaga”. Ikony to własne proste SVG (kształty ogólne) — przed produkcją warto, by marka potwierdziła
  wygląd z wszywką (symbole GINETEX są znakami towarowymi; zawsze pokazujemy obok opis słowny).
- **Widoczność (użytkownik):** publicznie na karcie produktu (to nie są dane handlowe jak ceny); PDF zestawień
  i eksport bez zmian (ewentualnie później).
- **API:** publiczna karta — `composition`, `care`, `careNote`, `measurements`, `sizeChart` (kody, bez tłumaczeń);
  panel — `PUT /admin/products/{id}/specification` (z `version`), `GET/PUT/DELETE /admin/size-charts/{categoryId}`.
- **Dane demonstracyjne:** skład i wymiary modeli celowo niewypełnione w `seed-demo.mjs` (to deklaracje o produkcie,
  które musi podać marka).

## D28. Tylko pełne rozmiarówki w zestawieniu *(użytkownik, 2026-11-29, zmienia D21)*
- **Decyzja:** kupiec nie wybiera pojedynczych rozmiarów. Pozycja zestawienia = model × kolor × liczba paczek; paczka to
  po jednej sztuce każdego aktywnego rozmiaru koloru. Liczba paczek obowiązkowa (1–9999) — ilość nie jest już opcjonalna.
- **Wymuszone w API, nie tylko w UI (użytkownik):** `POST /buyer/line-sheets` przyjmuje
  `{items:[{productId, colorId, packs}]}`; backend sam rozwija pozycję na wszystkie aktywne warianty koloru (port
  katalogu `VariantSnapshotQuery.sizeRuns`) — rozmiar dodany później trafia do rozmiarówki automatycznie, a stary format
  z `variantId` jest odrzucany (`400`). Kolor bez aktywnych wariantów → `catalog.variant.not-selectable`.
- **Limity:** do 50 pozycji (model × kolor) na zestawienie, po rozwinięciu do 600 wariantów (wcześniej 200 wariantów).
- **Zapis bez zmian schematu:** zestawienie nadal przechowuje migawkę każdego wariantu z ilością = liczba paczek, więc
  panel, statystyki i historyczne zestawienia działają jak dotąd.
- **PDF (użytkownik):** wiersz na kolor — rozmiarówka (np. 36–46), paczki, sztuki, cena hurtowa i sugerowana, wartość;
  pod nazwą modelu pary „rozmiar EAN” (od D37: „rozmiar SKU”). SKU zniknęło z PDF (jest na karcie produktu i w panelu). Podsumowanie: pozycje,
  paczki, sztuki, wartość.
- **Frontend:** karta produktu pokazuje rozmiarówkę do wglądu i licznik paczek; szuflada — jedna pozycja na kolor.
  Wybór w przeglądarce w wersji 3 magazynu: stare pozycje (pojedyncze rozmiary) łączone w rozmiarówki koloru,
  liczba paczek = największa podana ilość.
- **Analityka:** `SELECTION_ADDED/REMOVED` jedno zdarzenie na rozmiarówkę (bez `variantId`).

## D29. Monitoring w Grafana Cloud (plan darmowy) przez Grafana Alloy *(użytkownik, 2026-11-29)*
- **Decyzja:** metryki, logi, dashboard i alerty w Grafana Cloud Free; na serwerze tylko agent Grafana Alloy
  (usługa `alloy`, profil Compose `monitoring` — opcjonalny, wdrożenie działa bez niego). Szczegóły: `docs/monitoring.md`.
- **Odrzucone:** własna Grafana + Prometheus + Loki na Mikrusie — za mało RAM i dysku (4 GB / 10 GB dzielone z aplikacją),
  a monitoring padałby razem z serwerem.
- **Metryki backendu:** Micrometer + `micrometer-registry-prometheus`, `/actuator/prometheus`. Endpoint otwarty w Spring
  Security, ale nieosiągalny z internetu (Caddy przekazuje do backendu tylko `/api/*`, port 8080 niewystawiony).
  Czasy odpowiedzi jako kilka progów SLO zamiast pełnego histogramu (mało serii w darmowym limicie); własna metryka
  czasu generowania PDF (`showroom.linesheet.pdf.render`) w adapterze PDF — aplikacja i domena bez Micrometera.
- **Prywatność:** logi przed wysłaniem maskowane na serwerze (IP → `[ip]`, e-mail → `[email]`) — zgodnie z zasadą „bez
  IP”; stack w regionie UE; klucz z uprawnieniami tylko do zapisu.
- **Alerty** w formacie Prometheus (`deploy/monitoring/alerts.yml`), dashboard JSON — oba w repozytorium i sprawdzane
  w CI (promtool, `alloy fmt`, `docker compose config`). Dostępność z zewnątrz: Synthetic Monitoring w Grafana Cloud.
- **Ryzyko:** Alloy ma dostęp do gniazda Dockera (logi kontenerów) — tylko oficjalny obraz z przypiętą wersją.

## D30. Mikrus za Cloudflare: Origin Certificate i Authenticated Origin Pulls *(użytkownik, 2026-11-30)*
- **Dlaczego:** Mikrus (kontener LXC) nie ma własnego IPv4 ani portów 80/443 na IPv4 — ma adres IPv6 i kilka
  przekierowanych portów na wspólnym IPv4. Let's Encrypt i ruch klientów z samym IPv4 nie zadziałają bez pośrednika.
- **Decyzja:** domena w Cloudflare (rekord AAAA z proxy), Cloudflare łączy się z serwerem po IPv6 na :443. Drugi
  wariant Caddy (`deploy/Caddyfile.cloudflare`, wybór `CADDYFILE` w `deploy/.env`); wspólny routing w `showroom.caddy`.
  Zwykły wariant (Let's Encrypt) zostaje dla serwera z własnym adresem.
- **TLS na całej trasie:** tryb „Full (strict)” z certyfikatem Cloudflare Origin (15 lat, tylko dla Cloudflare).
  Odrzucony tryb „Flexible” z instrukcji Mikrusa — hasła i dane kupców szłyby otwartym tekstem od Cloudflare do serwera.
- **Adres klienta:** rate limiting (D13) musi widzieć prawdziwego klienta, nie Cloudflare. Caddy bierze go z
  `CF-Connecting-IP` i przekazuje dalej w `X-Forwarded-For`. Nagłówkowi można ufać, bo Caddy wymaga certyfikatu klienta
  Cloudflare (**Authenticated Origin Pulls**, mTLS) — bezpośrednie połączenie z adresem IPv6 serwera jest odrzucane
  w TLS. Lista adresów Cloudflare w `trusted_proxies` nie wystarczyłaby: przez docker-proxy Caddy widzi adres bramy
  Dockera. W obu wariantach Caddy zawsze nadpisuje `X-Forwarded-For` (nagłówek od klienta jest pomijany).
- **Odrzucone:** darmowe subdomeny Mikrusa (`*.wykr.es`, `*.mikrus.cloud`) jako adres produkcyjny — brak własnej marki
  w adresie i brak udokumentowanego nagłówka z adresem klienta (rate limiting liczyłby wszystkich jako jednego).
  Cloudflare Tunnel (`cloudflared`) — kolejny kontener i RAM, a IPv6 wystarcza.
- **Ustawienia Cloudflare** (lista w `docs/deployment.md`): Always Use HTTPS, wyłączone Email Address Obfuscation
  i Rocket Loader (zmieniają HTML renderowany przez Next.js), bez „Cache Everything” (strony z cenami są dynamiczne).
- **Prywatność:** Cloudflare (USA, Data Privacy Framework) i Mikrus (serwery Hetzner w Finlandii) to podmioty
  przetwarzające dane kupców — do polityki prywatności i umów powierzenia.

## D31. Automatyczne wdrożenie z GitHub Actions przez SSH *(użytkownik, 2026-11-30)*
- **Decyzja:** po zielonych testach i zbudowaniu obrazów job `deploy` w `ci.yml` łączy się z serwerem przez SSH
  i uruchamia `deploy/update.sh` z tagiem `sha-<commit>` oraz archiwum `deploy/` z tego commita. Wdrażane jest
  tylko to, co przeszło testy, i zawsze dokładnie ten commit (nie `latest`).
- **Odrzucone:** „GitHub Deploy” z panelu Mikrusa — uruchamia się od razu po pushu, zanim CI zbuduje obrazy
  (serwer pobrałby poprzednią wersję) i niezależnie od wyniku testów.
- **Bezpieczeństwo:** osobny klucz ed25519 tylko do wdrożeń (sekret GitHuba), w `authorized_keys` z `restrict`
  i `command=` — klucz nie daje powłoki; skrypt przyjmuje wyłącznie `deploy sha-<hex>`. Klucze serwera przypięte
  w `DEPLOY_KNOWN_HOSTS` (`StrictHostKeyChecking=yes`). Logowanie hasłem do SSH na serwerze wyłączone.
- **Bezpieczne wdrożenie:** przed każdym wdrożeniem kopia bazy i plików (migracje Flyway są tylko „w przód”);
  `docker compose up --wait` — job czerwony, gdy usługi nie są zdrowe; niekompletne `.env`/certyfikaty = wdrożenie
  pominięte bez błędu (automat może być włączony przed pierwszym startem). Wyłączenie: usunąć zmienną `DEPLOY_HOST`.
- **Pliki `deploy/` zawsze z LF** (`.gitattributes`) — serwer czyta je w Linuksie, a `git archive` na Windows
  zamieniałby końce linii na CRLF.

## D32. Pokaz bez domeny na subdomenie Mikrusa *(użytkownik, 2026-11-30)*
- **Decyzja:** zanim marka ma domenę, aplikacja działa pod `olga441-80.mikrus.cloud` — trzeci wariant Caddy
  (`Caddyfile.mikrus-cloud`): HTTPS u Mikrusa, Caddy po HTTP na :80, adres klienta z `CF-Connecting-IP`
  (sprawdzone: proxy Mikrusa stoi za Cloudflare i przekazuje ten nagłówek).
- **Tylko pokaz:** bez mTLS nagłówek adresu da się podrobić, omijając proxy (limity zapytań) — dlatego nie dla
  prawdziwych kupców. Produkcja: własna domena i D30. E-maile można wyłączyć (`SHOWROOM_MAIL_ENABLED=false`),
  wtedy `SMTP_HOST` nie jest wymagany (sprawdza `update.sh`).
- **Odrzucone:** `*.wykr.es` (tylko porty z puli IPv4; test zwrócił błąd 500).

## D33. Tylko cena hurtowa — bez sugerowanej ceny detalicznej *(użytkownik, 2026-11-30, zmienia D1)*
- **Decyzja:** marka nie pokazuje sugerowanej ceny detalicznej (MSRP/RRP) ani mnożnika — kupiec widzi wyłącznie
  cenę hurtową netto. Usunięte całkowicie, nie tylko ukryte (użytkownik): migracja V6 usuwa `retail_price`
  z `product` i z migawek `line_sheet_item`; `Pricing` ma tylko cenę hurtową i walutę.
- **API:** `price` = `{wholesale, currency}` (bez `retail` i `markup`); panel nie przyjmuje `retailPrice`
  (nieznane pole jest ignorowane). PDF: bez kolumny ceny detalicznej, nota „Ceny hurtowe są cenami netto”.
- **Regulamin:** wzory w 4 językach bez wzmianki o cenach detalicznych. Opublikowana wersja w bazie jest niezmienna —
  na serwerze trzeba opublikować nową wersję w panelu (Dokumenty prawne); zmiana nieistotna, nie blokuje kupców.
- Wcześniej wygenerowane pliki PDF zostają bez zmian (z ceną detaliczną z chwili generowania).

## D34. Edytowalne treści e-maili transakcyjnych w panelu *(użytkownik, 2026-12-08, uzupełnia D23)*
- **Decyzja:** 7 e-maili kont kupców (potwierdzenie adresu, konto już istnieje, akceptacja, odrzucenie, reset hasła,
  konto usunięte, powiadomienie marki o nowym wniosku) ma treść edytowalną w panelu (**E-maile**, `/admin/emails`)
  w każdym języku, w którym wychodzi (kupcy: pl/en/cs/uk; powiadomienie marki: tylko pl). Zestaw wiadomości i moment
  ich wysyłki nadal ustala kod.
- **Pola zamiast HTML-a:** marka edytuje temat, nagłówek, akapity, tekst przycisku i uwagę pod przyciskiem — zwykły
  tekst, escapowany przy renderowaniu (Thymeleaf `th:text`). Układ, link przycisku (z tokenem) i stopkę wstawia
  serwer; temat i pola jednowierszowe nie mogą zawierać nowych linii.
- **Zmienne (użytkownik):** tylko wartości aplikacji — `{brand}` (z `showroom.brand.name`) i `{validity}` (czas
  ważności linku, tylko w potwierdzeniu adresu i resecie hasła). Żadnych danych wpisanych przez kupca (np. nazwy
  firmy) — zasada z D23 bez zmian. Niedozwolona zmienna → `400 identity.email-template.variable`.
- **Wzory i bez historii (użytkownik):** domyślne treści są w kodzie (`EmailTemplateDefaults`); w bazie (migracja V7,
  `email_template` + `email_template_text`) tylko własne treści marki. „Przywróć wzór” usuwa własną treść w danym
  języku. Bez wersjonowania — `version` tylko do optymistycznego blokowania. Awaria odczytu treści → wychodzi wzór
  (np. reset hasła nie może przepaść).
- **Uprawnienia (użytkownik):** ADMIN zmienia treść, przywraca wzór i wysyła test; EDITOR widzi treść i podgląd.
  Wiadomość testowa idzie wyłącznie na adres zalogowanego członka zespołu (temat z `[TEST]`, przykładowy token),
  limit 5/min i 20/h; podgląd 120/min.
- **Wygląd:** jeden szablon HTML (`mail/templates/transactional.html`) — układ tabelowy ze stylami inline (Outlook,
  Gmail, Apple Mail), tylko wersja jasna, kanon DESIGN.md (biel, czerń, ciepłoszary podkład, kwadratowy czarny
  przycisk). Nazwa marki jako wordmark albo logo z `SHOWROOM_MAIL_LOGO_URL` (publiczny adres https); w stopce
  `showroom.brand.website/email`. Wiadomość wychodzi jako `multipart/alternative` (tekst + HTML).

## D35. Zasady pisania kodu: heksagonalna, KISS, DRY, SOLID *(użytkownik, 2026-12-08)*
- **Decyzja:** obowiązujące zasady zebrane w `docs/coding-guidelines.md` (skrót w `CLAUDE.md`): architektura
  heksagonalna dla każdej nowej funkcji, KISS + YAGNI, DRY rozumiane jako „jedna wiedza w jednym miejscu” z regułą
  trzech, SOLID w odniesieniu do portów i adapterów, codzienne zasady czystego kodu i lista kontrolna przed commitem.
- **Dlaczego tak, a nie „DRY za wszelką cenę”:** przedwczesna abstrakcja jest droższa od chwilowej duplikacji; przy
  konflikcie zasad wygrywa czytelność i prostota, a wyjątek opisujemy w komentarzu albo w decyzji.
- **Źródła:** R. C. Martin (*Clean Code*, SOLID), M. Fowler (*Refactoring*, reguła trzech), AWS Prescriptive Guidance
  (hexagonal architecture) — lista w `docs/coding-guidelines.md`.

## D36. Uwagi z testów: teksty bez „—”, adres modelu z nazwy, oznaczenia pól *(użytkownik, 2026-12-10)*
- **Bez myślnika „—” w tekstach dla ludzi** (interfejs w 4 językach, panel, e-maile, PDF): zdradza teksty pisane
  przez AI. Zamiast niego kropka i nowe zdanie, dwukropek, przecinek albo nawias; w tytułach i tematach e-maili
  „|” (np. „Potwierdź adres e-mail | Fabian's Style B2B”); pusta wartość w tabelach to „-”. Komentarze w kodzie
  mogą go zawierać. Zakresy liczb zostają z półpauzą („36–46”).
- **Adres modelu w katalogu z nazwy:** formularz nie ma pola adresu. Serwer tworzy go z polskiej nazwy
  (`ProductSlug`, bez znaków diakrytycznych); powtórzona nazwa dostaje kolejny numer (`-2`, `-3`…, użytkownik).
  Przy zmianie danych modelu adres zostaje, żeby linki, które kupcy już mają, działały. API nadal przyjmuje
  jawny `slug` (np. przy imporcie).
- **Pola formularzy oznaczone słowem** „wymagane” / „opcjonalne” (`Field requirement`), tłumaczenia modelu są
  opcjonalne (bez nich katalog pokazuje tekst polski).
- **Po zalogowaniu kupiec wraca do katalogu** (albo na stronę z `?next`), nie do „Mojego konta”.
- **Metryka e-maili** `showroom.mail.sent` (szablon, wynik) w Grafanie z alertem `BledyWysylkiEmaili` (D29).
- **Odłożone:** automatyczne tłumaczenia (wymagają zewnętrznej usługi, np. DeepL API Free, decyzja użytkownika).
  Nadawca e-maili z domeny marki wymaga własnej domeny uwierzytelnionej w Brevo (SPF/DKIM); do tego czasu Brevo
  podmienia adres nadawcy z darmowej skrzynki na swój (`…@…brevosend.com`), a wiadomości trafiają do spamu.

## D37. Bez kodów EAN; kolejność rozmiarów z ich oznaczeń *(użytkownik, 2026-12-10)*
- **Bez EAN (zmienia D23 i D28 w części o EAN):** marka nie używa kodów EAN, wariant identyfikuje wyłącznie SKU
  (globalnie unikalne). Migracja V8 usuwa kolumnę `ean` z `product_variant` (z unikalnością i kontrolą GTIN)
  i z migawek `line_sheet_item`; znika walidacja GTIN w domenie i w panelu, kod `catalog.variant.ean-taken`
  i pole `ean` z API (panel, `/buyer/catalog/pricing`). Karta produktu pokazuje pary „rozmiar SKU” wszystkim,
  PDF zestawienia zamiast par „rozmiar EAN” ma pary „rozmiar SKU”. Wcześniej wygenerowane pliki PDF zostają bez zmian.
  Ceny i zestawienia nadal tylko dla zalogowanych kupców (D23).
- **Automatyczna kolejność rozmiarów (zamiast ręcznego numeru):** użytkownik nie rozumiał kolumny „Kolejność”
  w słowniku rozmiarów. Porządek wyznacza `SizeOrder` w domenie z samego oznaczenia: rozmiary liczbowe rosnąco
  (34, 36, 36,5…), potem literowe (XXS, XS, S, M, L, XL, XXL/2XL, 3XL…), na końcu pozostałe alfabetycznie.
  Obowiązuje w panelu, katalogu, filtrach i PDF; API zwraca listę rozmiarów już posortowaną. Migracja V8 usuwa
  `size.sort_order`.

## D38. Font interfejsu w repozytorium *(użytkownik, 2026-12-13)*
- **Decyzja:** Golos Text (licencja OFL) leży w `frontend/src/fonts/` i ładuje go `next/font/local`, jedna definicja
  dla katalogu i panelu. Wcześniej `next/font/google` pobierał pliki z Google przy każdym buildzie i 2026-12-12 dwa razy
  przerwał przez to CI (w tym wdrożenie).
- **Jeden plik zmienny TTF zamiast czterech podzbiorów woff2:** po kompresji przez Caddy ok. 94 KB wobec 97 KB
  wcześniej, więc konwersja i dzielenie na podzbiory nic by nie dały.

## D39. Opisy i tłumaczenia modeli przez Claude API *(użytkownik, 2026-12-13)*
- **Decyzja:** w edytorze modelu „Wygeneruj opis” pisze opis ze słów kluczowych po polsku i od razu tłumaczy go
  z nazwą na en/cs/uk, a „Przetłumacz z polskiego” tłumaczy teksty napisane ręcznie. Zastępuje odłożony pomysł
  z DeepL (D36).
- **Człowiek zatwierdza:** API niczego nie zapisuje, teksty trafiają do formularza, można je poprawić albo cofnąć.
  Polecenie zabrania dopisywania faktów (skład, certyfikaty, wymiary) i myślników (D36); myślniki dodatkowo usuwa
  `ProductCopyService`.
- **Klucz API, nie subskrypcja:** plany Pro/Max są do osobistego użytku, aplikacja płaci za zużycie z konta Claude
  Console. `ANTHROPIC_API_KEY` tylko w `.env`; bez niego funkcja jest ukryta. Limit wydatków ustawia się w Console,
  limit zapytań to 10/min i 100/h.
- **Model `claude-haiku-5-5`** *(użytkownik, 2026-12-13; pierwsza wersja używała Opusa 5.5)*: najtańszy, szacunkowo ok.
  0,002 USD za komplet w 4 językach. Wysiłek `high`, żeby mały model trzymał się faktów. Zmiana modelu:
  `showroom.ai.model` w `application.yml`. Jedno zapytanie ze strukturą JSON (structured outputs), więc wszystkie
  języki mówią to samo. Odmowa filtra bezpieczeństwa wraca jako `catalog.copy.refused` (Haiku nie ma modelu zapasowego w API).
- **Dane:** do Anthropic trafiają tylko nazwa, kategoria, słowa kluczowe, opis i uwaga o pielęgnacji, nigdy dane kupców.
- **Architektura:** port `ProductCopywriter` w `catalog`, adapter `adapter/out/ai` (oficjalne SDK); błąd usługi to
  `ExternalServiceException` → 503. Dwie próby po 45 s, bo Cloudflare zrywa żądanie po 100 s.

## D40. Nowy model krok po kroku *(użytkownik, 2026-12-13)*
- **Decyzja:** dodawanie modelu to kreator: 1. Dane → „Utwórz model”, 2. Tłumaczenia, 3. Kolory, rozmiary i zdjęcia,
  4. Specyfikacja i publikacja. Edycja istniejącego modelu zostaje na jednej stronie (D17).
- **Dlaczego:** jedna długa strona przytłaczała liczbą pól; tylko dane są potrzebne, żeby model powstał.
- **Skutki:** szkic powstaje po pierwszym kroku, więc przerwanie pracy niczego nie gubi. Krok jest w adresie (`?krok=`)
  i działa odświeżanie oraz „Wstecz”. Przejście do innego kroku zapisuje dane i tłumaczenia, a kolejne kroki są
  zamontowane i ukryte, więc nie przerywa to wysyłania zdjęć. Kreator działa tylko dla szkicu; bez zmian w API.

## D41. Motyw ciemny *(użytkownik, 2026-12-14)*
- **Decyzja:** katalog i panel mają motyw ciemny. Bez własnego wyboru obowiązuje ustawienie urządzenia; przełącznik
  (słońce / księżyc) jest w nagłówku katalogu i w menu panelu. PDF, e-maile i wydruk zostają jasne.
- **Jak:** ciemny motyw podmienia tylko wartości tokenów w `globals.css`, komponenty się nie zmieniają. Skrypt na początku
  `<body>` ustawia `data-theme` przed pierwszym malowaniem, więc strona nie miga, a strony statyczne zostają wspólne.
- **Zapis w przeglądarce:** `fs-theme` tylko wtedy, gdy wybór różni się od urządzenia (niezbędne, bez zgody). Wzory
  polityki prywatności już go wymieniają; opublikowaną wersję trzeba uzupełnić w panelu.
