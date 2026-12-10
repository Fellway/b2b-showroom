#!/usr/bin/env bash
# Pamięć i obciążenie serwera dla Alloy (kolektor textfile) — D29, docs/monitoring.md.
#
# Dlaczego: na Mikrusie (kontener LXC) pliki /proc/meminfo i /proc/loadavg podaje lxcfs według grupy procesów,
# która je czyta. Alloy w swoim kontenerze widziałby więc własny limit pamięci (256 MB) zamiast 4 GB serwera.
# Ten skrypt działa na serwerze (cron, co minutę), czyta /proc z perspektywy całego serwera i zapisuje metryki
# o tych samych nazwach co node_exporter, więc dashboard i alerty działają bez zmian.
#
#   * * * * * root /opt/showroom/deploy/monitoring/host-metrics.sh    (plik /etc/cron.d/showroom-host-metrics)
set -euo pipefail

OUT_DIR="${1:-/var/lib/showroom/textfile}"
mkdir -p "$OUT_DIR"
tmp="$(mktemp "$OUT_DIR/.host.prom.XXXXXX")"
trap 'rm -f "$tmp"' EXIT

{
  # MemTotal, MemFree, MemAvailable, Buffers, Cached (kB) → node_memory_<nazwa>_bytes
  awk '/^(MemTotal|MemFree|MemAvailable|Buffers|Cached):/ {
         name = substr($1, 1, length($1) - 1)
         printf "# TYPE node_memory_%s_bytes gauge\nnode_memory_%s_bytes %d\n", name, name, $2 * 1024
       }' /proc/meminfo
  read -r load1 load5 load15 _ < /proc/loadavg
  printf '# TYPE node_load1 gauge\nnode_load1 %s\n' "$load1"
  printf '# TYPE node_load5 gauge\nnode_load5 %s\n' "$load5"
  printf '# TYPE node_load15 gauge\nnode_load15 %s\n' "$load15"
} > "$tmp"

# podmiana atomowa — Alloy nigdy nie przeczyta pliku w połowie zapisu
chmod 644 "$tmp"
mv -f "$tmp" "$OUT_DIR/host.prom"
trap - EXIT
