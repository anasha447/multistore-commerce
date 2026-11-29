#!/bin/sh
# shellcheck shell=busybox
# Dumps every store's database as its read-only backup role, encrypts the dump for the owner's age key,
# and uploads it. Nothing unencrypted is written to disk or leaves the server.
#   backup.sh once         one round now (deploy.sh runs this before a release)
#   backup.sh every-hour   one round at the start of every hour, for ever
#   backup.sh age          seconds since the newest dump of each store; exit 1 if any is older than 2 hours
# Settings: STORES, <STORE>_BACKUP_PASSWORD, AGE_RECIPIENT (public key), RCLONE_CONFIG_BACKUP_* (the bucket's remote),
# BACKUP_BUCKET (default shop-backups), PGHOST (default postgres).
set -euo pipefail

bucket="backup:${BACKUP_BUCKET:-shop-backups}"
export PGHOST="${PGHOST:-postgres}"

say() { echo "$(date -u +%FT%TZ) $*"; }

one_store() {
  store=$1
  name=$(echo "$store" | tr '[:lower:]' '[:upper:]')_BACKUP_PASSWORD
  eval "PGPASSWORD=\${$name:?missing $name}"
  export PGPASSWORD
  stamp=$(date -u +%Y-%m-%dT%H%MZ)
  file="$store/$stamp.dump.age"
  # -Fc compresses; age encrypts on the way; rclone streams it up
  pg_dump -Fc --no-password -U "${store}_backup" -d "$store" --schema shop \
    | age -r "$AGE_RECIPIENT" \
    | rclone rcat --s3-no-check-bucket "$bucket/hourly/$file"
  # a pipe fails only on its last command; check that the dump arrived whole
  size=$(rclone size --json "$bucket/hourly/$file" | sed -n 's/.*"bytes":\([0-9]*\).*/\1/p')
  [ "${size:-0}" -gt 1000 ] || { say "backup of $store is too small ($size bytes)"; return 1; }
  # names, not dates, decide what is kept: the bucket's rules delete hourly after 2 days, daily after 30, monthly after a year
  if [ "$(date -u +%H)" = "00" ]; then
    rclone copyto "$bucket/hourly/$file" "$bucket/daily/$file"
    if [ "$(date -u +%d)" = "01" ]; then rclone copyto "$bucket/hourly/$file" "$bucket/monthly/$file"; fi
  fi
  say "backup of $store: $file, $size bytes"
}

round() {
  failed=0
  for store in $STORES; do
    one_store "$store" || { failed=1; say "backup of $store FAILED"; }
  done
  return $failed
}

newest_age() {
  status=0
  now=$(date -u +%s)
  for store in $STORES; do
    newest=$(rclone lsf --format t --files-only "$bucket/hourly/$store/" 2>/dev/null | sort | tail -1)
    if [ -z "$newest" ]; then
      echo "$store none"; status=1; continue
    fi
    seconds=$((now - $(date -u -d "$newest" +%s)))
    echo "$store $seconds"
    [ "$seconds" -le 7200 ] || status=1
  done
  return $status
}

case "${1:-once}" in
  once) round ;;
  every-hour)
    while true; do
      round || true
      sleep $((3600 - $(date -u +%s) % 3600))
    done
    ;;
  age) newest_age ;;
  *) echo "once | every-hour | age" >&2; exit 2 ;;
esac
