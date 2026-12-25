#!/usr/bin/env bash
# Pushes a local image as it is, without building again, and prints its name by digest: what was scanned is what ships.
#   scripts/ci/push-image.sh shop-backend:local ghcr.io/owner/shop-backend <tag>
set -euo pipefail
from=$1 repo=$2 tag=$3
docker tag "$from" "$repo:$tag"
docker push --quiet "$repo:$tag" >&2
# one image can have a digest in several repositories: take the one just pushed
digest=$(docker image inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' "$repo:$tag" | grep -E "^$repo@sha256:[0-9a-f]{64}$" | head -1) ||
  { echo "::error::no digest for $repo:$tag after the push" >&2; exit 1; }
echo "$digest"
