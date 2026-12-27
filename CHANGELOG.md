# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Multi-language monorepo: Java under `packages/java`, plus Python / JavaScript / TypeScript / C agent-subset ports
- Shared `contracts/` for GameSpec + PlaytestScript
- Examples under `examples/java|python|javascript|typescript`
- GameSpec `spawn.*` / `trigger.*` / `state.initial`; World find/remove by name
- `SpriteAtlas` grid helper; `PlaytestRecorder` for script capture
- Agent eval fixtures: collect-coin, platformer-jump, menu-state
- CLI templates aligned with examples (GameHarness, GameSpec, Camera)
- `@Deprecated` on `ecs.Object` / `Mob` and `level.Level` / `TiledLevel`
- Tutorials 01–07 rewritten for Manager / World / Body2D / GameSpec / PlaytestScript
- `AudioProbe` + `AudioPlayer.setMuted` for headless audio cue asserts
- Agent eval fixtures under `eval/` with CI via `scripts/agent-eval.sh`
- Headless verify loop: `GameHarness`, `FrameAssert`, `stepFrame` / `initForHarness`, headless still renders into `Context`
- `SimulatedInput` auto-installed in headless mode; `Manager.getInputHandler()`
- `AssetPack` manifest loader + bundled default `fonts/font.png`
- `GameSpec` properties manifest → `GameConfig` + assets
- `Manager.bootstrapDefaults()` authoring seam
- `World` tile-grid + Actor module for top-down games
- `Body2D` platformer physics body
- GameSpec `world.*` keys → `createWorld()`
- GameSpec `spritesheet.*` → AssetPack image registration
- `PlaytestScript` data-driven headless playthroughs
- `.cursor/skills/build-transmute-game` agent skill
- `examples/java/hello`, `examples/java/platformer`, `examples/java/rpg` with headless playtests
- `docs/AUTHORING.md` canonical vs legacy module map
- `AGENTS.md` and `CONTEXT.md` for agent-autonomous authoring
- CLI templates emit `gamespec.properties`, `--headless`, real Gradle wrapper copy, `verifyHeadless` task
- `Collision.resolveAabb` and CI smoke workflow

### Fixed

