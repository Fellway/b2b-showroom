# B2B Showroom — kontekst projektu

Interaktywna wizytówka i katalog B2B marki odzieży damskiej **fabian's style** (produkcja w Polsce, autorski design).
Kontekst produktowy dla projektowania UI (użytkownicy, sytuacje, pozycjonowanie, zasady): [`PRODUCT.md`](PRODUCT.md). **To NIE jest sklep**: brak koszyka, płatności i stanów
magazynowych. Klient hurtowy przegląda katalog/lookbook, zaznacza warianty i generuje spersonalizowane
zestawienie PDF (line sheet) do pobrania, oraz kontaktuje się z opiekunem handlowym (widoczny e-mail/telefon).
**Aplikacja nie wysyła zestawień ani marketingu e-mailem** — od D23 tylko e-maile transakcyjne kont kupców.

Projekt prywatny, **całkowicie niezależny od Empiku** — patrz „Środowisko”.

Pełna dokumentacja: [`docs/`](docs/README.md) — **decyzje i ich uzasadnienia** (`docs/decisions.md`), architektura
i przepływy, praca deweloperska i pułapki środowiska, status i plan (`docs/roadmap.md`), proces projektowy.
Szczegóły techniczne, tabela API i uruchomienie: [`backend/README.md`](backend/README.md), [`frontend/README.md`](frontend/README.md).

**Utrzymanie wiedzy:** nowa decyzja → `docs/decisions.md`; zmiana statusu lub planu → `docs/roadmap.md` i tabela
etapów niżej; zmiana systemu wizualnego → `DESIGN.md`. Po zakończeniu etapu zaktualizuj dokumentację w tym samym commicie.

## Plan etapów

| Etap | Zakres | Status |
|---|---|---|
| 1 | Model danych PostgreSQL + Flyway | ✅ |
| 2 | Backend heksagonalny, REST API (katalog, panel, zestawienia, analityka), JWT | ✅ 232 testy |
| 3 | Adapter PDF (Thymeleaf → HTML → OpenHTMLtoPDF), usunięcie wysyłki e-mail (migracja V2), rate limiting | ✅ 258 testów |
| 4a | Frontend: publiczny katalog, karta produktu, zestawienie PDF, kontakt (Impeccable: kanon na poziomie COS / Arket) | ✅ |
| 4b | Frontend: panel administracyjny (`/admin`: modele, słowniki, zestawienia, statystyki, opiekunowie, konta) | ✅ |
| 5 | Wdrożenie: Dockerfile'e, `deploy/` (VPS + Compose + Caddy, kopie), GitHub Actions + obrazy w GHCR (`docs/deployment.md`), wariant Mikrus za Cloudflare (D30), automatyczne wdrożenie przez SSH (D31) | 🟡 serwer gotowy, czeka na domenę, Cloudflare i `.env` |
| 6a | Konta kupców — backend (D23): rejestracja + akceptacja, ceny/PDF tylko po zalogowaniu, e-maile transakcyjne (migracja V3) | ✅ |
| 6b | Konta kupców — frontend: logowanie/rejestracja, ceny z `/api/v1/buyer/catalog/pricing`, „Moje zestawienia”, panel „Kupcy” | ✅ |
| — | Regulamin i polityka prywatności z wersjami (moduł `legal`, migracja V4), rejestr zgód, brama regulaminu, eksport danych i usunięcie konta (D25) | ✅ — treść do weryfikacji prawnej |
| — | Wersja mobilna: katalog na telefonie, panel (kupcy, zestawienia, szybkie zmiany modeli) z dolnym paskiem, PWA (D26) | ✅ |
| — | Tabele rozmiarów marki (na kategorię), wymiary modeli, skład strukturalny i symbole pielęgnacji (D27, migracja V5) | ✅ |
| — | Zestawienia tylko z pełnych rozmiarówek: model × kolor × paczki, PDF z wierszem na kolor (D28) | ✅ |
| — | Monitoring: Grafana Cloud (Free) przez Alloy, metryki Micrometer, logi z maskowaniem IP/e-mail, alerty (D29, `docs/monitoring.md`); pamięć serwera z crona (`host-metrics.sh`, LXC) | ✅ włączone 2026-12-10 |
| — | E-maile kont kupców: wygląd marki (HTML + tekst), treść edytowalna per język w panelu „E-maile” z podglądem i testem (D34, migracja V7) | ✅ |
| — | Bez kodów EAN (tylko SKU) i automatyczna kolejność rozmiarów (D37, migracja V8) | ✅ |
| — | Opisy modeli ze słów kluczowych i tłumaczenia przez Claude API, zatwierdzane w formularzu (D39) | ✅ wymaga `ANTHROPIC_API_KEY` |
| — | Dodawanie modelu krok po kroku: dane, tłumaczenia, kolory/rozmiary/zdjęcia, specyfikacja (D40) | ✅ |
| — | Motyw ciemny: katalog i panel, domyślnie według urządzenia, przełącznik w nagłówku i menu panelu (D41) | ✅ |

