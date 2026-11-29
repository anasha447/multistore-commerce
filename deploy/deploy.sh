#!/bin/bash
# Moves every running store to one backend image, one store at a time (DEPLOYMENT 6).
#   deploy.sh <image>@sha256:<digest>
# For each store: back up, start the new image, wait up to 90 s for readiness, check a page and the API
# through Caddy. A store that fails goes back to its previous image, and the release stops there.
# Run from the stack's folder (/opt/shop). COMPOSE overrides how compose is called (the local stack does).
set -euo pipefail

image=${1:?usage: deploy.sh <image>@sha256:<digest>}
[[ $image =~ ^[a-z0-9./_:-]+@sha256:[0-9a-f]{64}$ ]] || { echo "deploy by digest only: $image" >&2; exit 2; }

env_file=${PLATFORM_ENV:-env/platform.env}
read -r -a compose <<< "${COMPOSE:-docker compose --env-file $env_file}"
setting() { sed -n "s/^$1=//p" "$env_file" | tail -1; }
set_setting() {
  local tmp
  tmp=$(mktemp "$env_file.XXXX")
  grep -v "^$1=" "$env_file" > "$tmp" || true
  echo "$1=$2" >> "$tmp"
  chmod 600 "$tmp"
  mv "$tmp" "$env_file"
}
say() { echo "$(date -u +%FT%TZ) $*"; }

# a page and the API, the way a visitor reaches them; the header is the one the tunnel adds.
# <STORE>_CHECK_PATHS in platform.env replaces the default list for one store.
check() {
  local store=$1 domain=$2 paths path
  local -
  set -f  # the paths hold "?", which must not match files
  paths=$(setting "${store^^}_CHECK_PATHS")
  for path in ${paths:-/ /api/bff/api/products?size=1}; do
    "${compose[@]}" exec -T caddy wget -q -O - -T 10 \
      --header "Host: $domain" --header "Cf-Connecting-Ip: 127.0.0.1" "http://localhost$path" > /dev/null \
      || { say "$domain$path did not answer"; return 1; }
  done
}

stores=$("${compose[@]}" ps --services --status running | sed -n 's/-app$//p')
[[ -n $stores ]] || { echo "no store is running" >&2; exit 1; }

docker pull -q "$image" > /dev/null
say "backup before the release"
"${compose[@]}" run --rm -T backup once

for store in $stores; do
  variable=${store^^}_APP_IMAGE
  previous=$(setting "$variable")
  domain=$(setting "${store^^}_DOMAIN")
  if [[ $previous == "$image" ]]; then
    say "$store already runs $image"
    continue
  fi
  say "$store: $previous -> $image"
  set_setting "$variable" "$image"
  if "${compose[@]}" up -d --no-deps --wait --wait-timeout 90 "$store-app" && check "$store" "$domain"; then
    say "$store is healthy on the new image"
  else
    say "$store failed: back to $previous"
    "${compose[@]}" logs --tail 15 --no-log-prefix "$store-app" || true
    set_setting "$variable" "$previous"
    "${compose[@]}" up -d --no-deps --wait --wait-timeout 90 "$store-app"
    check "$store" "$domain" && say "$store is back on $previous"
    exit 1
  fi
done
say "release done"
