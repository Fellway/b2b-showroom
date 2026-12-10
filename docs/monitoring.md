# Monitoring — Grafana Cloud (D29)

Metryki, logi i alerty w **Grafana Cloud, plan darmowy**. Na serwerze działa tylko agent **Grafana Alloy**
(usługa `alloy` w [`deploy/compose.yml`](../deploy/compose.yml), profil `monitoring`), który wysyła dane na zewnątrz.
Monitoring jest opcjonalny: bez konta Grafana Cloud aplikacja wdraża się i działa tak samo.

```
backend /actuator/prometheus ─┐
metryki serwera (CPU, RAM, dysk) ─┼─► Alloy ──► Grafana Cloud: Prometheus (metryki), Loki (logi)
logi kontenerów (maskowanie IP/e-mail) ─┘                       └─► alerty e-mail, dashboard
```

## Co zbieramy

| Źródło | Co | Skąd |
|---|---|---|
| Backend | zapytania HTTP (liczba, status, czasy wg progów 100 ms / 300 ms / 1 s / 3 s), JVM, pula połączeń Hikari, czas generowania PDF (`showroom_linesheet_pdf_render_seconds`), e-maile do kupców (`showroom_mail_sent_total` według szablonu i wyniku: `sent`, `failed`, `disabled`) | Spring Boot Actuator + Micrometer, `/actuator/prometheus` co 60 s |
| Serwer | CPU, dysk, sieć | eksporter `prometheus.exporter.unix` w Alloy (`/proc`, `/sys`, `/` tylko do odczytu) |
| Serwer | pamięć RAM, obciążenie (`node_memory_*`, `node_load*`) | [`host-metrics.sh`](../deploy/monitoring/host-metrics.sh) z crona na serwerze → kolektor `textfile` w Alloy (niżej: „Mikrus / LXC”) |
| Logi | Caddy, frontend, backend, PostgreSQL | gniazdo Dockera (kontenery projektu `showroom`) |
| Dostępność z zewnątrz | czy strona odpowiada | Grafana Cloud → Testing & synthetics (konfiguracja w UI, niżej) |

`/actuator/prometheus` nie jest dostępny z internetu — Caddy przekazuje do backendu wyłącznie `/api/*`, a port 8080
nie jest wystawiony. W Spring Security endpoint jest otwarty tylko dlatego, że Alloy pyta z sieci Dockera.

**Prywatność (RODO).** Logi Caddy zawierają adresy IP klientów, a w projekcie nie przechowujemy IP. Alloy zamienia
adresy IPv4/IPv6 na `[ip]` i adresy e-mail na `[email]` **na serwerze, przed wysłaniem** (`loki.process "privacy"`
w [`config.alloy`](../deploy/monitoring/config.alloy)). Metryki nie zawierają danych osobowych (ścieżki to szablony,
np. `/api/v1/catalog/products/{slug}`). Stack Grafana Cloud zakładamy w regionie UE. Polityka prywatności: Grafana Labs
jako podmiot przetwarzający logi techniczne — do uwzględnienia przy weryfikacji prawnej (D25).

**Darmowy limit.** Konfiguracja jest oszczędna: tylko potrzebne kolektory serwera, progi czasu zamiast pełnych
histogramów, pobieranie co 60 s. Zużycie widać w Grafana Cloud → Billing / Usage.

## Uruchomienie

