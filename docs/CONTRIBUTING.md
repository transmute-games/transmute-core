# Contributing

Run the same locked environment and commands that the merge check runs.

## Environment

```bash
flox activate
bun install --frozen-lockfile
bunx playwright install chromium
bun run check
```

Flox provides JDK 17, Bun, Node.js, Python 3.12, Clang, CMake, ShellCheck, and GNU Make. Commit `.flox/env/manifest.toml` and `manifest.lock` when changing tools. Activation installs the repository's pre-commit hook for local checkouts. The website can run as a Flox service with `flox services start website`.

## Checks and hooks

`bun run check` and `.githooks/pre-commit` both call `scripts/check.sh`. The hook requires a fully staged worktree so it validates exactly what will be committed. Stage or stash outstanding edits first. You can install hooks manually with `bun run hooks:install`.

| Command | Checks |
| --- | --- |
| `bash scripts/check.sh docs` | Markdown, local links, real Mermaid rendering, LOC budgets, shell scripts |
| `bash scripts/check.sh engine` | Java engine/CLI, Python tests, JavaScript/TypeScript tests, C tests, and all language examples |
| `bash scripts/check.sh web` | Code highlighting, lint, TypeScript, static build, browser journeys and accessibility |
| `bash scripts/check.sh release` | The CLI release command and `install-cli.sh`, against local stand-ins; publishes nothing |

The engine group publishes `transmute-core` into `build/maven-local` inside the checkout, not the shared `~/.m2`, so other projects on this computer keep the engine they were built against. External links are not fetched by local link validation; network availability is not a documentation correctness test.

## Merge check

Bellows profile `local` in `.bellows.yml` is the only merge check. The repository runs no hosted workflows. It runs the install, browser, docs, web, engine, release and linux checks. The linux check runs `scripts/check-linux.sh`, which runs the engine group in an Ubuntu container with Flox; it needs Docker running and adds about three minutes and up to 8 GB. When it ends, it prints the image's size and the command that removes it, `docker image rm ghcr.io/catthehacker/ubuntu@sha256:7154a5197902e106c298da92907693aa61ca21b632dc4f824098782a64df0741`. Before merging, after committing:

```bash
bellows verify --repository transmute-games/transmute-core --base origin/master --profile local
```

## Keep it lean

New website source files have a 300-line limit, with 2,750 total lines for the app and shared components/styles. Repository scripts have a 700-line total budget and the same file limit. The README stays under 80 lines. Generated files and lockfiles are excluded. These limits do not retroactively rewrite the Java engine. Split cohesive responsibilities rather than minifying code to satisfy a limit.

## Releases

Nothing publishes the CLI automatically. `bash scripts/release.sh` publishes it from `master`; see [CLI distribution](CLI_DISTRIBUTION.md#releasing-the-cli).

Engine releases remain deliberate. Update the root `build.gradle` version, test it, and tag the tested commit with `vX.Y.Z`. Engine Maven versions remain separate from CLI releases; do not silently bump them with CLI releases.

## Pull requests

Use conventional commit messages under 72 characters. Describe the user-visible behavior and verification. Do not commit secrets, generated build directories, or dependency folders. Make changes on a branch and run the Bellows merge check before merging.
