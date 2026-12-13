# Wdrożenie produkcyjne

Decyzja: [D22](decisions.md#d22-wdrożenie-jeden-vps-z-docker-compose-obrazy-z-ghcr-użytkownik-2026-11-24). Jeden serwer
VPS z Docker Compose, obrazy budowane przez GitHub Actions i trzymane w GitHub Container Registry.

```
Internet ──443──▶ Caddy (HTTPS) ──/api/*──▶ backend :8080 (Spring Boot) ──▶ postgres :5432
                               └──/*─────▶ frontend :3000 (Next.js) ──SSR──▶ backend
```

| Plik | Rola |
|---|---|
| `backend/Dockerfile`, `frontend/Dockerfile` | obrazy aplikacji (wielostopniowe, użytkownik bez uprawnień roota, healthcheck) |
| `.github/workflows/ci.yml` | testy przy każdym pushu; na `main` obrazy `ghcr.io/fellway/b2b-showroom-{backend,frontend}` |
| `deploy/compose.yml` | usługi produkcyjne i wolumeny (`showroom_pgdata`, `showroom_storage`, certyfikaty Caddy) |
| `deploy/Caddyfile` | wariant „własny adres”: HTTPS z Let's Encrypt |
| `deploy/Caddyfile.cloudflare` | wariant „za Cloudflare” (Mikrus): certyfikat Origin, mTLS, adres klienta z `CF-Connecting-IP` (D30) |
| `deploy/Caddyfile.mikrus-cloud` | wariant tymczasowy bez domeny: subdomena `*.mikrus.cloud`, HTTP na :80 (D32) |
| `deploy/showroom.caddy` | wspólny routing jednej domeny i nagłówki bezpieczeństwa |
| `deploy/.env.example` | wzór konfiguracji i sekretów (`deploy/.env` na serwerze, poza gitem) |
| `deploy/backup.sh` | kopia bazy i plików z rotacją |
| `deploy/update.sh` | automatyczne wdrożenie wywoływane z GitHub Actions przez SSH (D31) |
| `deploy/monitoring/` | Grafana Alloy (metryki, logi z maskowaniem IP), reguły alertów, dashboard — opcjonalnie, [monitoring.md](monitoring.md) (D29) |

## Serwer — wymagania

- Linux (np. Ubuntu 24.04), 2 vCPU, 4 GB RAM, ≥ 40 GB dysku (np. Hetzner CX22/CPX21, OVH VPS).
- Docker Engine z wtyczką Compose (`curl -fsSL https://get.docker.com | sh`).
- Zapora: otwarte tylko 22 (SSH), 80 i 443 (TCP) oraz 443/UDP (HTTP/3).
- Domena: rekord A (i AAAA, jeśli jest IPv6) na adres serwera. **Bez domeny** na próbę: `SHOWROOM_DOMAIN=203-0-113-10.sslip.io`
  (adres IP z myślnikami) — Caddy dostanie prawdziwy certyfikat.

## Tymczasowo bez domeny: subdomena `*.mikrus.cloud` (D32)

Na pokaz i testy, zanim będzie domena. Mikrus udostępnia `<serwer>-<port>.mikrus.cloud` z HTTPS po swojej stronie
(proxy za Cloudflare, adres klienta w `CF-Connecting-IP`) i przekazuje ruch po HTTP na IPv6 serwera.

```
CADDYFILE=Caddyfile.mikrus-cloud
SHOWROOM_DOMAIN=olga441-80.mikrus.cloud
SHOWROOM_MAIL_ENABLED=false        # bez SMTP: e-maile tylko w logu backendu
```

Ograniczenia — **nie do pracy z prawdziwymi kupcami:**
- ruch można skierować wprost na adres IPv6 serwera i podać dowolny `CF-Connecting-IP` (ominięcie limitów zapytań);
- bez SMTP kupiec nie potwierdzi adresu e-mail (link jest tylko w logu: `docker compose logs backend`);
- adres zawiera nazwę serwera, nie markę.

Przejście na domenę: wpisy z [Mikrus za Cloudflare](#mikrus-za-cloudflare-d30) w `.env`, certyfikaty w `certs/`,
`docker compose up -d` (dane zostają).

## Opisy modeli od AI (D39)

Opcjonalne. Na [platform.claude.com](https://platform.claude.com): środki na koncie, miesięczny limit wydatków i klucz
w *API keys*. Na serwerze wpisz go do `/opt/showroom/deploy/.env` jako `ANTHROPIC_API_KEY=` i uruchom
`docker compose up -d backend`. Bez klucza panel nie pokazuje przycisków AI. Zużycie: Console → *Usage*; błędy
i liczba tokenów są w logu backendu („Claude product copy”, „Claude API”).

## Mikrus za Cloudflare (D30)

Mikrus to kontener LXC bez własnego IPv4: ma adres IPv6 (porty bez ograniczeń) i kilka przekierowanych portów na
wspólnym IPv4. Cloudflare przyjmuje ruch z IPv4 i IPv6 i łączy się z serwerem po IPv6 na porcie 443.

```
przeglądarka ──HTTPS──▶ Cloudflare ──HTTPS + certyfikat klienta (IPv6 :443)──▶ Caddy ──▶ frontend / backend
```

1. **Serwer.** Sprawdź Dockera w kontenerze LXC: `docker run --rm hello-world` i `docker compose version`
   (jeśli nie działa — panel Mikrusa / [wiki.mikr.us](https://wiki.mikr.us), zgłoszenie do pomocy). Adres IPv6:
   `ip -6 a s` (ten, który **nie** zaczyna się od `fe80`). Logowanie po SSH tylko kluczem (Mikrus automatycznie
   wyłącza serwery ze słabym hasłem).
2. **Domena w Cloudflare** (plan darmowy): dodaj domenę, zmień serwery DNS u rejestratora. W DNS: rekord **AAAA**
   `@` (i ewentualnie `www`) → adres IPv6 serwera, **proxy włączone** (pomarańczowa chmurka); usuń rekordy A domeny.
   **Adres IPv6 zmienia się przy przeniesieniu serwera** (np. zmiana planu Mikrusa) — wtedy popraw rekord AAAA
   (objaw: błąd 521/522 w Cloudflare).
3. **SSL/TLS w Cloudflare:**
   - *Overview* → tryb **Full (strict)** (nie „Flexible” z instrukcji Mikrusa — wtedy dane szłyby otwartym tekstem).
   - *Origin Server* → **Create Certificate** (RSA lub ECDSA, nazwy `domena.pl` i `*.domena.pl`, 15 lat).
     Zapisz na serwerze `deploy/certs/origin.pem` (certyfikat) i `deploy/certs/origin-key.pem` (klucz, `chmod 600`).
     Klucz jest pokazywany tylko raz.
   - *Origin Server* → **Authenticated Origin Pulls** → włącz (zakres strefy). Certyfikat CA Cloudflare:
     ```bash
     curl -fsSL -o /opt/showroom/deploy/certs/cloudflare-origin-pull-ca.pem \
       https://developers.cloudflare.com/ssl/static/authenticated_origin_pull_ca.pem
     ```
   - *Edge Certificates* → **Always Use HTTPS** włączone, minimalna wersja TLS 1.2.
4. **Pozostałe ustawienia Cloudflare:** wyłącz *Email Address Obfuscation* (Scrape Shield) i *Rocket Loader* — zmieniają
   HTML z Next.js (błędy hydratacji, zepsuty adres e-mail opiekuna). Nie włączaj reguły „Cache Everything” (strony
   z cenami są dynamiczne); domyślne buforowanie plików statycznych jest w porządku. *Bot Fight Mode* zostaw wyłączony
   — wyzwania JavaScript psują wywołania API z przeglądarki.
5. **`deploy/.env`:** `CADDYFILE=Caddyfile.cloudflare`, `SHOWROOM_DOMAIN=domena.pl`. Dalej jak w „Pierwszym wdrożeniu”.
6. **Sprawdzenie:**
   ```bash
   ss -tlnp | grep ':443'                       # Docker słucha też na [::]:443
   curl -6 -sk -o /dev/null -w '%{http_code}\n' https://[<adres-ipv6>]/   # 000 (odrzucone w TLS) = ominięcie Cloudflare zablokowane
   curl -sI https://domena.pl/ | head -n 1      # 200 przez Cloudflare
   docker compose logs caddy | tail             # w logach adresy klientów, nie Cloudflare
   ```
   Błąd **525/526** w przeglądarce: zły tryb SSL albo brak certyfikatu Origin; **błąd po włączeniu Authenticated Origin
   Pulls**: brak `cloudflare-origin-pull-ca.pem`.

Uwaga: dostęp do backendu z pominięciem Cloudflare blokuje mTLS, więc adres klienta z `CF-Connecting-IP` jest wiarygodny.
Bez Authenticated Origin Pulls Caddy odrzuci każde połączenie — nie wyłączaj go w Cloudflare.

## Pierwsze wdrożenie

1. **Obrazy w GHCR.** Po zielonym przebiegu CI na `main` obrazy są w zakładce *Packages* profilu Fellway.
   Repozytorium jest publiczne, więc pakiety też — serwer pobiera je bez logowania. Jeśli repozytorium
   (lub pakiety) staną się prywatne, serwer musi się zalogować tokenem z uprawnieniem `read:packages`
   (GitHub → Settings → Developer settings → Personal access tokens → *Tokens (classic)*):
   ```bash
   echo <token> | docker login ghcr.io -u Fellway --password-stdin
   ```
2. **Pliki wdrożeniowe** na serwer (bez klonowania całego repozytorium wystarczy katalog `deploy/`):
   ```bash
   sudo mkdir -p /opt/showroom && sudo chown $USER /opt/showroom
   scp -r deploy/ <serwer>:/opt/showroom/
   ```
3. **Konfiguracja:**
   ```bash
   cd /opt/showroom/deploy
   cp .env.example .env && chmod 600 .env
   openssl rand -base64 48   # dwa razy: POSTGRES_PASSWORD i SHOWROOM_JWT_SECRET
   nano .env                 # domena, sekrety, pierwszy administrator, dane marki
   ```
4. **Start:**
   ```bash
   docker compose pull
   docker compose up -d
   docker compose ps         # wszystkie usługi "healthy"
   docker compose logs -f caddy   # uzyskanie certyfikatu
   ```
5. **Panel:** `https://<domena>/admin` — zaloguj się kontem z `SHOWROOM_ADMIN_*`, potem usuń hasło z `.env`.
6. **Kopie zapasowe** — wpis w crontab (`crontab -e`):
   ```
   30 3 * * * cd /opt/showroom/deploy && ./backup.sh >> /var/log/showroom-backup.log 2>&1
   ```
   Kopia na tym samym serwerze nie chroni przed jego utratą — synchronizuj `BACKUP_DIR` poza serwer
   (np. `rclone sync` do Hetzner Storage Box lub S3) albo włącz snapshoty u dostawcy.
7. Przejdź [listę kontrolną przed produkcją](roadmap.md#lista-kontrolna-przed-produkcją).

## Automatyczne wdrożenie z GitHub Actions (D31)

Po każdym pushu na `main`: testy → obrazy w GHCR → job **Wdrożenie → serwer**. Łączy się przez SSH kluczem
wdrożeniowym i przekazuje archiwum katalogu `deploy/` z tego commita oraz polecenie `deploy sha-<7 znaków>`.
Na serwerze [`deploy/update.sh`](../deploy/update.sh):

1. aktualizuje pliki wdrożeniowe (`.env` i `certs/` są tylko na serwerze i nie są ruszane),
2. jeśli `.env` lub certyfikaty są niekompletne — kończy bez błędu („wdrożenie pominięte”),
3. robi kopię bazy i plików (`backup.sh`), ustawia `IMAGE_TAG=sha-…` w `.env`, pobiera obrazy i uruchamia
   `docker compose up -d --wait` — job jest czerwony, jeśli usługi nie są zdrowe po 5 minutach.

Dziennik: `/var/log/showroom-deploy.log`. Jedno wdrożenie naraz (blokada na serwerze i `concurrency` w CI).

**Konfiguracja** (raz; GitHub → Settings → Secrets and variables → Actions):

| Nazwa | Rodzaj | Wartość |
|---|---|---|
| `DEPLOY_SSH_KEY` | secret | klucz prywatny ed25519 bez hasła, tylko do wdrożeń |
| `DEPLOY_HOST` | zmienna | adres serwera (np. `olga441.mikrus.xyz`) — **bez niej job jest pomijany** |
| `DEPLOY_PORT` | zmienna | port SSH (Mikrus: 10000 + numer serwera) |
| `DEPLOY_KNOWN_HOSTS` | zmienna | klucze serwera (`ssh-keygen -F "[host]:port"` z zaufanego komputera) |

Na serwerze klucz publiczny w `/root/.ssh/authorized_keys` z ograniczeniem do jednego polecenia:

```
restrict,command="/opt/showroom/deploy/update.sh" ssh-ed25519 AAAA… showroom-deploy-github-actions
```

`restrict` wyłącza terminal i przekierowania, a `command` sprawia, że niezależnie od wysłanego polecenia uruchamia
się tylko skrypt (który przyjmuje wyłącznie `deploy sha-<hex>`). Wyciek klucza pozwala więc „tylko” wdrożyć obrazy
z GHCR i pliki `deploy/` — nadal poważne (compose decyduje o kontenerach), dlatego klucz jest wyłącznie w sekretach
GitHuba. Wymiana klucza: nowa para, podmiana linii w `authorized_keys` i sekretu `DEPLOY_SSH_KEY`.
Wyłączenie automatu: usuń zmienną `DEPLOY_HOST`.

Pierwsze uruchomienie (gdy `.env` i certyfikaty są gotowe) najlepiej zrobić ręcznie (`docker compose up -d`) i obejrzeć
logi; potem każde scalenie do `main` wdraża się samo.

## Aktualizacja i wycofanie

Ręcznie (np. przy wyłączonym automacie):

```bash
cd /opt/showroom/deploy
docker compose pull && docker compose up -d     # najnowsze obrazy z main (migracje Flyway uruchamiają się same)
docker image prune -f
```

Automat sam ustawia `IMAGE_TAG` na wdrażany commit (poprzednia wartość jest w dzienniku wdrożeń).
Wycofanie do konkretnej wersji: `IMAGE_TAG=sha-1a2b3c4` w `.env` (tag z zakładki *Packages* lub skrót commita),
potem `docker compose up -d`. Uwaga: migracje bazy są tylko „w przód” — wycofanie obrazu po migracji, która zmieniła
schemat, wymaga odtworzenia kopii sprzed wdrożenia.

## Podpowiedź kraju w rejestracji (opcjonalnie)

Formularz rejestracji podpowiada kraj firmy i numer kierunkowy (D24). Bez dodatkowej konfiguracji korzysta z języka
przeglądarki. Dokładniej działa z nagłówkiem kraju od proxy: za Cloudflare (proxy włączone) nagłówek `CF-IPCountry`
przychodzi sam; przy samym Caddy można ustawić `X-Country-Code` modułem GeoIP (np. baza MaxMind GeoLite2 — wymaga
darmowego konta i klucza licencyjnego). Nagłówek wpływa tylko na podpowiedź — nie służy do kontroli dostępu.

## Zmienne frontendu wpisywane przy buildzie

`NEXT_PUBLIC_DEMO_NOTICE` (domyślnie `true`) ustawiasz w repozytorium:
GitHub → Settings → Secrets and variables → Actions → **Variables**. Zmiana działa po ponownym zbudowaniu obrazu
(nowy push na `main` albo *Actions → CI → Run workflow* na `main`).

## Odtwarzanie z kopii

```bash
cd /opt/showroom/deploy
docker compose stop frontend backend
# baza
docker compose exec -T postgres dropdb -U showroom showroom
docker compose exec -T postgres createdb -U showroom showroom
docker compose exec -T postgres pg_restore -U showroom -d showroom --no-owner < /var/backups/showroom/db-<data>.dump
# pliki
docker run --rm -v showroom_storage:/data -v /var/backups/showroom:/backup alpine:3 \
  sh -c 'rm -rf /data/* && tar -xzf /backup/storage-<data>.tar.gz -C /data'
docker compose start backend frontend
```

Odtwarzanie warto przećwiczyć raz po pierwszym wdrożeniu.

## Diagnostyka

- `docker compose ps` / `docker compose logs -f backend` — stan i logi usług.
- Backend „unhealthy”: najczęściej brak `SHOWROOM_JWT_SECRET` lub błędne `POSTGRES_PASSWORD` (hasło bazy ustala się
  przy **pierwszym** starcie wolumenu — późniejsza zmiana w `.env` wymaga `ALTER USER` w bazie).
- Brak certyfikatu: domena nie wskazuje na serwer albo port 80 jest zamknięty (`docker compose logs caddy`).
- Rate limiting liczy klientów po adresie z `X-Forwarded-For`, który ustawia Caddy (za Cloudflare — z
  `CF-Connecting-IP`) — nie wystawiaj backendu bezpośrednio na zewnątrz.
- Metryki, logi i alerty: Grafana Cloud przez Alloy (`COMPOSE_PROFILES=monitoring`) — [monitoring.md](monitoring.md).
- Wolne pierwsze wczytanie zdjęć: next/image przelicza każde zdjęcie przy pierwszym żądaniu danej szerokości
  (na jednym rdzeniu kolejka kilkunastu zdjęć = kilka sekund), potem serwuje z cache w wolumenie
  `showroom_next_cache` (przetrwa wdrożenia). Format tylko WebP — AVIF koduje się wyraźnie dłużej. Za własną domeną
  w Cloudflare dodaj regułę cache (Caching → Cache Rules) dla ścieżek `/_next/image*` i `/api/v1/media/products/*`
  (Eligible for cache, Edge TTL np. 30 dni) — wtedy zdjęcia serwuje Cloudflare. Wyczyszczenie cache zdjęć:
  `docker compose stop frontend && docker volume rm showroom_next_cache && docker compose up -d`.
- Miejsce na dysku (Mikrus 3.5: 40 GB): `docker system df`; stare obrazy po wdrożeniach usuwa `docker image prune -a`
  (usuwa też obrazy niepotrzebne do wycofania — rób po upewnieniu się, że nowa wersja działa).
