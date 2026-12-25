#!/usr/bin/env bash
# Linux engine lane: runs scripts/check.sh engine inside an Ubuntu 24.04 container
# with Flox installed, as Ember's scripts/check-linux.sh does. Needs local Docker.
# The image is pinned by digest so the lane is reproducible; the checkout is
# mounted, not copied, so a failure leaves the same files behind.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
# A worktree's .git file names its shared git directory by absolute path, so
# both paths are mounted where they are on the host.
common="$(cd "$root" && cd "$(git rev-parse --git-common-dir)" && pwd)"
image="ghcr.io/catthehacker/ubuntu@sha256:7154a5197902e106c298da92907693aa61ca21b632dc4f824098782a64df0741"
# CI=1 skips the Flox hook's git config line, so the container never writes
# core.hooksPath into the mounted checkout's shared git configuration.
docker run --rm -e CI=1 -v "$root:$root" -v "$common:$common" -w "$root" "$image" bash -c '
  set -euo pipefail
  git config --global --add safe.directory "*"
  case "$(uname -m)" in
    x86_64) flox_arch=x86_64 ;;
    aarch64) flox_arch=aarch64 ;;
    *) echo "no Flox package for $(uname -m)" >&2; exit 1 ;;
  esac
  curl -fsSL -o /tmp/flox.deb "https://downloads.flox.dev/by-env/stable/deb/flox.${flox_arch}-linux.deb"
  sudo apt-get install -y /tmp/flox.deb >/dev/null
  flox activate -- bash scripts/check.sh engine
'
