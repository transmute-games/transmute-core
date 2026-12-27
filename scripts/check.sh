#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# The engine publishes into a Maven folder inside this checkout, not the shared
# ~/.m2 that other projects' builds read. It is passed as a Gradle system
# property on the command line: GRADLE_OPTS breaks on paths with spaces.
maven_local="$PWD/build/maven-local"
case "${1:-all}" in
  docs)
    bun run check:docs
    bun run check:budget
    shellcheck scripts/check.sh scripts/check-linux.sh scripts/release.sh scripts/agent-eval.sh assets/banner/draw.sh .githooks/pre-commit
    ;;
  java|engine)
    ./gradlew "-Dmaven.repo.local=$maven_local" build :transmute-core:publishToMavenLocal
    for example in hello platformer rpg; do
      (cd "examples/java/$example" && ./gradlew "-Dmaven.repo.local=$maven_local" test verifyHeadless)
    done
    python3 -m venv .venv-eval
    .venv-eval/bin/pip install -e "packages/python[dev]"
    .venv-eval/bin/pytest -q packages/python
    ./scripts/agent-eval.sh
    ;;
  release)
    bun test tests/release.test.ts tests/install-cli.test.ts
    ;;
  web)
    bun test tests/code.test.ts tests/search.test.ts
    bun run check:web
    bun run test:web
    ;;
  all)
    for check in docs engine web release; do bash scripts/check.sh "$check"; done
    ;;
  *) echo "Usage: $0 [docs|engine|web|release|all]" >&2; exit 2 ;;
esac
