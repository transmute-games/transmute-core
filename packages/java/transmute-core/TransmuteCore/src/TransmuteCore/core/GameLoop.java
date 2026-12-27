package TransmuteCore.core;

import TransmuteCore.core.interfaces.Cortex;
import TransmuteCore.core.interfaces.GameLoopExceptionHandler;
import TransmuteCore.core.interfaces.LifecycleCallbacks;
import TransmuteCore.util.Logger;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Handles the fixed-timestep game loop with delta time calculations.
 * Provides frame rate control and optional FPS/update logging.
 */
public class GameLoop implements Runnable
{
    private static final String ERROR_MESSAGE = "An error has occurred within the game thread.";
    
    private final Cortex cortex;
    private final GameContext context;
    private final ManagerProvider managerProvider;
    private final LifecycleCallbacks lifecycleCallbacks;
    private final GameLoopExceptionHandler exceptionHandler;
    private final boolean stopOnException;
    private final Runnable updateCallback;
    private final Runnable renderCallback;
    private final Runnable startedCallback;
    private final Runnable failedStartCallback;
    private final Runnable failedFrameCallback;
    
    /**
     * Functional interface for lazy Manager access.
     */
    @FunctionalInterface
    public interface ManagerProvider {
        Manager getManager();
    }
    
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile boolean isPaused = false;
    private int targetFPS = 60;
    private boolean fpsVerbose = false;
    private double delta = 0;
    
    private Thread gameThread;
    private volatile Thread frameThread; //The thread inside an update or render, null between them
    private Runnable afterFrame; //What the update or render under way leaves to do when it is over, null if nothing
    private final FrameMetrics frameMetrics = new FrameMetrics();
    
    /**
     * Creates a new game loop with the specified cortex and context.
     *
     * @param cortex              The game's cortex implementation
     * @param context             The game context with all services
     * @param managerProvider     Provider for lazy Manager access (for backward compatibility)
     * @param lifecycleCallbacks  Callbacks for lifecycle events (pause, resume, etc.)
     * @param exceptionHandler    Handler for exceptions in the game loop (can be null)
     * @param stopOnException     Whether to stop the loop when an exception occurs
     * @param updateCallback      Callback to run after cortex update (e.g., input update)
     * @param renderCallback      Callback to run after cortex render (e.g., buffer swap)
     */
    public GameLoop(Cortex cortex, GameContext context, ManagerProvider managerProvider, LifecycleCallbacks lifecycleCallbacks, GameLoopExceptionHandler exceptionHandler, boolean stopOnException, Runnable updateCallback, Runnable renderCallback)
    {
        this(cortex, context, managerProvider, lifecycleCallbacks, exceptionHandler, stopOnException, updateCallback, renderCallback, null, null, null);
    }
    
    /**
     * @param startedCallback     Runs on the game thread once, after {@code init()} and {@code onGameLoopStart()},
     *                            when the loop goes on to update and render (can be null)
     * @param failedStartCallback Runs on the game thread, after the reason is logged, when a failed
     *                            {@code init()} or {@code onGameLoopStart()} ends the loop (can be null)
     * @param failedFrameCallback Runs on the game thread, after the reason is logged, when a failed update or
     *                            render ends the loop, or fails after {@link #stop()} (can be null)
     */
    GameLoop(Cortex cortex, GameContext context, ManagerProvider managerProvider, LifecycleCallbacks lifecycleCallbacks, GameLoopExceptionHandler exceptionHandler, boolean stopOnException, Runnable updateCallback, Runnable renderCallback, Runnable startedCallback, Runnable failedStartCallback, Runnable failedFrameCallback)
    {
        this.cortex = cortex;
        this.context = context;
        this.managerProvider = managerProvider;
        this.lifecycleCallbacks = lifecycleCallbacks;
        this.exceptionHandler = exceptionHandler;
        this.stopOnException = stopOnException;
        this.updateCallback = updateCallback;
        this.renderCallback = renderCallback;
        this.startedCallback = startedCallback;
        this.failedStartCallback = failedStartCallback;
        this.failedFrameCallback = failedFrameCallback;
    }
    
    /**
     * Starts the game loop in a new thread.
     *
     * @param threadName The name for the game thread
     */
    public synchronized void start(String threadName)
    {
        if (!running.compareAndSet(false, true)) return;
        gameThread = new Thread(this, threadName);
        gameThread.setPriority(Thread.MAX_PRIORITY);
        gameThread.start();
    }
    
    /**
     * Stops the game loop.
     */
    public void stop()
    {
        stopIfRunning();
    }
    
    /**
     * Takes no lock: a game may wait for its game thread in {@code onShutdown()}, and the last frame of that
     * thread may fail and come here.
     *
     * @return Whether this call stopped the loop, so that only one caller goes on to end the game
     */
    boolean stopIfRunning()
    {
        return running.compareAndSet(true, false);
    }
    