Pracujemy etapami — nie piszemy całego systemu naraz. Przed startem etapu zadajemy pytania doprecyzowujące,
jeśli decyzja zmienia kształt rozwiązania.

## Założenia biznesowe (decyzje użytkownika)

- **Dostęp klientów (D23, zmienia D1):** katalog publiczny jako wizytówka, ale **ceny i zestawienia PDF tylko dla zalogowanych kupców**. Rejestracja (firma, NIP/VAT UE, kontakt, zgody) → akceptacja przez markę w panelu. Ukrywa API, nie tylko UI. Konta kupców osobno od kont panelu.
- **E-maile (D23, zmienia D12; D34):** wyłącznie transakcyjne dla kont kupców (potwierdzenie adresu, akceptacja, reset hasła, powiadomienie marki) — bez treści od kupca; zestawienia nadal tylko do pobrania. Treść (pola strukturalne, bez HTML-a, zmienne tylko `{brand}`/`{validity}`) edytuje ADMIN w panelu, EDITOR ma podgląd; brak własnej treści = wzór z kodu.
- **Panel administracyjny:** zabezpieczony; role `ADMIN` (wszystko + konta) i `EDITOR` (katalog, treści, zestawienia, analityka).
- **Struktura produktu (D37):** Produkt → Kolor → Rozmiar → wariant z SKU (globalnie unikalne). Marka nie używa kodów EAN. Kolejność rozmiarów wynika z oznaczeń (`SizeOrder`: liczby rosnąco, potem XS…XXL, reszta alfabetycznie), bez ręcznego numeru.
- **Ceny tylko na poziomie produktu (D33):** wyłącznie hurtowa netto — bez sugerowanej ceny detalicznej i mnożnika (usunięte z bazy migracją V6). Waluta PLN na start (model wspiera ISO 4217).
- **Cykl życia produktu:** `DRAFT` → `PUBLISHED` ⇄ `HIDDEN`, `ARCHIVED` (przywracany do `DRAFT`). Publikacja wymaga ≥1 aktywnego wariantu i opublikowany produkt zawsze go zachowuje. Usunięcie jest trwałe — historyczne zestawienia zachowują migawki.
- **Specyfikacja modelu (D27):** skład = włókna (nazwy wg rozporządzenia UE 1007/2011) z % per część wyrobu, suma 100%; po jednym symbolu pielęgnacji z 5 rodzajów + tekstowa uwaga; wymiary gotowego wyrobu (cm) tylko dla rozmiarów z wariantem; tabela rozmiarów marki (wymiary ciała) na kategorię, dziedziczona przez podkategorie. W API kody, nazwy w 4 językach z komunikatów `specs.*`. Publiczne na karcie produktu.
- **Brak śledzenia stanów magazynowych.**
- **Języki:** `pl` (bazowy i fallback), `en`, `cs`, `uk` — interfejs i treści produktów. Język żądania: `?lang=` → `Accept-Language` → `pl`.
- **Zestawienie PDF (D28, zmienia D21):** wyłącznie pełne rozmiarówki — pozycja = model × kolor × liczba paczek (obowiązkowa, 1–9999), backend rozwija ją na wszystkie aktywne rozmiary koloru (wymuszone w API); 1–50 pozycji, do 600 wariantów. PDF: wiersz na kolor z rozmiarówką, paczkami, sztukami, wartością i parami „rozmiar SKU” (D37); zdjęcia, ceny hurtowe i sugerowane. Pozycje to **migawki** z chwili generowania. Klient tylko pobiera PDF (bez wysyłki e-mail). Podanie jakichkolwiek danych kontaktowych wymaga zgody RODO.
  Układ PDF: kompaktowa tabela (wiersz na wariant z miniaturą); dane marki to placeholdery w `showroom.brand.*` do dopracowania w Etapie 4. Domyślnie przypisywany pierwszy aktywny opiekun handlowy.
