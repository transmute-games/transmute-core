# <img src="assets/logo.svg" alt="" width="44" height="44" align="absmiddle"> Transmute Core

<picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="assets/banner.png">
  <img src="assets/banner.gif" width="800" alt="Transmute Core: sprites, physics, worlds, screens, sound, playtests, starters and languages. A menu of the eight features beside a window that plays each one.">
</picture>

[![Java 17 or newer](https://img.shields.io/badge/Java%2017%2B-engine-B7D99E?style=flat-square&labelColor=17231A&logo=openjdk&logoColor=B7D99E)](https://adoptium.net/)
[![Built with Gradle](https://img.shields.io/badge/Gradle-build-B7D99E?style=flat-square&labelColor=17231A&logo=gradle&logoColor=B7D99E)](build.gradle)
[![Tooling runs on Bun](https://img.shields.io/badge/Bun-tooling-B7D99E?style=flat-square&labelColor=17231A&logo=bun&logoColor=B7D99E)](package.json)
[![Developed with Flox](https://img.shields.io/badge/Flox-dev%20env-B7D99E?style=flat-square&labelColor=17231A)](.flox/env/manifest.toml)
[![Latest CLI release](https://img.shields.io/github/v/release/transmute-games/transmute-core?filter=cli-*&label=CLI&style=flat-square&labelColor=17231A&color=B7D99E)](https://github.com/transmute-games/transmute-core/releases)
[![PolyForm Shield 1.0.0 license](https://img.shields.io/badge/PolyForm%20Shield-license-B7D99E?style=flat-square&labelColor=17231A)](LICENSE)

A focused Java engine for **2D pixel games**, with a fixed timestep loop,
pixel rendering, sprites, audio, tile worlds, and physics. The core has no
external runtime dependencies. The CLI scaffolds basic, platformer, and RPG games.

Build through `Manager`, declare resources with `GameSpec`, and verify behavior
with `GameHarness`, simulated input, pixel assertions, and audio probes—without a display.

Python, JavaScript, TypeScript, and C implement a shared headless authoring subset.
See [language packages and examples](examples/README.md) and [portable contracts](contracts/).

## Start building

With [Flox](https://flox.dev/docs/install-flox/) installed:

```bash
flox activate
./gradlew :transmute-core:publishToMavenLocal
cd examples/java/hello
./gradlew test verifyHeadless
./gradlew run
```

Or install Java 17 and run the same Gradle commands without Flox.
The windowed `run` task requires a display; verification does not.

## Find your next step

- [Documentation](docs/README.md): setup, tutorials, and recipes.
- [API reference](docs/api/README.md): lifecycle, assets, worlds, and testing.
- [Examples](docs/EXAMPLES.md): verified starting points for your game.
- [Architecture](docs/ARCHITECTURE.md): how the engine fits together.
- [Contributing](docs/CONTRIBUTING.md): Flox, hooks, local Bellows checks, releases, and LOC budgets.
- [Website development](docs/WEBSITE.md): Bun commands and content editing.

## License

[PolyForm Shield 1.0.0](LICENSE) · Copyright © 2026 transmute-games.
