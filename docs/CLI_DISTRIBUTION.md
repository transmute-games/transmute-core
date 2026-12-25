# CLI distribution

The engine and project generator have separate release histories. Engine tags use `vX.Y.Z`; CLI tags use `cli-vX.Y.Z`.

## Current CLI releases

Released CLI artifacts are on [GitHub releases](https://github.com/transmute-games/transmute-core/releases):

- `transmute-cli.jar`
- `transmute` and `transmute.bat`
- `LICENSE`
- `SHA256SUMS`

The JAR carries this repository's Gradle wrapper and the engine built from the same commit, and copies both into every new game. It requires Java 17. Keep the `transmute` wrapper beside the JAR in a directory on PATH.

## Releasing the CLI

Nothing publishes the CLI automatically. To release it, run one command on a Mac, from a clean checkout of `origin/master`:

```bash
bash scripts/release.sh
```

It needs `bellows`, `flox`, a running Docker (for the `linux` check) and a `gh` login that can publish to the repository. It does these in order and stops at the first failure:

1. Refuses a checkout with local changes, or one that is not at `origin/master`.
2. Takes the next patch version after the highest `cli-vX.Y.Z` tag on `origin`. It stops when nothing that ships changed since that tag: `packages/`, `contracts/`, the Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`) or `LICENSE`.
3. Runs the Bellows `local` profile on that commit.
4. Builds and tests the CLI at the new version, and puts the five files in `dist-release/`.
5. Shows the version, the commit, the files and their checksums, then publishes the GitHub release with generated notes. GitHub creates the tag as it publishes.

It does not ask again before publishing. For a minor or major version, push the tag to `origin/master` yourself (`git tag --no-sign cli-vX.Y.0 origin/master && git push origin cli-vX.Y.0`), then run the command: it releases the tag that the commit already carries.

A run that stops publishes nothing and creates no tag, so fix the cause and run it again. A tag you pushed yourself stays: if the fix needs a new commit, delete that tag (`git push origin :refs/tags/cli-vX.Y.0 && git tag -d cli-vX.Y.0`), then tag the new `origin/master`. If it reports an unfinished draft release, delete the draft as it says first. A commit that is already released is not released again.

## Engine releases

Engine releases remain deliberate. Update the root `build.gradle` version, test it, and tag the tested commit with `vX.Y.Z`. Change `ENGINE_VERSION` in `CliConstants.java` in the same commit; the CLI refuses to make a game when the two differ, and its test fails. New games do not download the engine, so they do not depend on [JitPack](https://jitpack.io/#transmute-games/transmute-core).

For development, use:

```bash
./gradlew :transmute-core:publishToMavenLocal
```

See [contributing](CONTRIBUTING.md) for the merge check.
