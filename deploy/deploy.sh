#!/bin/bash
# Moves the running stores to new images, one service at a time (DEPLOYMENT 6).
#   deploy.sh backend=<image>@sha256:<digest> matessa-web=<image>@sha256:<digest> adventure-web=<image>@sha256:<digest>
# Give only the parts that changed; the others are not touched. A lone image is the backend (older form).
# Backend first, in every store, then the storefronts. For each service: start the new image, wait for it,
# check a page and the API through Caddy. One that fails goes back to its previous image, and the release stops there.
# A backup is taken before a backend release (migrations); a storefront has no data.
# A store that is not running gets the new image written down only, for when it starts.
# Run from the stack's folder (/opt/shop). COMPOSE overrides how compose is called (the local stack and the tests do).
set -euo pipefail

usage="usage: deploy.sh [backend=|matessa-web=|adventure-web=]<image>@sha256:<digest> ..."
(($#)) || { echo "$usage" >&2; exit 2; }

backend="" matessa_web="" adventure_web=""
for arg in "$@"; do
  [[ $arg == *=* ]] || arg="backend=$arg"
  part=${arg%%=*} image=${arg#*=}
  [[ $image =~ ^[a-z0-9./_:-]+@sha256:[0-9a-f]{64}$ ]] || { echo "deploy by digest only: $image" >&2; exit 2; }
  case $part in
    backend) backend=$image ;;
    matessa-web) matessa_web=$image ;;
    adventure-web) adventure_web=$image ;;
    *) echo "unknown part: $part ($usage)" >&2; exit 2 ;;
  esac
done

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
# A storefront has no health check, so each path gets a few tries while it starts.
check() {
  local store=$1 domain=$2 paths path try
  local -
  set -f  # the paths hold "?", which must not match files
  paths=$(setting "${store^^}_CHECK_PATHS")
  for path in ${paths:-/ /api/bff/api/products?size=1}; do
    for ((try = 1; ; try++)); do
      "${compose[@]}" exec -T caddy wget -q -O - -T 10 \
        --header "Host: $domain" --header "Cf-Connecting-Ip: 127.0.0.1" "http://localhost$path" > /dev/null && break
      ((try < ${CHECK_TRIES:-10})) || { say "$domain$path did not answer"; return 1; }
      sleep 3
    done
  done
}

running=$("${compose[@]}" ps --services --status running)
grep -q -- '-app$' <<< "$running" || { echo "no store is running" >&2; exit 1; }
stores="matessa adventure"

# move <store> <service> <variable> <image>
move() {
  local store=$1 service=$2 variable=$3 image=$4 previous domain
  previous=$(setting "$variable")
  domain=$(setting "${store^^}_DOMAIN")
  if [[ $previous == "$image" ]]; then
    say "$service already runs $image"
    return
  fi
  set_setting "$variable" "$image"
  if ! grep -qx -- "$service" <<< "$running"; then
    say "$service is not running: $image is written down for when it starts"
    return
  fi
  say "$service: $previous -> $image"
  if "${compose[@]}" up -d --no-deps --wait --wait-timeout 90 "$service" && check "$store" "$domain"; then
    say "$service is healthy on the new image"
  else
    say "$service failed: back to $previous"
    "${compose[@]}" logs --tail 15 --no-log-prefix "$service" || true
    set_setting "$variable" "$previous"
    "${compose[@]}" up -d --no-deps --wait --wait-timeout 90 "$service"
    check "$store" "$domain" && say "$service is back on $previous"
    exit 1
  fi
}

for image in $backend $matessa_web $adventure_web; do
  docker pull -q "$image" > /dev/null
done
if [[ -n $backend ]]; then
  say "backup before the release"
  "${compose[@]}" run --rm -T backup once
  for store in $stores; do
    move "$store" "$store-app" "${store^^}_APP_IMAGE" "$backend"
  done
fi
[[ -z $matessa_web ]] || move matessa matessa-web MATESSA_WEB_IMAGE "$matessa_web"
[[ -z $adventure_web ]] || move adventure adventure-web ADVENTURE_WEB_IMAGE "$adventure_web"
say "release done"
