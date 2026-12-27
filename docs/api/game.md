# Game lifecycle

Configure an instance with `GameConfig`, then implement the three game callbacks. This example shows the authoring surface; supply your own rendering and main method.

## Configuration

```java
GameConfig config = new GameConfig.Builder()
    .title("My Game").version("0.1.0")
    .size(320, 180).scale(3)
    .showStartScreen(false)
    .build();
```

The logical pixel surface is 320 × 180. Scale controls the window size. For CI, add `.headless(true)` and drive frames through the harness instead of opening a window.

## Callbacks

```java
@Override
public void init() {
    getManager().bootstrapDefaults();
}

@Override
public void update(Manager manager, double delta) {
    // Read input and advance game logic.
}

@Override
public void render(Manager manager, IRenderer renderer) {
    Context context = (Context) renderer;
    // Draw the current game state.
}
```

Imports come from `TransmuteCore.core` for `TransmuteCore`, `GameConfig`, and `Manager`; `IRenderer` is in `TransmuteCore.core.interfaces.services`, and `Context` is in `TransmuteCore.graphics`.

If `init()`, `update` or `render` throws, the game logs why, closes its window and ends with exit code 1. To go on instead, catch the exception where it is thrown, or build the configuration with `.stopOnException(false)`. A Java `Error`, such as a static field that fails to load, always ends the game.

`onEngineStart()` runs inside the game's constructor. If it throws, the game logs why, closes its window and passes the exception on to the code that creates the game. A `main` method that does not catch it then ends with exit code 1. With `.stopOnException(false)` the game goes on after an exception here too.

After a failed `update` or `render`, the engine calls `onShutdown()` before it ends the game, so a game that saves its progress there keeps it. The failed method may have stopped halfway through a change. `onShutdown()` is not called when `onEngineStart()` or `init()` fails, because the game may not have loaded any progress yet.

A game quits by calling `shutdown()`, which also calls `onShutdown()`. An `update` or `render` that calls it runs on to its end, and can still look up its loaded assets by name until then. If `onShutdown()` throws, for example because the disk is full, the game logs why, closes its window and ends with exit code 1, also with `.stopOnException(false)`. A program that is already ending, for example because it called `System.exit()`, keeps its own exit code. `shutdown()` does not pass the exception on, so to handle a failed save yourself, catch it in `onShutdown()`.

If the player closes the window while another thread is quitting the game, the program ends only after `onShutdown()` has returned, so a save that is still being written is finished. The window stays open until then. That is also so if your `onWindowClosing()` calls `shutdown()`. `onShutdown()` may show a dialog meanwhile, unless `onWindowClosing()` calls `shutdown()` in a `synchronized` method of your game.

A game that implements `onWindowClosing()` can also save its progress there when the player closes the window. If the player closes the window while the game is still loading, before `init()` and `onGameLoopStart()` are done, the game ends without that call, for the same reason. If `onWindowClosing()` throws, for example because the disk is full, the game logs why, closes its window and ends with exit code 1, also with `.stopOnException(false)`.

## Services

Use `manager.getAssetManager()`, `getStateManager()`, `getObjectManager()`, and `getInputHandler()`. Bootstrap defaults before accessing default services. Prefer `getInputHandler()` because headless mode supplies a `SimulatedInput` implementation.

Use [assets and manifests](assets.md) next, or copy the complete [hello example](../../examples/java/hello).
