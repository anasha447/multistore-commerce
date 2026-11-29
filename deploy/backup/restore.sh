#!/bin/sh
# shellcheck shell=busybox
# Restores one store's newest (or a named) dump into an empty Postgres prepared by deploy/postgres/init.sh,
# then counts what came back. Run it on another machine, never against the live server.
#   restore.sh <store> [hourly/<store>/<file>.dump.age]
# Settings: AGE_IDENTITY_FILE (the owner's private key), RCLONE_CONFIG_BACKUP_*, BACKUP_BUCKET,
# PGHOST of the empty Postgres, <STORE>_OWNER_PASSWORD there.
set -euo pipefail

store=${1:?store}
bucket="backup:${BACKUP_BUCKET:-shop-backups}"
file=${2:-hourly/$store/$(rclone lsf --files-only "$bucket/hourly/$store/" | sort | tail -1)}
name=$(echo "$store" | tr '[:lower:]' '[:upper:]')_OWNER_PASSWORD
eval "PGPASSWORD=\${$name:?missing $name}"
export PGPASSWORD PGHOST="${PGHOST:?PGHOST of the empty Postgres}"

q() { psql --no-password -U "${store}_owner" -d "$store" -Atc "$1"; }
if [ "$(q "select to_regclass('shop.flyway_schema_history') is not null")" = "t" ]; then
  echo "$store at $PGHOST is not empty: refusing to restore over it" >&2
  exit 1
fi
# the dump creates the schema itself, with its grants
q 'drop schema if exists shop'

echo "restoring $file"
# objects are created as the owner, as the migrations would; the grants in the dump come back with them
rclone cat "$bucket/$file" \
  | age -d -i "${AGE_IDENTITY_FILE:?}" \
  | pg_restore --no-password --exit-on-error --no-owner --role "${store}_owner" -U "${store}_owner" -d "$store"

echo "orders $(q 'select count(*) from shop.orders')"
echo "products $(q 'select count(*) from shop.products')"
echo "users $(q 'select count(*) from shop.users')"
echo "newest order $(q 'select coalesce(max(created_at)::text, '"'none'"') from shop.orders')"
echo "migrations $(q 'select max(version::int) from shop.flyway_schema_history where success')"