- **Dokumenty prawne (D25):** regulamin i polityka prywatności wersjonowane w panelu (4 języki, opublikowana wersja niezmienna, publikuje ADMIN). Rejestr `buyer_consent` — kto, który dokument, wersja, kiedy, język (bez IP). Nowa istotna wersja regulaminu blokuje ceny i zestawienia do akceptacji (w API); nowa polityka = tylko informacja. Kupiec sam pobiera dane (JSON) i usuwa konto — z jego zestawień znikają dane osoby kontaktowej i PDF. Wzory treści wymagają weryfikacji prawnej.
- **Analityka:** odwiedziny (unikalni odwiedzający — tylko po zgodzie z banera prywatności; bez zgody zdarzenia w pełni anonimowe, nic nie zapisujemy w przeglądarce), najczęściej oglądane produkty, najczęściej dodawane do wyboru, najczęściej występujące w zestawieniach, liczba zestawień. Bez IP i User-Agenta. Zdarzenia z przeglądarki: paczki ≤50, czas nadaje serwer; typy `LINE_SHEET_*` tylko z serwera. Dashboard: domyślnie 30 dni, max 366.

## Stos technologiczny

- **Backend** (`backend/`): Java 21, Spring Boot 3.5.x (zostajemy na 3.x), Spring Data JPA/Hibernate 6, Spring Security + OAuth2 Resource Server (JWT), Bean Validation, Actuator.
- **Baza:** PostgreSQL 18 (`postgres:18.4-alpine`), migracje Flyway 11.20.x, Hibernate wyłącznie waliduje schemat (`ddl-auto=validate`).
- **Pliki:** port `FileStorage` — dziś dysk lokalny, docelowo S3.
- **Frontend** (`frontend/`): Next.js 16 (App Router, TypeScript; middleware nazywa się tu `src/proxy.ts`, `params`/`searchParams` są asynchroniczne — przed pisaniem kodu czytaj `frontend/node_modules/next/dist/docs/`), Tailwind CSS 4, shadcn/ui (Radix, przestylowane tokenami), next-intl 4, zustand. Node 22 (`frontend/.nvmrc`, przez nvm). **UI/UX projektujemy wtyczką `/impeccable`**: `PRODUCT.md` (produkt), `DESIGN.md` + `.impeccable/design.json` (system wizualny — kanon kategorii na poziomie COS / Arket, wybrany przez użytkownika), kontrakt kierunku w `.impeccable/surfaces/`. Szczegóły: `frontend/README.md`.
- **Wdrożenie:** frontend i API na **tej samej domenie** za reverse proxy (`/api` → Spring Boot). Brak CORS.
  Jeden VPS: `deploy/compose.yml` (Caddy → Next.js standalone + Spring Boot → PostgreSQL), obrazy z GHCR budowane
  przez `.github/workflows/ci.yml` na `main`; pliki na wolumenie serwera (S3 odłożone) — D22, `docs/deployment.md`.
  Docelowy serwer: Mikrus 3.5 (4 GB RAM, LXC, tylko IPv6) za Cloudflare — `CADDYFILE=Caddyfile.cloudflare`, certyfikat
  Origin + Authenticated Origin Pulls, adres klienta z `CF-Connecting-IP` (D30). Serwer `olga441` (SSH: alias `mikrus`
  w `~/.ssh/config`, tylko klucz), aplikacja w `/opt/showroom/deploy` (`.env` tylko na serwerze — nie wyświetlać).
  CD: job `deploy` w `ci.yml` → SSH kluczem ograniczonym do `deploy/update.sh` (D31); wyłączenie: usunąć zmienną `DEPLOY_HOST`. Monitoring: opcjonalny Grafana Alloy → Grafana Cloud (D29);
  `/actuator/prometheus` otwarty tylko dlatego, że Caddy nie przekazuje `/actuator` — nie dodawać tej ścieżki do Caddyfile.

## Architektura backendu — heksagonalna z czystą domeną

```
pl.wizytowka.<moduł>            moduły: catalog, linesheet, analytics, contact, identity, legal (+ shared, config)
├── domain/                     czysta Java — ZERO Springa, JPA, Jacksona, jakarta.*
├── application/port/in/        przypadki użycia = publiczne API modułu
├── application/port/out/       repozytoria, storage, PDF, tokeny…
├── application/service/        implementacje (wolno: @Service, @Transactional, java.time.Clock)
├── application/view/           widoki odczytu (CQRS-light)
└── adapter/in/web | adapter/out/<technologia>
```

Reguły (egzekwowane przez `HexagonalArchitectureTest`, ArchUnit — nie łamać, nie wyłączać):
- domena nie zależy od frameworków ani warstw zewnętrznych; aplikacja nie zna adapterów/JPA/web;
- adaptery wejściowe używają wyłącznie portów wejściowych;
- moduł korzysta z innego modułu tylko przez jego `application.port.in`, `application.view`, `domain`;
- `shared` nie zależy od modułów.