1. Załóż konto na [grafana.com](https://grafana.com) (plan Free) i stack w regionie UE.
2. Stack → **Prometheus → Details**: skopiuj adres *Remote Write Endpoint* (`…/api/prom/push`) i *Username / Instance ID*.
3. Stack → **Loki → Details**: adres (`…/loki/api/v1/push`) i *User*.
4. **Access Policies** → nowa polityka z uprawnieniami wyłącznie `metrics:write` i `logs:write` → token.
   Tylko zapis: wyciek klucza nie pozwala czytać danych.
5. Na serwerze w `deploy/.env` (wzór w `.env.example`):
   ```bash
   COMPOSE_PROFILES=monitoring
   MONITORING_INSTANCE=mikrus
   GRAFANA_CLOUD_PROMETHEUS_URL=https://prometheus-prod-XX-prod-eu-west-X.grafana.net/api/prom/push
   GRAFANA_CLOUD_PROMETHEUS_USER=123456
   GRAFANA_CLOUD_LOKI_URL=https://logs-prod-XXX.grafana.net/loki/api/v1/push
   GRAFANA_CLOUD_LOKI_USER=654321
   GRAFANA_CLOUD_API_KEY=glc_...
   ```
6. Pamięć serwera (cron, raz na serwerze — skrypt aktualizuje się sam przy każdym wdrożeniu):
   ```bash
   echo '* * * * * root /opt/showroom/deploy/monitoring/host-metrics.sh' > /etc/cron.d/showroom-host-metrics
   ```
7. `docker compose up -d` (Compose czyta `COMPOSE_PROFILES` z `.env`) i `docker compose logs -f alloy` — błędy
   uwierzytelnienia albo łączności z Grafana Cloud widać od razu. Na Mikrusie sprawdź połączenia wychodzące
   (serwer ma tylko IPv6 na wejściu; wyjście do Grafana Cloud musi działać).
8. Grafana → **Explore**: metryka `up{service="backend"}` = 1, `node_memory_MemTotal_bytes` = pamięć serwera (4 GB na Mikrusie 3.5), logi `{service="backend"}`.

### Mikrus / LXC — dlaczego pamięć z crona

Na Mikrusie serwer jest kontenerem LXC, a `/proc/meminfo`, `/proc/loadavg` (i `diskstats`) podaje **lxcfs według grupy
procesów, która je czyta**. Alloy w swoim kontenerze widziałby więc własny limit (256 MB) zamiast 4 GB serwera —
wykres pamięci i alert „mało pamięci” byłyby bezużyteczne. Dlatego `host-metrics.sh` czyta te pliki na serwerze
(cron, co minutę) i zapisuje `/var/lib/showroom/textfile/host.prom` z metrykami o nazwach jak w node_exporter;
Alloy czyta katalog kolektorem `textfile`, a kolektorów `meminfo`, `loadavg` i `diskstats` nie uruchamia. CPU, dysk
i sieć z `/proc/stat` i `statfs` są poprawne. Gdy cron przestanie działać, odpala się alert `BrakMetrykPamieciSerwera`.

## Dashboard

Grafana → Dashboards → **New → Import** → wgraj [`deploy/monitoring/dashboard-showroom.json`](../deploy/monitoring/dashboard-showroom.json),
wybierz źródła danych Prometheus i Loki stacka. Panele: stan backendu, zapytania na minutę, błędy 5xx, wolne miejsce
na dysku, sterta JVM, zapytania wg wyniku, odsetek szybkich odpowiedzi, najczęstsze endpointy, zestawienia PDF
(liczba i czas), pamięć i połączenia z bazą, CPU/RAM/dysk serwera, błędy w logach, e-maile do kupców
(24 h według szablonu i wyniku, wykres wysłanych i błędów).

Dodatkowo z biblioteki Grafany (Import → ID): **4701** „JVM (Micrometer)” — szczegóły JVM, **1860** „Node Exporter
Full” — szczegóły serwera (na Mikrusie/LXC część paneli może być pusta).

## Alerty

Reguły: [`deploy/monitoring/alerts.yml`](../deploy/monitoring/alerts.yml) (format Prometheus, sprawdzany w CI przez
`promtool`). Wgranie: Grafana → Alerting → Alert rules → **Import to Grafana-managed rules** (albo
`mimirtool rules load`). 2026-12-10 wgrane jako reguły Grafany w folderze „Showroom” (API
`/api/convert/prometheus/config/v1/rules/Showroom`); po zmianie pliku wgraj grupę ponownie tą samą drogą. Powiadomienia: Alerting → **Contact points** (e-mail) i Notification policies.

| Alert | Kiedy |
|---|---|
| BrakDanychZSerwera | 10 min bez metryk — serwer, Docker, Alloy albo łączność |
| BackendNieOdpowiada | backend nie odpowiada 5 min |
| DuzoBledow5xx | > 5% odpowiedzi 5xx przez 10 min (przy ruchu) |
| WolneOdpowiedzi | > 10% zapytań API wolniejszych niż 1 s przez 15 min (bez PDF) |
| WolneGenerowaniePdf | średnio > 10 s na PDF |
| KonczySieMiejsceNaDysku / DyskPrawiePelny | < 20% / < 8% wolnego miejsca (Mikrus 3.5: 40 GB) |
| MaloPamieciNaSerwerze | < 10% wolnej pamięci RAM przez 10 min |
| BrakMetrykPamieciSerwera | 15 min bez metryk pamięci serwera (cron `host-metrics.sh`) |
| BledyWysylkiEmaili | co najmniej jeden e-mail do kupca nie przeszedł przez SMTP w ciągu 15 min |
| PelnaPamiecJvm | sterta JVM > 90% przez 15 min |
| BrakPolaczenZBaza | zapytania czekają na połączenie z bazą 5 min |

**Dostępność z zewnątrz** (wykrywa też awarię Caddy, domeny lub Cloudflare, której Alloy nie zobaczy): Grafana Cloud →
Testing & synthetics → Synthetic monitoring → HTTP check na `https://<domena>/` i
`https://<domena>/api/v1/catalog/categories`, co 5 min, z 2–3 lokalizacji w Europie, alert przy niepowodzeniu.
Alternatywa: darmowy UptimeRobot.

## Lokalnie

Backend wystawia metryki także w trybie deweloperskim: `http://localhost:8080/actuator/prometheus`.
Alloy lokalnie nie jest potrzebny.
