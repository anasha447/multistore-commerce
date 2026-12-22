#!/bin/bash
# Puts the shop on a server prepared by bootstrap.sh (DEPLOYMENT 10, #66). Run from anywhere, with sudo.
#   sudo bash install.sh            files from GitHub, settings, keys; asks only for what you alone have
#   sudo bash install.sh adventure  the same, and adds the Adventure store beside the running one: its own questions,
#                                   settings, keys, database and users. Nothing of Matessa's changes.
#   sudo bash install.sh check      which settings are still empty (names only, never values)
# Safe to run again: the shop's files are refreshed, but a setting that has a value is never changed and a key is
# never made twice. Settings stay on this server, in /opt/shop/env (only "deploy" can read them); never in GitHub.
# Every question may be skipped with Enter and answered later with: sudo nano /opt/shop/env/<file>.
# For tests, an answer can come from the environment instead: ANSWER_<NAME>, e.g. ANSWER_ADMIN_EMAIL, and for a setting in
# adventure.env ANSWER_ADVENTURE_<NAME>.
set -euo pipefail

mode=${1:-install}
[[ $mode == install || $mode == adventure || $mode == check ]] || { echo "usage: install.sh [adventure|check]" >&2; exit 2; }
((EUID == 0)) || { echo "run with sudo" >&2; exit 1; }
shop=${SHOP_DIR:-/opt/shop}
env=$shop/env
repo=${REPO:-anasha447/multistore-commerce}
ref=${REF:-main}
say() { echo "== $*"; }

