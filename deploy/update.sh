#!/usr/bin/env bash
# Automatyczne wdrożenie (D31): uruchamiane przez GitHub Actions po zbudowaniu obrazów, przez SSH z kluczem
# wdrożeniowym ograniczonym w authorized_keys do tego jednego polecenia:
#
#   restrict,command="/opt/showroom/deploy/update.sh" ssh-ed25519 AAAA… showroom-deploy
#
# Wejście: polecenie „deploy sha-<7 znaków>” (SSH_ORIGINAL_COMMAND) i na stdin archiwum tar katalogu deploy/
# z wdrażanego commita (git archive). Kroki:
#   1. aktualizacja plików wdrożeniowych (bez .env i certs/ — te są tylko na serwerze),
#   2. jeśli .env nie jest jeszcze uzupełnione — koniec (wdrożenie pominięte, bez błędu),
#   3. kopia zapasowa bazy i plików (migracje są tylko „w przód”), IMAGE_TAG w .env, pull, start i czekanie
#      na zdrowe usługi.
# Ręcznie na serwerze: cd /opt/showroom/deploy && docker compose pull && docker compose up -d
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOG=/var/log/showroom-deploy.log

log() { echo "$(date -u +%FT%TZ) $*" | tee -a "$LOG"; }

# Wartość z .env bez wykonywania pliku (wartości mogą mieć spacje i cudzysłowy)
env_value() {
  grep -E "^$1=" "$DEPLOY_DIR/.env" | tail -n 1 | cut -d= -f2- | sed -E 's/^"(.*)"$/\1/'
}

read -r action tag extra <<< "${SSH_ORIGINAL_COMMAND:-${*:-}}" || true
if [[ "${action:-}" != "deploy" || ! "${tag:-}" =~ ^sha-[0-9a-f]{7}$ || -n "${extra:-}" ]]; then
  echo "Użycie: deploy sha-<7 znaków hex> (archiwum deploy/ na stdin)" >&2
  exit 2
fi

# Jedno wdrożenie naraz
exec 9> /var/lock/showroom-deploy.lock
flock -w 600 9 || { echo "Inne wdrożenie trwa zbyt długo" >&2; exit 1; }

# 1. Pliki wdrożeniowe z commita — rozpakowanie obok, potem podmiana plików (nowe i-węzły, więc ten skrypt
#    może podmienić sam siebie w trakcie działania).
staging="$(mktemp -d)"
trap 'rm -rf "$staging"' EXIT
tar -x -C "$staging" -f -
if [[ ! -f "$staging/deploy/compose.yml" ]]; then
  echo "Archiwum nie zawiera deploy/compose.yml" >&2
  exit 1
fi
rm -rf "$staging/deploy/.env" "$staging/deploy/certs"
cp -a --remove-destination "$staging/deploy/." "$DEPLOY_DIR/"
chmod +x "$DEPLOY_DIR"/*.sh
log "pliki wdrożeniowe zaktualizowane ($tag)"

# 2. Gotowość konfiguracji — bez niej nie startujemy (pierwsze uruchomienie robi się ręcznie)
missing=()
[[ -f "$DEPLOY_DIR/.env" ]] || { log "brak deploy/.env — wdrożenie pominięte"; exit 0; }
for key in SHOWROOM_DOMAIN POSTGRES_PASSWORD SHOWROOM_JWT_SECRET SHOWROOM_MAIL_FROM; do
  [[ -n "$(env_value "$key")" ]] || missing+=("$key")
done
if [[ "$(env_value SHOWROOM_MAIL_ENABLED)" != "false" && -z "$(env_value SMTP_HOST)" ]]; then
  missing+=("SMTP_HOST (albo SHOWROOM_MAIL_ENABLED=false)")
fi
if [[ "$(env_value CADDYFILE)" == "Caddyfile.cloudflare" ]]; then
  for cert in origin.pem origin-key.pem cloudflare-origin-pull-ca.pem; do
    [[ -s "$DEPLOY_DIR/certs/$cert" ]] || missing+=("certs/$cert")
  done
fi
if (( ${#missing[@]} > 0 )); then
  log "konfiguracja niekompletna (${missing[*]}) — wdrożenie pominięte"
  exit 0
fi

cd "$DEPLOY_DIR"

# 3. Kopia przed wdrożeniem, jeśli baza już działa
if [[ -n "$(docker compose ps --status running -q postgres 2>/dev/null)" ]]; then
  ./backup.sh >> /var/log/showroom-backup.log 2>&1 && log "kopia przed wdrożeniem OK" \
    || { log "kopia przed wdrożeniem NIEUDANA — wdrożenie przerwane"; exit 1; }
fi

previous="$(env_value IMAGE_TAG)"
sed -i -E "s/^IMAGE_TAG=.*/IMAGE_TAG=$tag/" .env
grep -q '^IMAGE_TAG=' .env || echo "IMAGE_TAG=$tag" >> .env

log "wdrażanie $tag (poprzednio: ${previous:-brak})"
docker compose pull --quiet
if docker compose up -d --remove-orphans --wait --wait-timeout 300; then
  docker image prune -f > /dev/null
  log "wdrożono $tag"
  docker compose ps --format 'table {{.Service}}\t{{.Status}}'
else
  log "usługi nie są zdrowe po wdrożeniu $tag — sprawdź: docker compose logs backend frontend"
  log "wycofanie: IMAGE_TAG=$previous w .env, potem docker compose up -d (uwaga na migracje — docs/deployment.md)"
  docker compose ps --format 'table {{.Service}}\t{{.Status}}'
  exit 1
fi