Konwencje:
- **Id nadaje domena:** typowane rekordy (`ProductId`…) z UUIDv7 (`Uuids.v7()`). Publiczne linki do PDF: osobny losowy UUIDv4 (`publicId`).
- **Agregaty:** prywatny konstruktor + `create(...)` / `restore(...)`, pole `long version`. Wszystkie zmiany dzieci przez korzeń agregatu.
- **Persystencja:** `XxxJpaEntity` + `XxxJpaRepository` + `XxxPersistenceAdapter`; `@Version Long version` (null = nowy); adapter porównuje wersję domeny i synchronizuje kolekcje dzieci po id (nie podmienia zarządzanych kolekcji). Dzieci produktu usuwa agregat — FK do `product_color` są `DEFERRABLE INITIALLY DEFERRED` bez kaskad.
- **Schemat:** zmiany wyłącznie nowymi migracjami Flyway (`V2__…`). V1 traktujemy jako wdrożone od teraz.
- **Błędy:** podklasy `sealed DomainException` (`InvalidValue` 400, `BusinessRuleViolation` 422, `ResourceNotFound` 404, `ResourceConflict` 409, `ConcurrentModification` 409) ze stabilnym `code` (`<moduł>.<rzecz>.<problem>`); API zwraca RFC 9457 Problem Details + `code`, frontend tłumaczy kod na komunikat.
- **Optymistyczne blokowanie:** edycje w panelu przesyłają `version`.
- **Web:** publiczne `/api/v1/...`, panel `/api/v1/admin/...`; tworzenie → 201 + Location + `{id}`; stronicowanie `{items, page, size, totalItems, totalPages}`; język przez `@RequestedLanguage CatalogLanguage`. W publicznym katalogu rozmiar strony to `pageSize` (`size` = filtr rozmiarów).
- **Kod:** identyfikatory i komunikaty po angielsku, Javadoc/komentarze po polsku tam, gdzie wnoszą wartość; bez Lomboka; rekordy, sealed, pattern matching tam, gdzie uzasadnione; OWASP. Teksty dla użytkownika (UI, e-maile, PDF) bez myślnika „—” (D36).

## Zasady pisania kodu

Pełna wersja z przykładami i listą kontrolną: [`docs/coding-guidelines.md`](docs/coding-guidelines.md). Obowiązują w backendzie, frontendzie i skryptach.

- **Architektura heksagonalna zawsze:** każda nowa funkcja w układzie modułu powyżej; port tylko na prawdziwej granicy (I/O, inny moduł, technologia), mapowanie DTO/encji na granicy adaptera, reguły biznesowe w domenie. Frontend: komponenty prezentują, logika i API w `src/lib`, stan w `src/store`.
- **KISS + YAGNI:** najprostsze rozwiązanie, które spełnia wymaganie; bez parametrów, warstw i abstrakcji „na zapas”.
- **DRY:** jedna *wiedza* (reguła, limit, kod błędu, tłumaczenie) w jednym miejscu — nie każda podobna linijka; reguła trzech, bo duplikat łatwiej naprawić niż złą abstrakcję; wartości wspólne dla backendu i frontendu nazwane tak samo i opisane odsyłaczem.
- **SOLID:** jedna odpowiedzialność na klasę/metodę; rozszerzanie przez nowe adaptery i warianty `sealed`; każda implementacja portu spełnia ten sam kontrakt; wąskie porty pod klienta; zależności od abstrakcji, wstrzykiwanie przez konstruktor.
- **Czysty kod:** nazwy z języka domeny; krótkie funkcje z wczesnym powrotem; bez magicznych liczb, martwego kodu, `any` i połykania wyjątków; niezmienność domyślnie; komentarz mówi „dlaczego”; test opisuje zachowanie, poprawka błędu zaczyna się od testu; refaktoryzacja osobno od zmiany zachowania.

## Bezpieczeństwo (decyzje)

