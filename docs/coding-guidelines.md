# Zasady pisania kodu

Obowiązują w całym repozytorium: backend (Java/Spring), frontend (Next.js/TypeScript), skrypty i konfiguracja
wdrożenia. Skrót jest w [`CLAUDE.md`](../CLAUDE.md#zasady-pisania-kodu). Zasady wynikają z decyzji w
[decisions.md](decisions.md) i ze sprawdzonych źródeł (lista na końcu). W razie konfliktu: **czytelność i prostota
wygrywają z regułą**, a wyjątek opisujemy w komentarzu albo w decyzji.

## 1. Architektura heksagonalna (porty i adaptery)

Backend jest i zostaje heksagonalny — każda nowa funkcja trafia do modułu `pl.wizytowka.<moduł>` w układzie
`domain` → `application` (porty `in`/`out`, serwisy, widoki) → `adapter` (`in/web`, `out/<technologia>`).
Reguły pilnuje `HexagonalArchitectureTest` (ArchUnit) — nie łamiemy ich i nie wyłączamy.

- **Zależności wskazują do środka.** Domena nie zna Springa, JPA, Jacksona ani `jakarta.*`; aplikacja nie zna
  adapterów; adaptery zależą od portów, nigdy odwrotnie.
- **Porty wejściowe = przypadki użycia.** Jeden port na spójny przypadek użycia (`CreateLineSheetUseCase`), nie
  „serwis od wszystkiego”. Kontroler woła wyłącznie port wejściowy.
- **Porty wyjściowe opisuje aplikacja** w swoim języku (`FileStorage`, `VariantSnapshotQuery`), a adapter tłumaczy
  na technologię (dysk, JPA, SMTP, PDF). Wymiana technologii = nowy adapter, bez zmian w domenie.
- **Mapowanie na granicy.** DTO web (`*Request`/`*Response`), encje JPA (`*JpaEntity`) i widoki to osobne typy —
  nie wycieka encja do API ani DTO do domeny. Walidacja formatu w adapterze (Bean Validation), reguły biznesowe
  w domenie.
- **Moduły rozmawiają przez porty, widoki i domenę innego modułu**, nigdy przez jego adaptery czy repozytoria.
- **Domena jest bogata, nie anemiczna:** agregat pilnuje swoich niezmienników (`create`/`restore`, zmiany dzieci przez
  korzeń), serwis aplikacji tylko orkiestruje (transakcja, porty, zegar).
- **Frontend** trzyma ten sam podział w mniejszej skali: komponenty prezentują, logika i wywołania API żyją
  w `src/lib/*` (typy odpowiedzi API, hooki, walidacja), stan w `src/store/*`.

## 2. KISS — najprostsze rozwiązanie, które spełnia wymaganie

- Zaczynamy od najprostszego kodu, który działa i da się przeczytać bez kontekstu. Spryt to koszt dla czytelnika.
- **YAGNI:** nie budujemy na zapas — bez parametrów, flag, warstw i abstrakcji „na przyszłość”. Rozszerzamy, gdy
  przyjdzie realne wymaganie (wtedy zapisujemy decyzję).
- Mniej ruchomych części: zwykła metoda zamiast wzorca, `switch` po typie `sealed` zamiast hierarchii strategii,
  biblioteka standardowa zamiast nowej zależności.
- Heksagonalność nie jest wymówką do ceremonii: port powstaje tam, gdzie jest granica (I/O, inny moduł, technologia),
  a nie dla każdej klasy pomocniczej wewnątrz warstwy.

## 3. DRY — jedna wiedza w jednym miejscu

- DRY dotyczy **wiedzy** (reguły biznesowej, limitu, formatu), nie podobnie wyglądających linijek. Dwa fragmenty,
  które dziś wyglądają tak samo, ale zmieniają się z różnych powodów, mogą zostać osobno.
- **Reguła trzech:** przy drugim powtórzeniu zauważamy, przy trzecim wyciągamy wspólną część. Lepsza chwilowa
  duplikacja niż zła abstrakcja.
- Jedno źródło prawdy dla: reguł domenowych (w domenie, nie w kontrolerze i frontendzie naraz), kodów błędów
  (`<moduł>.<rzecz>.<problem>` — frontend tłumaczy kod, nie powtarza walidacji serwera), tłumaczeń (`messages/*.json`,
  `*.properties`), stałych konfiguracji (`application.yml`, `deploy/.env.example`).
- Gdy ta sama wartość musi żyć po obu stronach (np. limit paczek `9999` w `CreateLineSheetCommand` i
  `store/selection.ts`), nazywamy ją tak samo, odsyłamy komentarzem do drugiego miejsca, a backend i tak ją wymusza.
- DRY nie przekracza granic modułów kosztem zależności: lepiej mały, celowy duplikat niż moduł zależny od
  wnętrzności innego.

## 4. SOLID — w praktyce tego projektu

| Zasada | Co znaczy tutaj |
|---|---|
| **S** — pojedyncza odpowiedzialność | Klasa ma jeden powód do zmiany: kontroler tłumaczy HTTP, serwis orkiestruje przypadek użycia, agregat pilnuje reguł, adapter mówi z technologią. Metoda robi jedną rzecz na jednym poziomie abstrakcji. |
| **O** — otwarte/zamknięte | Nowe zachowanie przez nowy adapter, nowy wariant `sealed` czy nową implementację portu — bez edytowania działającej logiki w wielu miejscach. |
| **L** — podstawienie Liskov | Każda implementacja portu (np. `FileStorage`: dysk, w przyszłości S3, w testach pamięć) spełnia ten sam kontrakt: te same wyjątki domenowe, te same gwarancje. |
| **I** — segregacja interfejsów | Wąskie porty dopasowane do klienta (`VariantSnapshotQuery` zamiast całego repozytorium katalogu dla modułu zestawień). |
| **D** — odwrócenie zależności | Aplikacja zależy od portów (abstrakcji), adaptery je implementują; wstrzykiwanie przez konstruktor, bez `@Autowired` na polach. |

## 5. Czysty kod — zasady codzienne

**Nazwy**
- Mówią *co* i *po co*, w języku domeny (`sizeRun`, `packs`, `wholesalePrice`), po angielsku; bez skrótów
  i nazw-śmietników (`Manager`, `Helper`, `Util`, `data`, `tmp`).
- Metody to czasowniki (`publish`, `findSizeRuns`), wartości logiczne to pytania (`isConfigured`, `hasAnyData`).

**Funkcje i klasy**
- Krótkie, z jednym poziomem abstrakcji; wczesny powrót (guard clauses) zamiast głębokich zagnieżdżeń.
- Mało parametrów — więcej niż 3–4 to sygnał na rekord parametrów (`Selection`, `ProductDetails`).
- Bez ukrytych efektów ubocznych: zapytanie nie zmienia stanu, polecenie nie zwraca danych „przy okazji”.
- Brak magicznych liczb i napisów — nazwane stałe (`MAX_SIZE_RUNS`) albo konfiguracja.

**Dane i typy**
- Niezmienność domyślnie: rekordy, `final`, `List.copyOf`; typowane identyfikatory (`ProductId`) zamiast gołych `UUID`.
- `null` nie przekracza granic: `Optional` w zwracanych wartościach zapytań, walidacja wymaganych pól w konstruktorze.
- TypeScript: bez `any`; typy odpowiedzi API w jednym miejscu (`src/lib/types.ts`, `src/lib/admin/*`).

**Błędy**
- Reguły biznesowe zgłaszają podklasy `DomainException` ze stabilnym `code`; nie łapiemy wyjątków po to, by je
  połknąć. Komunikat dla użytkownika powstaje we frontendzie z kodu.

**Komentarze**
- Kod ma mówić *co*, komentarz mówi *dlaczego* (decyzja, ograniczenie, pułapka) — po polsku, z odwołaniem do Dxx.
  Nie komentujemy oczywistości ani zakomentowanego kodu — usuwamy martwy kod (historia jest w gicie).

**Testy**
- Test opisuje zachowanie (`rejectsDuplicateSizeRun`), układ przygotuj–wykonaj–sprawdź, jedno zachowanie na test.
- Domena testowana bez Springa; adaptery testami wycinkowymi (`@PersistenceTest`, MockMvc); całość — kilkoma testami
  end-to-end. Poprawka błędu zaczyna się od testu, który go odtwarza.

**Zmiany**
- Zasada skauta: zostawiamy kod odrobinę czystszy, niż go zastaliśmy — ale refaktoryzacja i zmiana zachowania
  w osobnych krokach (najlepiej osobnych commitach).
- Małe, spójne commity z opisem *dlaczego*; dokumentacja i decyzja w tym samym commicie co kod.

## 6. Lista kontrolna przed commitem

- [ ] Czy to najprostsze rozwiązanie, które spełnia wymaganie (KISS, YAGNI)?
- [ ] Czy każda reguła i stała ma jedno źródło prawdy (DRY)? Czy nie stworzyłem abstrakcji „na zapas”?
- [ ] Czy klasa/metoda ma jedną odpowiedzialność, a zależności idą przez porty (SOLID, heksagonalna)?
- [ ] Czy `HexagonalArchitectureTest` i pozostałe testy przechodzą, a nowa logika ma test?
- [ ] Czy nazwy są zrozumiałe bez komentarza, a komentarze mówią „dlaczego”?
- [ ] Czy nie ma martwego kodu, `any`, magicznych liczb, połkniętych wyjątków?
- [ ] Czy decyzja, roadmapa i README są zaktualizowane?

## Źródła

- Robert C. Martin, *Clean Code* i zasady SOLID; Martin Fowler, *Refactoring* (reguła trzech za Donem Robertsem).
- [AWS Prescriptive Guidance — hexagonal architecture, best practices](https://docs.aws.amazon.com/prescriptive-guidance/latest/hexagonal-architectures/best-practices.html)
- [Baeldung — Hexagonal Architecture, DDD and Spring](https://www.baeldung.com/hexagonal-architecture-ddd-spring)
- [Thoughtworks — Hexagonal architecture explained](https://www.thoughtworks.com/en-ec/insights/blog/architecture/hexagonal-architecture-explained-practical-example)
- [Booking.com — Hexagonal architecture: a practical guide](https://medium.com/booking-com-development/hexagonal-architecture-a-practical-guide-5bc6d5a6a056)
- [Wikipedia — Rule of three (computer programming)](https://en.wikipedia.org/wiki/Rule_of_three_(computer_programming))
- [Mark Seemann — Why DRY?](https://blog.ploeh.dk/2014/08/07/why-dry/)
- [O'Reilly, *Building Maintainable Software* — Write Code Once](https://oreilly.com/library/view/building-maintainable-software/9781491955987/ch04.html)