    /**
     * Pauses the game loop.
     * The game thread continues running but update/render are not called.
     * This method is thread-safe.
     */
    public synchronized void pause()
    {
        if (!running.get() || isPaused) return;
        isPaused = true;
        
        // Call lifecycle hook
        if (lifecycleCallbacks != null)
        {
            lifecycleCallbacks.onPause();
        }
    }
    
    /**
     * Resumes the game loop from a paused state.
     * This method is thread-safe.
     */
    public synchronized void resume()
    {
        if (!running.get() || !isPaused) return;
        isPaused = false;
        
        // Call lifecycle hook
        if (lifecycleCallbacks != null)
        {
            lifecycleCallbacks.onResume();
        }
    }
    
    /**
     * The main game loop with fixed timestep and delta time.
     */
    @Override
    public void run()
    {
        if (!initialize())
        {
            running.set(false);
            if (failedStartCallback != null)
            {
                failedStartCallback.run();
            }
            return;
        }
        if (startedCallback != null)
        {
            startedCallback.run();
        }
        
        long then = System.nanoTime();
        double unprocessed = 0;
        double nsPerFrame = 1000000000.0d / targetFPS;
        int frames = 0, updates = 0;
        long lastVerbose = System.currentTimeMillis();
        
        while (running.get())
        {
            // If paused, sleep and skip update/render
            if (isPaused)
            {
                try
                {
                    Thread.sleep(100); // Sleep longer when paused
                } catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                    Logger.error(ERROR_MESSAGE);
                }
                continue;
            }
            
            long now = System.nanoTime();
            delta = unprocessed += (now - then) / nsPerFrame;
            then = now;
            boolean shouldRender = false;
            
            while (unprocessed >= 1 && running.get())
            {
                long updateStart = System.nanoTime();
                try
                {
                    runUnlessStopped(() ->
                    {
                        cortex.update(managerProvider.getManager(), delta);
                        if (updateCallback != null)
                        {
                            updateCallback.run();
                        }
                    });
                    updates++;
                    
                    // Record update time
                    long updateEnd = System.nanoTime();
                    frameMetrics.recordUpdateTime((updateEnd - updateStart) / 1_000_000.0);
                }
                catch (Exception e)
                {
                    if (handleGameLoopException("update", e))
                    {
                        endFailedFrame();
                        return; // Stop the game loop
                    }
                }
                catch (Error e)
                {
                    reportError("update", e);
                    endFailedFrame();
                    return;
                }
                
                unprocessed -= 1;
                shouldRender = true;
            }
            
            try
            {
                Thread.sleep(2);
            } catch (InterruptedException e)
            {
                Logger.error(ERROR_MESSAGE);
            }
            
            if (shouldRender)
            {
                long renderStart = System.nanoTime();
                try
                {
                    if (renderCallback != null)
                    {
                        runUnlessStopped(renderCallback);
                    }
                    frames++;
                    
                    // Record render time
                    long renderEnd = System.nanoTime();
                    frameMetrics.recordRenderTime((renderEnd - renderStart) / 1_000_000.0);
                }
                catch (Exception e)
                {
                    if (handleGameLoopException("render", e))
                    {
                        endFailedFrame();
                        return; // Stop the game loop
                    }
                }
                catch (Error e)
                {
                    reportError("render", e);
                    endFailedFrame();
                    return;
                }
            }
            
            if (fpsVerbose && System.currentTimeMillis() - lastVerbose > 1000)
            {
                // Update metrics with current rates
                frameMetrics.updateRates(frames, updates);
                
                System.out.printf("[%d fps, %d ups] avgUpdate=%.2fms, avgRender=%.2fms%n", 
                    frames, updates, frameMetrics.getAverageUpdateTime(), frameMetrics.getAverageRenderTime());
                lastVerbose += 1000;
                frames = 0;
                updates = 0;
            }
        }
    }
    
    private void runUnlessStopped(Runnable updateOrRender)
    {
        frameThread = Thread.currentThread();
        try
        {
            // In this order, because a thread that quits the game first stops the loop and then reads frameThread:
            // either nothing runs here, or that thread knows to wait for it.
            if (running.get())
            {
                updateOrRender.run();
            }
        }
        finally
        {
            frameThread = null;
            if (afterFrame != null)
            {
                afterFrame.run();
                afterFrame = null;
            }
        }
    }
    
    /**
     * Runs the task when the current update or render is over, also if that fails. Only for the thread inside it.
     */
    void runAfterFrame(Runnable task)
    {
        afterFrame = task;
    }
    
    /**
     * @return Whether the current thread is inside an update or render
     */
    boolean isInFrame()
    {
        return frameThread == Thread.currentThread();
    }
    
    /**
     * @return Whether another thread is inside an update or render that can still end
     */
    boolean isFrameUnderWayElsewhere()
    {
        return isUnderWayElsewhere(frameThread);
    }
    
    /**
     * @param thread The thread inside a method of the game, null if none is
     * @return Whether that is another thread and the method can still end
     */
    static boolean isUnderWayElsewhere(Thread thread)
    {
        return thread != null && thread != Thread.currentThread() && !hasCalledExit(thread);
    }
    
    /**
     * {@code System.exit()} never returns. It waits for the program's shutdown hooks, and one of those may be what
     * quits the game. {@link GameWindow#endProgram} does not return either. A focus hook that handles events itself, as
     * a dialog does, may handle a click on the close button and so come there.
     */
    private static boolean hasCalledExit(Thread thread)
    {
        for (StackTraceElement call : thread.getStackTrace())
        {
            if (call.getClassName().equals("java.lang.Runtime") && call.getMethodName().equals("exit")) return true;
            if (call.getClassName().equals(GameWindow.class.getName()) && call.getMethodName().equals("endProgram")) return true;
        }
        return false;
    }
    
    /**
     * @return Whether the loop goes on to update and render
     */
    private boolean initialize()
    {
        try
        {
            cortex.init();
            
            // Call lifecycle hook after cortex initialization
            if (lifecycleCallbacks != null)
            {
                lifecycleCallbacks.onGameLoopStart();
            }
            return true;
        }
        catch (Exception e)
        {
            return !handleGameLoopException("init", e);
        }
        catch (Error e)
        {
            reportError("init", e);
            return false;
        }
    }
    
    private void endFailedFrame()
    {
        if (failedFrameCallback != null)
        {
            // Before the loop is stopped here, so the callback can tell whether stop() came first.
            failedFrameCallback.run();
        }
        stop();
    }
    
    /**
     * @return Whether the game loop is running
     */
    public boolean isRunning()
    {
        return running.get();
    }
    
    /**
     * @return Whether the game loop is paused
     */
    public boolean isPaused()
    {
        return isPaused;
    }
    
    /**
     * @return The current delta time
     */
    public double getDelta()
    {
        return delta;
    }
    
    /**
     * Sets the target FPS for the game loop.
     *
     * @param target The desired FPS (must be between 1 and 1000)
     */
    public void setTargetFPS(int target)
    {
        if (target <= 0)
        {
            throw new IllegalArgumentException(
                String.format("Target FPS must be positive. Got: %d", target)
            );
        }
        if (target > 1000)
        {
            throw new IllegalArgumentException(
                String.format("Target FPS seems unreasonably high: %d. Maximum allowed is 1000.", target)
            );
        }
        this.targetFPS = target;
    }
    
    /**
     * @return The target FPS
     */
    public int getTargetFPS()
    {
        return targetFPS;
    }
    
    /**
     * Enables or disables FPS logging.
     *
     * @param verbose true to enable FPS logging
     */
    public void setFpsVerbose(boolean verbose)
    {
        this.fpsVerbose = verbose;
    }
    
    /**
     * @return Whether FPS logging is enabled
     */
    public boolean isFpsVerbose()
    {
        return fpsVerbose;
    }
    
    /**
     * @return The frame metrics tracker for performance monitoring
     */
    public FrameMetrics getFrameMetrics()
    {
        return frameMetrics;
    }
    
    /**
     * An exception handler takes only an Exception, so an Error always ends the game.
     */
    private void reportError(String phase, Error error)
    {
        Logger.error("Error in game loop (" + phase + "): " + error);
        reportUncaught(error);
    }
    
    /**
     * Passes an error on to the current thread's own handler, where a game may report crashes and which prints it
     * by default.
     */
    static void reportUncaught(Throwable error)
    {
        Thread thread = Thread.currentThread();
        try
        {
            thread.getUncaughtExceptionHandler().uncaughtException(thread, error);
        }
        catch (Throwable e)
        {
            // Java itself ignores what this handler throws. Here it would leave the game open.
            Logger.error("Exception in the uncaught exception handler: " + e);
            e.printStackTrace();
        }
    }
    
    /**
     * Handles an exception that occurred in the game loop.
     *
     * @param phase     The phase where the exception occurred
     * @param exception The exception that was thrown
     * @return true if the game loop should stop, false to continue
     */
    private boolean handleGameLoopException(String phase, Exception exception)
    {
        // Log the error
        Logger.error("Exception in game loop (%s): %s", phase, exception.getMessage());
        exception.printStackTrace();
        
        // Call custom exception handler if provided
        if (exceptionHandler != null)
        {
            return exceptionHandler.handleException(phase, exception);
        }
        
        // Default behavior: stop on exception if configured
        return stopOnException;
    }
}
