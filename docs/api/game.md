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

If the game quits while it is still loading, before `init()` and `onGameLoopStart()` are done, its window closes without a call to `onShutdown()`. Otherwise a save there could replace the player's progress with values the game has not loaded yet. A game that calls `shutdown()` so early, for example in `init()` when a file is missing, first closes what it has opened itself. A background thread that it leaves running keeps the program alive without a window.

With `.stopOnException(false)` the game also goes on after a failed `init()`. `onShutdown()` and `onWindowClosing()` are called then, although the game may not have loaded any progress. Such a game checks that itself before it saves:

```java
private volatile boolean loaded; // The last line of init() sets this to true.

@Override
public void onShutdown() {
    if (loaded) saveProgress();
}
```

If the player closes the window while the game is quitting, the program ends only after `onShutdown()` has returned, so a save that is still being written is finished. The window stays open until then, and `onShutdown()` may show a dialog meanwhile. Your `onWindowClosing()` is called after that, when the window may already be gone. It is not called if `onShutdown()` throws, or if a failed `update` or `render` ends the game.

Once the game quits, your `onWindowFocusLost()` and `onWindowFocusGained()` are not called any more, also when a dialog that `onShutdown()` shows takes the focus from the window.

Another thread may also begin to quit the game while your `onWindowClosing()` is already running. If `onWindowClosing()` then calls `shutdown()`, do that outside of the `synchronized` methods of your game. `shutdown()` waits for the `onShutdown()` of the other thread there, and the dialogs of that method keep working. In a `synchronized` method they freeze, and the game does not end.

To save also when the player stops the program with Ctrl+C, call `shutdown()` from a shutdown hook:

```java
MyGame game = new MyGame(config);
Runtime.getRuntime().addShutdownHook(new Thread(game::shutdown));
game.start();
```

If the player closes the window of such a game, the hook also calls `onShutdown()`, which may show a dialog there too. To quit the game yourself in a window hook or a listener, such as one for the Escape key, call `shutdown()` instead of `System.exit()`. `System.exit()` keeps the window's own thread waiting for the shutdown hook, so a dialog in `onShutdown()` freezes and the game does not end.

A game that implements `onWindowClosing()` can also save its progress there when the player closes the window. If the player closes the window while the game is still loading, before `init()` and `onGameLoopStart()` are done, the game ends without that call, as it does without one to `onShutdown()`. If `onWindowClosing()` throws, for example because the disk is full, the game logs why, closes its window and ends with exit code 1, also with `.stopOnException(false)`.

## Services

Use `manager.getAssetManager()`, `getStateManager()`, `getObjectManager()`, and `getInputHandler()`. Bootstrap defaults before accessing default services. Prefer `getInputHandler()` because headless mode supplies a `SimulatedInput` implementation.

Use [assets and manifests](assets.md) next, or copy the complete [hello example](../../examples/java/hello).
