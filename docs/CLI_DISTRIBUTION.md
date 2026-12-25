# CLI distribution

The engine and project generator have separate release histories. Engine tags use `vX.Y.Z`; CLI tags use `cli-vX.Y.Z`.

## Current CLI releases

Nothing publishes the CLI automatically. The hosted release workflows were removed with the move to the local Bellows merge check. Until the local release command lands, CLI installs stay at `cli-v1.0.5`, and no new `cli-v` tag is created.

Released CLI artifacts are on [GitHub releases](https://github.com/transmute-games/transmute-core/releases):

- `transmute-cli.jar`
- `transmute` and `transmute.bat`
- `LICENSE`
- `SHA256SUMS`

The JAR carries this repository's Gradle wrapper and the engine built from the same commit, and copies both into every new game. It requires Java 17. Keep the `transmute` wrapper beside the JAR in a directory on PATH. Download artifacts from [GitHub releases](https://github.com/transmute-games/transmute-core/releases).

## Engine releases

Engine releases remain deliberate. Update the root `build.gradle` version, test it, and tag the tested commit with `vX.Y.Z`. Change `ENGINE_VERSION` in `CliConstants.java` in the same commit; the CLI refuses to make a game when the two differ, and its test fails. New games do not download the engine, so they do not depend on [JitPack](https://jitpack.io/#transmute-games/transmute-core).

For development, use:

```bash
./gradlew :transmute-core:publishToMavenLocal
```

See [contributing](CONTRIBUTING.md) for the merge check and the release flow.