# key=value files; a value is written once and then kept
get() { [[ -f $env/$1 ]] && sed -n "s/^$2=//p" "$env/$1" | tail -1 || true; }
put() { [[ -n $(get "$1" "$2") ]] || replace "$@"; }
replace() {
  local file=$env/$1 key=$2 value=$3
  touch "$file"
  if grep -q "^$key=" "$file"; then
    local tmp
    tmp=$(mktemp "$file.XXXX")
    awk -v k="$key" -v v="$value" 'BEGIN { FS = OFS = "=" } $1 == k { print k "=" v; next } { print }' "$file" > "$tmp"
    mv "$tmp" "$file"
  else
    echo "$key=$value" >> "$file"
  fi
}
# the stores on this server; kept once a store is added
stores=$(get postgres.env STORES)
stores=${stores:-matessa}
[[ $mode != adventure || " $stores " == *" adventure "* ]] || stores="$stores adventure"
has() { [[ " $stores " == *" $1 "* ]]; }
password() { openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | head -c 32; }
# ask <file> <KEY> <question> [default] [secret]: only when the setting is still empty
ask() {
  local file=$1 key=$2 question=$3 default=${4:-} secret=${5:-} answer name=ANSWER_$2
  [[ -n $(get "$file" "$key") ]] && return
  [[ $file == adventure.env ]] && name=ANSWER_ADVENTURE_$key
  answer=$(printenv "$name" || true)
  if [[ -z $answer && -t 0 ]]; then
    if [[ -n $secret ]]; then
      read -r -s -p "$question (hidden, Enter to skip): " answer; echo
    else
      read -r -p "$question${default:+ [$default]}: " answer
    fi
  fi
  answer=${answer:-$default}
  answer=${answer//$'\r'/}
  put "$file" "$key" "$(echo "$answer" | xargs)"
}

check() {
  local missing=0 file name key value
  for file in "$env"/*.env; do
    name=$(basename "$file")
    while IFS='=' read -r key value; do
      [[ $key =~ ^[A-Z0-9_]+$ ]] || continue
      case $key in
        QIKINK_*|UPI_*|ADVENTURE_UPI_*) continue ;;
        ADVENTURE_*) has adventure || continue ;;
      esac
      if [[ -z $value ]]; then echo "missing: $name $key"; missing=1; fi
    done < "$file"
  done
  local store domain endpoint
  for store in $stores; do
    domain=$(get platform.env "${store^^}_DOMAIN")
    [[ -z $domain || $domain =~ ^[a-z0-9.-]+\.[a-z]{2,}$ ]] || { echo "wrong: platform.env ${store^^}_DOMAIN is not a domain name"; missing=1; }
    endpoint=$(get "$store.env" R2_ENDPOINT)
    [[ -z $endpoint || $endpoint =~ ^https://[0-9a-f]{32}\.r2\.cloudflarestorage\.com$ ]] \
      || { echo "wrong: $store.env R2_ENDPOINT is not https://<account id>.r2.cloudflarestorage.com"; missing=1; }
    for key in "${store^^}_APP_IMAGE" "${store^^}_WEB_IMAGE"; do
      value=$(get platform.env "$key")
      [[ -z $value || $value =~ @sha256:[0-9a-f]{64}$ ]] || { echo "wrong: platform.env $key is not pinned by digest"; missing=1; }
    done
  done
  ((missing)) && echo "Fill these with: sudo nano $env/<file>, then run: sudo bash install.sh check" || echo "All settings are filled."
  return $missing
}

if [[ $mode == check ]]; then check; exit $?; fi
id deploy > /dev/null 2>&1 || { echo "run bootstrap.sh first" >&2; exit 1; }
[[ $mode != adventure || -n $(get platform.env MATESSA_APP_IMAGE) ]] || { echo "install Matessa first: sudo bash install.sh" >&2; exit 1; }

if [[ -n ${SRC_DIR:-} ]]; then
  src=$SRC_DIR   # tests: the files of this checkout
else
  say "the shop's files from GitHub ($repo, $ref)"
  work=$(mktemp -d)
  trap 'rm -rf "$work"' EXIT
  curl -fsSL "https://codeload.github.com/$repo/tar.gz/$ref" | tar -xz -C "$work"
  src=$(echo "$work"/*/deploy)
fi
install -d -m 755 -o deploy -g deploy "$shop"
for f in compose.yml Caddyfile deploy.sh bootstrap.sh install.sh; do
  install -m "$([[ $f == *.sh ]] && echo 755 || echo 644)" -o deploy -g deploy "$src/$f" "$shop/$f"
done
for d in postgres redis backup; do
  rm -rf "${shop:?}/$d"
  cp -r "$src/$d" "$shop/$d"
  chown -R deploy:deploy "$shop/$d"
done
install -d -m 700 -o deploy -g deploy "$env"

say "settings: what only you have (Enter skips; fill it later)"
ask platform.env MATESSA_DOMAIN "Matessa's domain" matessa.in
ask platform.env TUNNEL_TOKEN "Cloudflare tunnel token (shop-vps)" "" secret
ask matessa.env ADMIN_EMAIL "Admin email (your sign-in to the shop)"
ask matessa.env ADMIN_PASSWORD "First admin password, 12 characters or more (you change it on first sign-in)" "" secret
ask matessa.env STAFF_ALERT_EMAIL "Email for staff alerts" "$(get matessa.env ADMIN_EMAIL)"
ask matessa.env R2_ACCOUNT_ID "Cloudflare account ID (for R2; 32 letters and digits)"
ask matessa.env R2_ACCESS_KEY "R2 access key ID for matessa-media"
ask matessa.env R2_SECRET_KEY "R2 secret access key for matessa-media" "" secret
ask matessa.env SMTP_HOST "Mail server (SMTP host) of your sending service"
ask matessa.env SMTP_USER "Mail server user name"
ask matessa.env SMTP_PASSWORD "Mail server password or API key" "" secret
ask backup.env RCLONE_CONFIG_BACKUP_ACCESS_KEY_ID "R2 access key ID for shop-backups"
ask backup.env RCLONE_CONFIG_BACKUP_SECRET_ACCESS_KEY "R2 secret access key for shop-backups" "" secret
ask backup.env AGE_RECIPIENT "Backup public key (age1..., from age-keygen on your computer)"
if has adventure; then
  say "Adventure's settings: what only you have (Enter skips or takes the value in brackets)"
  ask platform.env ADVENTURE_DOMAIN "Adventure's domain" adventuredose.in
  ask adventure.env ADMIN_EMAIL "Adventure: admin email" "$(get matessa.env ADMIN_EMAIL)"
  ask adventure.env ADMIN_PASSWORD "Adventure: first admin password, 12 characters or more, not Matessa's" "" secret
  ask adventure.env STAFF_ALERT_EMAIL "Adventure: email for staff alerts" "$(get adventure.env ADMIN_EMAIL)"
  put adventure.env R2_ACCOUNT_ID "$(get matessa.env R2_ACCOUNT_ID)"
  ask adventure.env R2_ACCESS_KEY "R2 access key ID for adventure-media"
  ask adventure.env R2_SECRET_KEY "R2 secret access key for adventure-media" "" secret
  put adventure.env SMTP_HOST "$(get matessa.env SMTP_HOST)"
  put adventure.env SMTP_USER "$(get matessa.env SMTP_USER)"
  ask adventure.env SMTP_PASSWORD "Adventure: mail API key (adventure-shop)" "" secret
  ask platform.env ADVENTURE_UPI_ID "UPI ID that receives payments, like name@bank (Enter: no UPI yet, cash only)"
  ask platform.env ADVENTURE_WEB_IMAGE "Adventure storefront image (ghcr.io/...@sha256:..., Claude gives it)"
  # the same backend as Matessa's, and started by the same command from now on
  put platform.env ADVENTURE_APP_IMAGE "$(get platform.env MATESSA_APP_IMAGE)"
  put platform.env COMPOSE_PROFILES adventure
  put adventure.env STORE_NAME "Adventure Dose"
  [[ -z $(get platform.env ADVENTURE_UPI_ID) ]] || put adventure.env UPI_PAYMENTS true
fi

say "settings made here: passwords, fixed values, images"
account=$(get matessa.env R2_ACCOUNT_ID)
# the same pinned images as scripts/local/stack.mjs; the shop's own images come with the first release
put platform.env CADDY_IMAGE "caddy:2.11-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0"
put platform.env POSTGRES_IMAGE "postgres:17-alpine@sha256:f9cf3e1f0066f0eb0c48707d864f0ac5941e9ff454a072077d97a4d278d07d73"
put platform.env REDIS_IMAGE "redis:7-alpine@sha256:7f7d30b7fdd09467bac58198a1f166dd69789d348d4fe859cccb20e0cf287fbe"
put platform.env CLOUDFLARED_IMAGE "cloudflare/cloudflared:2026.11.2@sha256:55c7e3e8d89d5e8d20b75a82f3602cbf98e06db406e73e282073cfdc5a9a3af6"
ask platform.env MATESSA_APP_IMAGE "Backend image (ghcr.io/...@sha256:..., Claude gives it)"
ask platform.env MATESSA_WEB_IMAGE "Matessa storefront image (ghcr.io/...@sha256:..., Claude gives it)"
put platform.env ENV_DIR "$env"
put platform.env KEYS_DIR "$shop/keys"
put platform.env ADVENTURE_DOMAIN ""
put platform.env ADVENTURE_UPI_ID ""
put platform.env ADVENTURE_UPI_PAYEE_NAME "Adventure Dose"
put platform.env REDIS_HEALTH_PASSWORD "$(password)"
put postgres.env POSTGRES_PASSWORD "$(password)"
for file in postgres.env redis.env backup.env; do
  [[ $(get $file STORES) == "$stores" ]] || replace $file STORES "$stores"
done
put redis.env REDIS_HEALTH_PASSWORD "$(get platform.env REDIS_HEALTH_PASSWORD)"
put backup.env BACKUP_BUCKET shop-backups
put backup.env RCLONE_CONFIG_BACKUP_TYPE s3
put backup.env RCLONE_CONFIG_BACKUP_PROVIDER Cloudflare
put backup.env RCLONE_CONFIG_BACKUP_ENDPOINT "${account:+https://$account.r2.cloudflarestorage.com}"

for store in $stores; do
  S=${store^^} file=$store.env
  domain=$(get platform.env "${S}_DOMAIN")
  for kind in OWNER APP BACKUP REDIS; do put passwords.env "${S}_${kind}_PASSWORD" "$(password)"; done
  for kind in OWNER APP BACKUP; do put postgres.env "${S}_${kind}_PASSWORD" "$(get passwords.env "${S}_${kind}_PASSWORD")"; done
  put redis.env "${S}_REDIS_PASSWORD" "$(get passwords.env "${S}_REDIS_PASSWORD")"
  put backup.env "${S}_BACKUP_PASSWORD" "$(get passwords.env "${S}_BACKUP_PASSWORD")"
  name=$(get "$file" STORE_NAME); name=${name:-${store^}}
  put "$file" SPRING_PROFILES_ACTIVE prod
  put "$file" STORE_ID "$store"
  put "$file" STORE_NAME "$name"
  put "$file" STORE_PUBLIC_URL "${domain:+https://$domain}"
  put "$file" DB_URL "jdbc:postgresql://postgres:5432/$store?currentSchema=shop"
  put "$file" DB_APP_USER "${store}_app"
  put "$file" DB_APP_PASSWORD "$(get passwords.env "${S}_APP_PASSWORD")"
  put "$file" DB_OWNER_USER "${store}_owner"
  put "$file" DB_OWNER_PASSWORD "$(get passwords.env "${S}_OWNER_PASSWORD")"
  put "$file" DB_POOL_SIZE 10
  put "$file" REDIS_HOST redis
  put "$file" REDIS_PORT 6379
  put "$file" REDIS_USER "$store"
  put "$file" REDIS_PASSWORD "$(get passwords.env "${S}_REDIS_PASSWORD")"
  put "$file" JWT_PRIVATE_KEY file:/keys/jwt-private.pem
  put "$file" JWT_PUBLIC_KEY file:/keys/jwt-public.pem
  put "$file" TRUSTED_CALLER "$store-web"
  put "$file" MEDIA_STORE r2
  put "$file" R2_ENDPOINT "${account:+https://$account.r2.cloudflarestorage.com}"
  put "$file" R2_BUCKET "$store-media"
  put "$file" SMTP_PORT 587
  put "$file" SMTP_AUTH true
  put "$file" SMTP_STARTTLS true
  put "$file" MAIL_FROM "$name <orders@$domain>"

  keys=$shop/keys/$store
  if [[ ! -f $keys/jwt-private.pem ]]; then
    say "$store: sign-in keys"
    install -d -m 755 "$keys"
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$keys/jwt-private.pem" 2> /dev/null
    openssl pkey -in "$keys/jwt-private.pem" -pubout -out "$keys/jwt-public.pem"
  fi
  # the app runs as user 10001 (DEPLOYMENT 10)
  chown -R 10001:10001 "$keys"
  chmod 500 "$keys"
  chmod 400 "$keys"/*.pem
done

chown -R deploy:deploy "$env"
chmod 600 "$env"/*.env

# Postgres makes a store's database and users by itself only on its very first start: add what is missing to a running one
postgres=$(docker ps -q -f label=com.docker.compose.project=shop -f label=com.docker.compose.service=postgres)
if [[ -n $postgres ]]; then
  for store in $stores; do
    has_schema=$(docker exec "$postgres" psql -U postgres -d "$store" -Atc "select 1 from pg_namespace where nspname = 'shop'" 2> /dev/null || true)
    [[ $has_schema == 1 ]] && continue
    say "$store: database and users in the running Postgres"
    # names only on the command line: docker takes the passwords from this shell's environment
    names=()
    for kind in OWNER APP BACKUP; do
      name=${store^^}_${kind}_PASSWORD
      export "$name=$(get passwords.env "$name")"
      names+=(-e "$name")
    done
    docker exec -i -e POSTGRES_USER=postgres -e STORES="$store" "${names[@]}" "$postgres" bash -s < "$shop/postgres/init.sh"
  done
fi
echo
check || true
