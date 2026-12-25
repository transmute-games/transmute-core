# CLI distribution

The engine and project generator have separate release histories. Engine tags use `vX.Y.Z`; CLI tags use `cli-vX.Y.Z`.

## Automatic CLI releases

Every successful push CI run on `master` can create the next CLI patch tag. Auto-release first checks that the tested commit is still the branch head. It then dispatches `release-cli.yml` explicitly.

The release workflow checks out the tag, runs CLI tests, builds the fat JAR with `-PreleaseVersion`, and verifies that the executable reports that version. It uploads:

- `transmute-cli.jar`
- `transmute` and `transmute.bat`
- `LICENSE`
- `SHA256SUMS`

The JAR carries this repository's Gradle wrapper and the engine built from the same commit, and copies both into every new game. It requires Java 17. Keep the `transmute` wrapper beside the JAR in a directory on PATH. Download artifacts from [GitHub releases](https://github.com/transmute-games/transmute-core/releases).

## Retry a release

Rerun the failed auto-release run, or dispatch an existing stable tag:

```bash
gh workflow run release-cli.yml --ref master -f tag=cli-v1.0.2
```

Use the tag that actually needs recovery. The workflow validates the `cli-vX.Y.Z` format, requires the tag to exist, and replaces assets when retried. It never moves an existing tag.

## Engine releases

Engine releases remain deliberate. Update the root `build.gradle` version, test it, and tag the tested commit with `vX.Y.Z`. Change `ENGINE_VERSION` in `CliConstants.java` in the same commit; the CLI refuses to make a game when the two differ, and its test fails. New games do not download the engine, so they do not depend on [JitPack](https://jitpack.io/#transmute-games/transmute-core).

For development, use:

```bash
./gradlew :transmute-core:publishToMavenLocal
```

See [contributing](CONTRIBUTING.md) for the complete CI and release flow.
