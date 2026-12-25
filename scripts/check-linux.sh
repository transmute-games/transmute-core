#!/usr/bin/env bash
# Linux engine lane: runs scripts/check.sh engine inside an Ubuntu 24.04 container
# with Flox installed. Needs local Docker.
# The image is pinned; Flox is not pinned, so the lane uses the current Flox release.
# The files git would commit (tracked and untracked, minus ignored) are streamed
# into the container's /work, so host build output and macOS-only tool links never
# reach the Linux run.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
image="ghcr.io/catthehacker/ubuntu@sha256:7154a5197902e106c298da92907693aa61ca21b632dc4f824098782a64df0741"
finish() {
  local bytes
  bytes="$(docker image inspect --format '{{.Size}}' "$image" 2>/dev/null || echo 0)"
  echo "Linux check image: $((bytes / 1000000)) MB. Remove it with: docker image rm $image" >&2
}
trap finish EXIT
# CI=1 skips the Flox hook's git config line, which needs a git repository the
# container lacks.
git -C "$root" ls-files -z -co --exclude-standard \
  | COPYFILE_DISABLE=1 tar -C "$root" --null --no-xattrs -T - -cf - \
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
