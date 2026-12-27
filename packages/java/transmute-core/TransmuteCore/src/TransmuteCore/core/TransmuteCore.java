package TransmuteCore.core;

import TransmuteCore.core.interfaces.Cortex;
import TransmuteCore.core.interfaces.LifecycleCallbacks;
import TransmuteCore.core.interfaces.WindowEventCallbacks;
import TransmuteCore.core.interfaces.services.IAssetManager;
import TransmuteCore.core.interfaces.services.IRenderer;
import TransmuteCore.graphics.Context;
import TransmuteCore.graphics.RenderPipeline;
import TransmuteCore.input.Input;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.util.Logger;
import TransmuteCore.util.Util;
import TransmuteCore.assets.AssetManager;

import java.awt.EventQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * {@code TransmuteCore} is the main game engine class.
 * <br>
 * This class should be used as an extension to make, making games easier.
 * <p>
 * <b>Thread Safety:</b>
 * <ul>
 *   <li>{@link #start()}, {@link #shutdown()}, {@link #isRunning()} are thread-safe</li>
 *   <li>Getters ({@link #getConfig()}, {@link #getContext()}, {@link #getManager()}, etc.) should only be called from the game thread or after proper synchronization</li>
 *   <li>{@link #getManager()} creates the Manager lazily and is safe to call concurrently</li>
 * </ul>
 * <p>
 * <b>Lifecycle Hooks:</b>
 * Override methods from {@link LifecycleCallbacks} to hook into engine lifecycle events:
 * <ul>
 *   <li>{@link #onEngineStart()} - after construction, before game loop starts</li>
 *   <li>{@link #onGameLoopStart()} - when game loop thread starts</li>
 *   <li>{@link #onPause()} - when game is paused</li>
 *   <li>{@link #onResume()} - when game resumes</li>
 *   <li>{@link #onShutdown()} - before cleanup</li>
 * </ul>
 * <p>
 * <b>Window Event Hooks:</b>
 * Override methods from {@link WindowEventCallbacks} to respond to window events:
 * <ul>
 *   <li>{@link #onWindowFocusLost()} - when window loses focus</li>
 *   <li>{@link #onWindowFocusGained()} - when window gains focus</li>
 *   <li>{@link #onWindowClosing()} - before window closes</li>
 * </ul>
 */
public abstract class TransmuteCore implements Cortex, LifecycleCallbacks, WindowEventCallbacks
{
    public static final String ENGINE_TITLE = "TransmuteCore"; //The game engine title
    private static final String ENGINE_VERSION = "0.1a"; //The game engine version
    
    // Aspect ratio constants
    public static final int WideScreen = 0x0; // 16 x 9 Aspect Ratio
    public static final int Square = 0x1; // 4 x 3 Aspect Ratio

    private GameConfig gameConfig; //The game configuration
    private GameContext gameContext; //The game context with services
    // Not private: the tests have no screen to open a window on, so they put a stand-in here.
    GameWindow gameWindow; //The game window handler
    private Context ctx; //Game render 'canvas'
    private Input input; //The game input handler
    protected volatile Manager manager; //handler for all game object's (backward compatibility, lazy-loaded)
    private final Object managerLock = new Object(); //Lock for thread-safe Manager initialization
    
    // Not private: the tests have no window, so they report its events here.
    final WindowEventRelay windowEvents = new WindowEventRelay(this, this::endClosing, this::callFocusHook);
    private GameLoop gameLoop; //The game loop handler
    private RenderPipeline renderPipeline; //The render pipeline
    private volatile boolean waitingForFrame; //Whether shutdown() may still wait for an update, render or focus hook before onShutdown()
    private volatile Thread focusHookThread; //The thread inside a focus hook of the game, null if none is
    private volatile boolean shutdownFailed; //Whether onShutdown() threw after shutdown()
    private final Object quittingLock = new Object(); //Never held for long, unlike this object's lock during onShutdown()
    private Thread quittingThread; //The thread that quits the game, null until one does, guarded by quittingLock
    private final CompletableFuture<Void> saved = new CompletableFuture<>(); //Done when onShutdown() ended normally in shutdown() or was left out

    /**
     * Creates the game engine instance with a GameConfig.
     * This constructor does NOT automatically start the game loop.
     * Call {@link #start()} explicitly when ready.
     * <p>
     * If {@link #onEngineStart()} throws, the engine logs why, closes the window and passes the exception on. A
     * {@code main} method that does not catch it then ends with exit code 1. With
     * {@link GameConfig.Builder#stopOnException(boolean) stopOnException(false)} the game goes on after an
     * exception, but not after an {@link Error}.
     *
     * @param config The game configuration.
     */
    protected TransmuteCore(GameConfig config)
    {
        if (config == null) {
            throw new IllegalArgumentException("GameConfig cannot be null");
        }
        
        this.gameConfig = config;
        
        if (config.isShowStartScreen()) {
            printStartScreen();
        }
        
        // Width and height are game pixels; scale only enlarges the window around them.
        ctx = new Context(config.getWidth(), config.getHeight());
        
        // Only create window and input if not in headless mode
        if (!config.isHeadless()) {
            gameWindow = new GameWindow(config.getTitle(), config.getWidth(), config.getHeight(), config.getScale());
            gameWindow.setWindowEventCallbacks(windowEvents);
            gameWindow.setClosingGate(this::closeOnceSaved);
            gameWindow.createWindow(config);
            input = new Input(gameWindow.getCanvas(), config.getScale());
        } else {
            Logger.info("Running in headless mode (no window or input)");
            gameWindow = null;
            input = null;
        }
        
        // Create GameContext
        IAssetManager assetManager = AssetManager.getGlobalInstance();
        if (assetManager == null) {
            Logger.warn("AssetManager global instance is null. Asset loading may not work correctly.");
        }
        
        gameContext = new GameContext.Builder()
            .config(config)
            .assetManager(assetManager)
            .inputHandler(input)
            .renderer((IRenderer)ctx)
            .gameWindow(gameWindow)
            .build();
        
        // Create render pipeline with lazy Manager provider (only if not headless).
        // Headless still keeps Context and renders into the pixel buffer via renderCallback.
        if (!config.isHeadless()) {
            renderPipeline = new RenderPipeline(
                this,
                (IRenderer)ctx,
                gameWindow,
                this::getManager, // Method reference for lazy Manager access
                config.getBufferCount(),
                config.getWidth(),
                config.getHeight(),
                config.getScale()
            );
        } else {
            renderPipeline = null;
        }
        
        // Create game loop with callbacks and lazy Manager provider
        // Default exception handler: logs to console and uses stopOnException config
        gameLoop = new GameLoop(
            this,
            gameContext,
            this::getManager, // Method reference for lazy Manager access
            this, // Lifecycle callbacks
            null, // Default exception handler (logs and uses stopOnException)
            config.isStopOnException(),
            this::updateCallback,
            this::renderCallback,
            windowEvents::gameReady,
            this::endFailedStart,
            this::endFailedRun
        );
        gameLoop.setTargetFPS(config.getTargetFPS());
        gameLoop.setFpsVerbose(config.isFpsVerbose());
        
        runEngineStartHook();
    }

    /**
     * Does not end the program itself when the hook fails: the code that creates the game may catch the
     * exception, as a test does. Uncaught, it ends the program once the window no longer keeps it alive.
     */
    private void runEngineStartHook()
    {
        try
        {
            onEngineStart();
        }
        catch (Exception e)
        {
            Logger.error("Exception in onEngineStart(): %s", e.getMessage());
            if (gameConfig.isStopOnException())
            {
                closeWindow();
                throw e;
            }
            e.printStackTrace();
        }
        catch (Error e)
        {
            Logger.error("Error in onEngineStart(): " + e);
            closeWindow();
            throw e;
        }
    }

    /**
     * Starts the game loop by creating a new thread which starts
     * the {@code run()} method.
     * <p>
     * If {@link #init()}, {@link #onGameLoopStart()}, {@link #update} or {@link #render} throws, the engine logs
     * why and ends the program with exit code 1, which closes the window. {@link #onShutdown()} is called first
     * when {@link #update} or {@link #render} threw, but not after a failed start. With
     * {@link GameConfig.Builder#stopOnException(boolean) stopOnException(false)} the game goes on after an
     * exception, but not after an {@link Error}.
     */
    public synchronized void start()
    {
        synchronized (quittingLock)
        {
            // shutdown() lets go of this object's lock while it waits for a frame. A loop that starts then would go on
            // during onShutdown().
            if (waitingForFrame || gameLoop.isRunning()) return;
        }
        gameLoop.start(gameConfig.getTitle() + " " + gameConfig.getVersion());
    }

    /**
     * Checks if the game loop is currently running.
     * This method is thread-safe.
     *
     * @return True if the game loop is running, false otherwise.
     */
    public boolean isRunning()
    {
        // Takes no lock: a game may wait for its game thread in onShutdown(), while shutdown() holds the lock, and
        // the last frame of that thread may ask this.
        return gameLoop.isRunning();
    }
    
    /**
     * Pauses the game loop.
     * The game thread continues running but update/render are not called.
     * This method is thread-safe. It does nothing once the game quits.
     */
    public void pause()
    {
        // Does not wait for the lock of a game that quits. onShutdown() may show a dialog under that lock, and a listener
        // of the game's own may call this on the very thread that draws the dialog.
        if (!gameLoop.isRunning()) return;
        synchronized (this)
        {
            gameLoop.pause();
        }
    }
    
    /**
     * Resumes the game loop from a paused state.
     * This method is thread-safe. It does nothing once the game quits.
     */
    public void resume()
    {
        // Does not wait for that lock either, for the same reason as pause().
        if (!gameLoop.isRunning()) return;
        synchronized (this)
        {
            gameLoop.resume();
        }
    }
    
    /**
     * Checks if the game loop is currently paused.
     * This method is thread-safe.
     *
     * @return True if the game loop is paused, false otherwise.
     */
    public boolean isPaused()
    {
        // Takes no lock, for the same reason as isRunning().
        return gameLoop.isPaused();
    }

    /**
     * Gracefully shuts down the game loop and cleans up resources.
     * This method is thread-safe.
     * <p>
     * No new {@link #update}, {@link #render}, {@link #onWindowFocusLost()} or {@link #onWindowFocusGained()} starts
     * after this call. If another thread is inside one, this waits up to a second for it to end before it calls
     * {@link #onShutdown()} and closes the window. Unless the event dispatch thread quits the game, this may return just
     * before the window is gone. If the player closes the window meanwhile, {@link #onWindowClosing()} is called as soon
     * as {@link #onShutdown()} has returned, and then the program ends.
     * <p>
     * Before {@link #init()} and {@link #onGameLoopStart()} are done, this closes the window without a call to
     * {@link #onShutdown()}, because the game may not have loaded the progress it would save there. A game that calls
     * this so early, for example in {@link #init()}, first closes what it has opened itself. A background thread that it
     * leaves running keeps the program alive without a window.
     * <p>
     * Called on the event dispatch thread while another thread quits the game, for example in an
     * {@link #onWindowClosing()} that already ran when that thread began, this returns after {@link #onShutdown()} has.
     * It handles the window's events until then, so {@link #onShutdown()} may show a dialog. It cannot do so in a
     * synchronized method of the game, because the other thread needs the lock of that method.
     * <p>
     * A shutdown hook of the program may call this too, so that a game also saves when Ctrl+C ends it. If the player
     * closes the window of such a game, {@link #onShutdown()} may still show a dialog. It cannot do so if the game itself
     * calls {@code System.exit()} on the event dispatch thread, for example in {@link #onWindowClosing()}, because that
     * thread then waits for the hook. Call this there instead.
     * <p>
     * An {@link #update} or {@link #render} that calls this itself can still look up its loaded assets by name until
     * it ends.
     * <p>
     * If {@link #onShutdown()} throws, the engine logs why, passes the exception to the thread's uncaught exception
     * handler and ends the program with exit code 1, which closes the window. This does not return then, unless the
     * program is already ending.
     */
    public void shutdown()
    {
        Throwable failure = quit();
        if (failure != null)
        {
            // Not inside quit(), because a game's crash handler may wait for a thread that needs the lock.
            GameLoop.reportUncaught(failure);
        }
        if (shutdownFailed && !isProgramEnding())
        {
            endFailedShutdown();
        }
    }

    /**
     * @return What {@link #onShutdown()} threw, null if it ended normally or another call quit the game
     */
    private Throwable quit()
    {
        // A game without a window does not load Java's window code just to ask for the current thread, which could fail
        // in a program that is ending.
        if (gameWindow != null && EventQueue.isDispatchThread() && !Thread.holdsLock(this))
        {
            // Not under this object's lock, which another thread that quits the game holds during onShutdown().
            if (beginQuitting(true)) return endGame();
            waitUntilSaved();
            return null;
        }
        // Any other thread begins only under that lock. A synchronized method of the game that is about to quit it on
        // the window's thread then does so there, where onShutdown() can show a dialog.
        synchronized (this)
        {
            if (beginQuitting(true)) return endGame();
            // The caller may end the program next, so this returns only after the call that quits the game has
            // called onShutdown(). The frame that call waits for must not wait for it in turn.
            waitWhile(() -> waitingForFrame && !gameLoop.isInFrame());
            return null;
        }
    }

    /**
     * @return What {@link #onShutdown()} threw, null if it ended normally or the game was still loading
     */
    private synchronized Throwable endGame()
    {
        // Limited, because each of these methods of the game may itself wait for the thread that is quitting it.
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        waitWhile(() -> (gameLoop.isFrameUnderWayElsewhere() || GameLoop.isUnderWayElsewhere(focusHookThread))
            && limit - System.nanoTime() > 0);
        waitingForFrame = false;

        // Call lifecycle hook before cleanup
        try
        {
            // A game may save its progress in this hook, and until it is ready it may not have loaded any.
            if (windowEvents.isGameReady()) onShutdown();
        }
        catch (Throwable e)
        {
            Logger.error("Exception in onShutdown(): " + e);
            shutdownFailed = true;
            return e;
        }
        saved.complete(null);
        
        cleanUp();
        return null;
    }

    /**
     * @param waitsForFrame Whether the caller waits for an update or render under way before {@link #onShutdown()}
     * @return Whether this call stopped the game loop, so that the caller goes on to call {@link #onShutdown()}
     */
    private boolean beginQuitting(boolean waitsForFrame)
    {
        // All in one step, or a thread that closes the window or quits the game too in between would end the program
        // without waiting for the save.
        synchronized (quittingLock)
        {
            if (!gameLoop.stopIfRunning()) return false;
            quittingThread = Thread.currentThread();
            waitingForFrame = waitsForFrame;
            return true;
        }
    }

    /**
     * A shutdown hook that waits for {@code System.exit()} waits for itself, and the program never ends.
     */
    private static boolean isProgramEnding()
    {
        try
        {
            // Java answers this only by refusing changes to its hooks. This one was never added.
            Runtime.getRuntime().removeShutdownHook(new Thread());
            return false;
        }
        catch (IllegalStateException e)
        {
            return true;
        }
    }

    /**
     * Another thread calls {@code System.exit()}, because a thread inside it keeps its locks, while {@code wait()} lets
     * go of this object's. A shutdown hook may need that lock, and a synchronized method of the game that called
     * {@link #shutdown()} still holds it.
     */
    private synchronized void endFailedShutdown()
    {
        new Thread(() -> System.exit(1)).start();
        while (true)
        {
            try
            {
                wait();
            }
            catch (InterruptedException e)
            {
                // Returning could let the caller end the program first, with exit code 0.
            }
        }
    }

    /**
     * Lets go of this object's lock while it waits, because the frame or focus hook may need it to end, for example to
     * call {@link #pause()} or a synchronized method of the game.
     */
    private void waitWhile(BooleanSupplier condition)
    {
        try
        {
            while (condition.getAsBoolean())
            {
                // Asks again each millisecond. A frame that had to report its end would need the lock for that,
                // and onShutdown() may wait for the game thread while it holds the lock.
                wait(1);
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Ends the program, because an open window keeps it alive after the game loop has ended.
     * Not through {@link #shutdown()}: a game may save its progress in {@link #onShutdown()}, and a failed
     * {@link #init()} may not have loaded any.
     */
    private void endFailedStart()
    {
        System.exit(1);
    }

    /**
     * Ends the program after a failed {@link #update} or {@link #render}. The game was running, so it gets
     * {@link #onShutdown()} to save its progress.
     */
    private void endFailedRun()
    {
        // The game may call shutdown() and then fail before that frame is over. It has ended normally.
        if (!beginQuitting(false)) return;
        try
        {
            onShutdown();
        }
        catch (Throwable e)
        {
            Logger.error("Exception in onShutdown(): " + e);
            e.printStackTrace();
        }
        System.exit(1);
    }

    /**
     * Calls {@link #onWindowFocusLost()} or {@link #onWindowFocusGained()} on the event dispatch thread, but not once
     * the game quits. An {@link #onShutdown()} on another thread that shows a dialog takes the focus from the window, and
     * needs this thread to draw the dialog. A hook that waited here for this object's lock, which that other thread
     * holds, would freeze both. After a click on the close button has ended the program, this thread only keeps events
     * going for a shutdown hook that may quit the game, so no hook begins then either.
     */
    private void callFocusHook(Runnable hook)
    {
        // A hook that shows a dialog lets the next focus events through, so one may run inside another.
        Thread outerHook = focusHookThread;
        synchronized (quittingLock)
        {
            // Both in one step, or a thread that begins to quit the game in between would not wait for this hook.
            if (quittingThread != null || GameLoop.hasCalledExit(Thread.currentThread())) return;
            focusHookThread = Thread.currentThread();
        }
        try
        {
            hook.run();
        }
        finally
        {
            focusHookThread = outerHook;
        }
    }

    /**
     * Handles a click on the close button, on the event dispatch thread. While the game quits, the click waits for
     * {@link #onShutdown()}, and that thread goes on with other events. Handled at once, it would end the program in the
     * middle of an {@link #onShutdown()} that handles events on that very thread. One on another thread may need that
     * thread for a dialog, while an {@link #onWindowClosing()} there waits for this object's lock, which the other
     * thread holds. After a failed {@link #onShutdown()} nothing handles the click, because the program ends with exit
     * code 1.
     * <p>
     * Not private, because the tests have no window and pass the clicks on their stand-in to this.
     */
    void closeOnceSaved(Runnable closing)
    {
        boolean isQuitting;
        synchronized (quittingLock)
        {
            isQuitting = quittingThread != null;
        }
        // Not run under that lock, because the game's onWindowClosing() may take any time.
        if (isQuitting) saved.thenRun(() -> EventQueue.invokeLater(closing));
        else closing.run();
    }

    /**
     * Runs on the event dispatch thread. Once this returns, the window ends the program with exit code 0. A game that
     * gave its window another close operation decides itself when it ends.
     */
    private void endClosing(boolean failed)
    {
        if (gameWindow != null && !gameWindow.endsProgram()) return;
        // Another thread may have begun to quit the game while onWindowClosing() ran.
        waitUntilSaved();
        // With exit code 0 it would look as if the game had saved.
        if (failed) GameWindow.endProgram(1);
    }

    /**
     * Waits for the {@link #onShutdown()} of another thread that quits the game. After a failed one this never
     * returns, because that thread goes on to end the program with exit code 1.
     */
    private void waitUntilSaved()
    {
        synchronized (quittingLock)
        {
            // On this very thread, onShutdown() cannot go on before this returns.
            if (quittingThread == null || quittingThread == Thread.currentThread()) return;
        }
        // Handles the window's events meanwhile, because onShutdown() may need them, for example to show a dialog.
        GameWindow.handleEventsUntil(saved);
    }

    /**
     * Callback invoked after each game update.
     * Advances input state (window Input or SimulatedInput).
     */
    private void updateCallback()
    {
        var handler = getManager().getInputHandler();
        if (handler != null) {
            handler.update();
        }
    }

    /**
     * Callback invoked for each render frame.
     * Windowed mode uses the hardware pipeline; headless clears and renders into Context.
     */
    private void renderCallback()
    {
        if (renderPipeline != null) {
            renderPipeline.render();
        } else if (gameConfig.isHeadless() && ctx != null) {
            renderHeadlessFrame();
        }
    }

    /**
     * Clears the pixel buffer and invokes {@link #render} without presenting to a window.
     */
    private void renderHeadlessFrame()
    {
        ctx.clear();
        render(getManager(), ctx);
    }

    /**
     * Initializes game state for {@link TransmuteCore.util.verify.GameHarness} without starting the loop thread.
     */
    public void initForHarness()
    {
        if (gameLoop.isRunning()) {
            throw new IllegalStateException("Cannot initForHarness while the game loop is running");
        }
        init();
        onGameLoopStart();
        windowEvents.gameReady();
    }

    /**
     * Runs one synchronous update + render cycle (headless or windowed).
     * Intended for {@link TransmuteCore.util.verify.GameHarness} and tests.
     *
     * @param delta Fixed delta passed to {@link #update}.
     */
    public void stepFrame(double delta)
    {
        update(getManager(), delta);
        updateCallback();
        if (renderPipeline != null) {
            renderPipeline.render();
        } else if (ctx != null) {
            renderHeadlessFrame();
        }
    }

    /**
     * @return The pixel render context (always available, including headless).
     */
    public Context getPixelContext()
    {
        return ctx;
    }

    /**
     * Method used to clean up memory used by
     * certain processes.
     */
    private void cleanUp()
    {
        if (renderPipeline != null) {
            renderPipeline.cleanUp();
        }
        closeWindow();
        // Clean up via global instance if available
        AssetManager globalAssetManager = AssetManager.getGlobalInstance();
        if (globalAssetManager == null) return;
        if (gameLoop.isInFrame())
        {
            gameLoop.runAfterFrame(globalAssetManager.cleanUpAfterFrame());
        }
        else
        {
            globalAssetManager.cleanUp();
        }
    }

    private void closeWindow()
    {
        if (gameWindow != null) {
            gameWindow.cleanUp();
        }
    }

    /**
     * Prints the tile screen.
     */
    private void printStartScreen()
    {
        Logger.info(
                "\t\t-[" + ENGINE_TITLE + "]-" +
                        "\n[Engine Version]: " + ENGINE_VERSION +
                        "\n[Unique Build Number]: " + Util.generateCode(16) +
                        "\n-------------------------------"
        );
    }


    /**
     * @return The game configuration.
     */
    public GameConfig getConfig()
    {
        return gameConfig;
    }

    /**
     * @return The game context with all services.
     */
    public GameContext getContext()
    {
        return gameContext;
    }


    /**
     * @return The game window object, or null if running in headless mode.
     */
    public GameWindow getGameWindow()
    {
        return gameWindow;
    }

    /**
     * @return The input object, or null if running in headless mode.
     */
    public Input getInput()
    {
        return input;
    }

    /**
     * @return The system manager object (for backward compatibility).
     * It is recommended to use {@link #getContext()} for accessing services.
     * The Manager is created lazily on first access.
     * This method is thread-safe using double-checked locking.
     */
    public Manager getManager()
    {
        // First check without synchronization (fast path)
        if (manager == null)
        {
            synchronized (managerLock)
            {
                // Second check with synchronization (slow path)
                if (manager == null)
                {
                    Manager temp = new Manager(this);
                    if (gameWindow != null) {
                        temp.setGameWindow(gameWindow);
                    }
                    if (input != null) {
                        temp.setInput(input);
                    } else if (gameConfig.isHeadless()) {
                        temp.setInputHandler(new SimulatedInput());
                    }
                    manager = temp; // Assign only after full initialization
                }
            }
        }
        return manager;
    }

    /**
     * @return The game loop instance. Useful for advanced customization.
     */
    protected GameLoop getGameLoop()
    {
        return gameLoop;
    }

    /**
     * @return The render pipeline instance, or null if running in headless mode.
     * Useful for advanced customization.
     */
    protected RenderPipeline getRenderPipeline()
    {
        return renderPipeline;
    }
    
    /**
     * @return The frame metrics tracker for performance monitoring.
     * Provides FPS, UPS, and timing information to identify bottlenecks.
     */
    public FrameMetrics getFrameMetrics()
    {
        return gameLoop.getFrameMetrics();
    }
}