- **Panel: bezstanowy JWT** (HS256, 15 min, tylko w pamięci frontendu) + **rotowany refresh token** w ciasteczku `showroom_refresh` (HttpOnly, Secure, SameSite=Strict, Path=`/api/v1/admin/auth`, 14 dni), w bazie tylko hash SHA-256; ponowne użycie zużytego tokenu unieważnia całą rodzinę.
- **Kupcy (D23):** ta sama mechanika z rolą `BUYER` — ciasteczko `showroom_buyer_refresh` (Path=`/api/v1/buyer/auth`, 30 dni), tabele `buyer_*`. Token kupca nie wchodzi do panelu i odwrotnie. Ceny wyłącznie `GET /api/v1/buyer/catalog/pricing`; publiczny katalog ich nie zwraca. PDF zestawień tylko z tokenem (właściciel albo panel). Odpowiedzi rejestracji/resetu nie zdradzają istnienia konta; tokeny z e-maili jednorazowe, tylko hash.
- `POST /api/v1/admin/auth/*` i `/api/v1/buyer/auth/*` wymagają nagłówka `X-Requested-With: XMLHttpRequest` (CSRF). Frontend nie może odświeżać tokenu równolegle (dwa refresh-e = wykrycie kradzieży = wylogowanie).
- Hasła: PBKDF2-HMAC-SHA256 600k iteracji, 12–128 znaków; blokada po 5 nieudanych logowaniach na 15 min; logowanie nie zdradza istnienia konta.
- Ścieżki spoza listy → `denyAll`. Publiczny endpoint mediów serwuje wyłącznie `products/**` (PDF-y z danymi klientów nigdy).
- Upload zdjęć: format rozpoznawany po magic bytes (JPEG/PNG/WebP/AVIF), max 10 MB, klucz generuje serwer.
- **Rate limiting** (Bucket4j, per IP, IPv6 per /64, filtr przed Spring Security): zestawienia 5/min i 30/h (generowanie PDF jest kosztowne), analityka 60/min, logowanie (panel i kupcy) 10/min i 50/h, refresh 30/min, rejestracja / ponowna wysyłka / prośba o reset 3/min i 10/h (każde wysyła e-mail). Pełna lista: `backend/README.md`. Za proxy: `server.forward-headers-strategy=native`. Testy pełnego kontekstu z wieloma logowaniami ustawiają `showroom.rate-limit.enabled=false`.
- **PDF:** dane użytkownika tylko przez `th:text`; renderer nie pobiera zasobów zewnętrznych (tylko `data:` URI i fonty z classpath).

## Środowisko i polecenia

- **Nie używamy infrastruktury Empiku** (Artifactory, certyfikaty, rejestry Dockera, `~/.m2/settings.xml`). Maven idzie przez `backend/.mvn/settings.xml` (tylko Maven Central, repozytorium `~/.m2/b2b-showroom-repository`), podpięte w `.mvn/maven.config`. Obrazy Dockera z publicznego Docker Huba.
- Polecenia Maven zawsze przez wrapper z katalogu `backend/`: `./mvnw test`, `./mvnw spring-boot:run` (Maven 3.9.16).
- Baza lokalnie: `docker compose up -d` (port 5433). Konfiguracja: `.env.example` → `.env` (`SHOWROOM_JWT_SECRET` wymagany: `openssl rand -base64 48`).
- Testy wymagają Dockera (Testcontainers). Slice JPA: `@PersistenceTest`; pełny kontekst: `@SpringBootTest` + `TestcontainersConfiguration` + właściwości `showroom.security.jwt.secret` i `showroom.storage.local-root`.
- Nie tworzyć `src/test/resources/application.yml` (przesłania główny plik konfiguracyjny).
- Git: lokalna tożsamość repozytorium to `Mateusz Skrzypczyk <mateusz.skrzypczyk@hotmail.com>` (GitHub: [Fellway](https://github.com/Fellway)), zdalne repozytorium `origin` → `https://github.com/Fellway/b2b-showroom.git`. **Nigdy nie używać maila z Empiku.**

## Środowisko deweloperskie (frontend + backend)

- `docker compose up` nie działa na tej maszynie (Dockerowi skończyły się pule adresów sieci) — `scripts/dev-up.sh` stawia bazę na sieci `bridge` i backend; `--seed` ładuje dane demonstracyjne (`scripts/seed-demo.mjs`, zdjęcia z `brand-assets/`). Niczego nie usuwać w Dockerze bez zgody użytkownika.
- **Windows (bez Dockera/WSL):** `scripts\dev-up.ps1 [-Build] [-Seed] [-Frontend] | stop` — natywny PostgreSQL 18 (usługa `postgresql-x64-18`, port 5433), backend i frontend w tle; pułapki (SWC cache, PS 5.1) w `docs/development.md`.
- Frontend: `cd frontend && nvm use && npm run dev` (rewrite `/api` → `API_INTERNAL_URL`, domyślnie :8080). `NEXT_PUBLIC_DEMO_NOTICE=true` oznacza dane jako przykładowe — wymagane, dopóki katalog nie ma prawdziwych danych.
- `brand-assets/` (zdjęcia, logo marki) jest poza gitem.

## Otwarte tematy i następne kroki

Aktualna lista: [`docs/roadmap.md`](docs/roadmap.md) (następne kroki, lista kontrolna przed produkcją, na co czekamy od marki).
