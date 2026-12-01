#!/bin/sh
# On start and every BACKUP_INTERVAL_HOURS: dumps the database (keeping the newest BACKUP_KEEP)
# and copies new or changed uploads (prints, PDFs) to /backups/files.
set -eu

INTERVAL_HOURS="${BACKUP_INTERVAL_HOURS:-24}"
KEEP="${BACKUP_KEEP:-30}"
OUT=/backups

dump() {
  file="$OUT/desconfia_$(date +%Y-%m-%d_%H%M).sql.gz"
  if pg_dump -h db -U "$PGUSER" -d "$PGDATABASE" --no-owner --clean --if-exists | gzip > "$file.tmp"; then
    mv "$file.tmp" "$file"
    echo "[backup] saved $file"
  else
    rm -f "$file.tmp"
    echo "[backup] database dump FAILED" >&2
  fi
  ls -1t "$OUT"/desconfia_*.sql.gz 2>/dev/null | tail -n +"$((KEEP + 1))" | xargs -r rm -f
}

copy_files() {
  mkdir -p "$OUT/files"
  # no --delete: a file removed by mistake in the app is still in the backup
  if rsync -rt --exclude '.tmp-*' /data/ "$OUT/files/"; then
    echo "[backup] files synced"
  else
    echo "[backup] files copy FAILED" >&2
  fi
}

until pg_isready -h db -U "$PGUSER" -d "$PGDATABASE" >/dev/null 2>&1; do sleep 2; done
sleep 30 # let Flyway finish on first run

while true; do
  dump
  copy_files
  sleep "$((INTERVAL_HOURS * 3600))"
done