- `StateManager.pop()` is public (tutorials were calling a private method)
- `TiledLevel` extension check used `||` and always rejected valid files
- `Mob` tile collision sampled tiles incorrectly
- Asset paths no longer force-lowercased (case-sensitive filesystems)
- `ObjectManager` encapsulates its list; implements `IObjectManager`
- New projects from the CLI templates and the Java examples fill the window and show their text, drawn with a font sheet that holds real letters and punctuation
- A missing sound logs a warning instead of stopping the game
- `AssetManager` returns loaded pictures, sprite sheets and the default font by name, and `null` for unknown names
- Sprites draw without a display, and keep the right part when leaving the left or top edge
- Loading a manifest after the default font no longer makes text disappear
- The engine README's quick start names the published version and shows its text, and tutorial 2's sprite sheet example compiles
- Games made with the CLI start with `./gradlew run` in any folder, without Gradle installed: the CLI carries the Gradle wrapper, with its Windows script, and the engine it was built with
- The cookbook's manifest loads the sheet its sprite atlas example uses
- Tutorial 2's walk and the cookbook's sprite atlas example animate at the speed they state and keep looping, instead of standing still
- The CLI README's command for sharing a game works: `./gradlew distZip`, which every new game already has, replaces `./gradlew fatJar`, which none had
- The CLI README's lists of what each template includes, and its RPG example, name what a new game has, instead of `Entity` and `TileMap` classes that none had
- `transmute new` makes the game from the template picked at its prompt, instead of always from the default or the one given with `-t`
- `transmute new` without `-y` uses the defaults when nothing can answer its questions, such as in a script, instead of stopping with a Java stack trace
- `transmute new` says in one line why it could not make a game, such as a folder that already exists, instead of adding a Java stack trace
- Platformer and RPG games made with `transmute new` use the screen width typed at its prompt, instead of always 320x240, and the size it shows is the size of the game
- Changing `width`, `height` or `scale` in a new game's `gamespec.properties` changes the size of that game, instead of having no effect
- Changing `clear.r`, `clear.g` or `clear.b` in a new game's `gamespec.properties` changes its background and passes `./gradlew verifyHeadless` in every template, instead of having no effect on a platformer game and failing that check in an RPG game
- Changing `clear.r`, `clear.g` or `clear.b` in the `gamespec.properties` of the collect-coin or menu-state eval fixture, or of a game copied from one, changes its background and passes `./gradlew verifyHeadless`, instead of failing that check in collect-coin and having no effect on menu-state
- Changing `spawn.player` or `spawn.player.color` in a new RPG game's `gamespec.properties` changes where its player starts and its color, instead of having no effect
- Changing `width`, `height` or `scale` in the `gamespec.properties` of a Java example or eval fixture, or of a game copied from one, changes its size, instead of having no effect
- A Java game whose `init()` throws logs why, closes its window and ends with exit code 1, instead of leaving a blank window open. A game with `stopOnException(false)` still goes on after an exception
- Changing `clear.r`, `clear.g` or `clear.b` in the `gamespec.properties` of the Java platformer example, or of a game copied from it, changes its background, instead of having no effect
- A Java game that calls `pause()` and `resume()` from its window focus hooks, as the example in `WindowEventCallbacks` does, starts without an exception in its terminal. Both focus hooks now wait until `init()` is done
- A Java game whose `onEngineStart()`, `update()` or `render()` throws logs why, closes its window and ends with exit code 1, instead of leaving a frozen window open. The code that creates the game can still catch an exception from `onEngineStart()`. After a failed `update()` or `render()` it calls `onShutdown()` first, so the game can save. A game with `stopOnException(false)` still goes on after an exception, now also after one in `onEngineStart()`
- Closing a Java game's window before `init()` is done no longer calls `onWindowClosing()`, so a game that saves there keeps the player's saved progress instead of replacing it with values it has not loaded yet. The window now also closes when that hook would have thrown because `init()` was not done
- A Java game that quits with `shutdown()` ends without an exception in its terminal from an `update()` or `render()` that was still running. Neither starts again after the call, and one that is running on another thread is finished before `onShutdown()` runs and the window closes. That wait ends after a second, and there is none when `update()` or `render()` ended the program with `System.exit()`. An `update()` or `render()` that calls `shutdown()` itself can still look up its loaded pictures, sounds and fonts by name until it ends
- Setting `clear.a` below 255 in the `gamespec.properties` of a Java game no longer fails its tests and `./gradlew verifyHeadless`. `GameSpec.getClearColor()` now returns the background as the game shows it, blended over black, instead of the color before blending
- A Java game whose `onWindowClosing()` throws while the player closes its window, for example because it cannot save on a full disk, logs why, closes its window and ends with exit code 1, instead of staying open after every click on the close button. A game with `stopOnException(false)` ends then too
- A Java game that clears its screen with a see-through color, through `Context.clear(color)` or `setClearColor(color)`, shows only the current frame in its window, so nothing that moves leaves a trail. The window shows that color blended over black, so a half see-through background is darker than before, when earlier frames built it up to the full color
- A Java game that quits with `shutdown()` and whose `onShutdown()` throws, for example because it cannot save on a full disk, logs why, closes its window and ends with exit code 1, instead of leaving a frozen window open. A game with `stopOnException(false)` ends then too. `shutdown()` no longer passes that exception on: a game that handles a failed save itself catches it in `onShutdown()`
- A Java game ends when its player closes the window while another thread is inside `shutdown()`, and when a shutdown hook of the program calls `shutdown()`, instead of staying open until the player forces it to quit. Losing the window's focus during such a save no longer freezes a game that calls `pause()` then. On another thread than the window's own, `shutdown()` may now return just before the window is gone
- A Java game whose player closes the window while another thread is still in `onShutdown()`, after `shutdown()` or after a failed `update()` or `render()`, ends only after that method has returned, instead of cutting off a save halfway. The window stays open until then, so an `onShutdown()` that never returns now keeps it open. A save that fails meanwhile ends the game with exit code 1. If the player clicks the close button again while the window waits, `onWindowClosing()` is not called again. While a game quits, `pause()` and `resume()` now return at once, so a game that calls them when its window's focus changes no longer freezes when its save shows a dialog
- A Java game whose `onWindowClosing()` calls `shutdown()` while another thread is still in `onShutdown()` finishes that save and ends, also when the save shows a dialog or needs the window's thread in another way, instead of staying open until the player forces it to quit and loses the save. `shutdown()` now handles the window's events while it waits there. A further click on the close button has no effect until the first one is handled, so what `onWindowClosing()` does after `shutdown()` is not cut off. A save that takes long is no longer cut off either in a game that disposes of its own window when the player closes it. `start()` does nothing while `shutdown()` waits for the last `update()` or `render()`, instead of starting the game again while it quits
- A Java game whose player closes the window during `onShutdown()` also finishes that save and ends in two more cases. One is an `onWindowClosing()` that is a `synchronized` method, or calls `shutdown()` in one, while the save shows a dialog: the game no longer freezes. The other is a save that runs on the window's own thread and handles window events meanwhile: the program no longer ends halfway through it. `onWindowClosing()` is now called only after `onShutdown()` has returned. It is not called if `onShutdown()` throws, or if a failed `update()` or `render()` ends the game
- A Java game whose `onShutdown()` shows a dialog no longer freezes when another thread than the window's own quits it and its `onWindowFocusLost()` or `onWindowFocusGained()` is a `synchronized` method or calls one. Such a dialog takes the focus from the window. These two methods are no longer called once the game quits, also not when its window closes. If one is still running at that moment, `shutdown()` on another thread waits up to a second for it to end, as it does for an `update()` or `render()`
- A Java game whose shutdown hook calls `shutdown()`, so that it also saves on Ctrl+C, no longer freezes when the player closes its window and `onShutdown()` shows a dialog. The engine now ends the program from another thread than the window's own after a click on the close button. A game that calls `System.exit()` itself on the window's thread, for example in `onWindowClosing()`, still freezes then and calls `shutdown()` there instead
- A Java game that quits with `shutdown()` before `init()` and `onGameLoopStart()` are done, for example from a shutdown hook when the player presses Ctrl+C or closes the window while it loads, no longer calls `onShutdown()`. A game that saves there keeps the player's saved progress instead of replacing it with values it has not loaded yet. A game that calls `shutdown()` itself so early now closes what it has opened by then before that call, because a background thread left running keeps the program alive

