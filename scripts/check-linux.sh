#!/usr/bin/env bash
# Linux engine lane: runs scripts/check.sh engine inside an Ubuntu 24.04 container
# with Flox installed, as Ember's scripts/check-linux.sh does. Needs local Docker.
# The image is pinned by digest so the lane is reproducible. The files git would
# commit (tracked and untracked, minus ignored) are streamed into the container's
# /work, so host build output and macOS-only tool links never reach the Linux run.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
image="ghcr.io/catthehacker/ubuntu@sha256:7154a5197902e106c298da92907693aa61ca21b632dc4f824098782a64df0741"
# CI=1 skips the Flox hook's git config line, so the container never writes
# core.hooksPath into any git configuration.
git -C "$root" ls-files -z -co --exclude-standard \
  | tar -C "$root" --null -T - -cf - \
  | docker run --rm -i -e CI=1 "$image" bash -c '
  set -euo pipefail
  mkdir -p /work && tar -C /work -xf - && cd /work
  case "$(uname -m)" in
    x86_64) flox_arch=x86_64 ;;
    aarch64) flox_arch=aarch64 ;;
    *) echo "no Flox package for $(uname -m)" >&2; exit 1 ;;
  esac
  curl -fsSL -o /tmp/flox.deb "https://downloads.flox.dev/by-env/stable/deb/flox.${flox_arch}-linux.deb"
  sudo apt-get install -y /tmp/flox.deb >/dev/null
  flox activate -- bash scripts/check.sh engine
'
