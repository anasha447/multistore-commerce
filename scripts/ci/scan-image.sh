#!/usr/bin/env bash
# Fails when a local image has a high or critical finding that an update fixes. The scanner's version is only here.
#   scripts/ci/scan-image.sh shop-backend:local
set -euo pipefail
docker run --rm -v /var/run/docker.sock:/var/run/docker.sock \
  ghcr.io/aquasecurity/trivy@sha256:8f6bb947dbc528902e11f2f5be52f7b519f6a39d5d148f41166f2040499768fb \
  image --exit-code 1 --severity HIGH,CRITICAL --ignore-unfixed --no-progress "$1"