### Changed

- Manager is the documented authoring seam; GameContext is internal DI
- CLI default dependency coord: `games.transmute:transmute-core` (mavenLocal-friendly)
- New games take the engine from Maven Local or their own `libs/` folder, and no longer list JitPack, which has no engine build
- **Behavior change:** `scale` only enlarges the window. A game with `scale` above 1 now draws on its full configured width and height, not that size divided by `scale`
- **Behavior change:** `Animation` frame times are milliseconds everywhere, as `SpriteAtlas` and `SpriteManager` already said. Multiply by 1000 any frame time you passed in seconds to `Animation`, `addFrame` or `Spritesheet.generateAnimation`

## [1.0.1] - 2026-01-13

### Added

- IRenderer interface implementation for Context class
- Integer overload for `renderRectangle` method in Context
- `getClearColor` getter method in Context for accessing the clear color

### Changed

- Updated documentation and branding references to "Transmute Core"

## [1.0.0] - 2025-01-13

### Added

- Initial release of Transmute Core engine
- Standalone CLI distribution with JitPack integration
- Custom pixel buffer rendering system with 32-bit ARGB format
- Fixed timestep game loop (60 FPS default)
- Manager system for centralized subsystem coordination
- State management system for game states (menus, gameplay, pause)
- Asset management with deferred loading
- Input handling for keyboard and mouse
- Sprite sheet and animation system
- Level system with tile-based level support
- Custom binary serialization system (TinyDatabase)
- A* pathfinding for grid-based navigation
- Comprehensive documentation and tutorials

[Unreleased]: https://github.com/transmute-games/transmute-core/compare/v1.0.1...HEAD
[1.0.1]: https://github.com/transmute-games/transmute-core/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/transmute-games/transmute-core/releases/tag/v1.0.0
