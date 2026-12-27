package TransmuteCore.core;

import TransmuteCore.assets.AssetPack;
import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.awt.EventQueue;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: a game whose onEngineStart(), init(), update() or render() throws logs why and ends with a
 * failure code, unless its own exception handling says to go on. One whose onWindowClosing() throws while the
 * player closes the window, or whose onShutdown() throws while it quits with shutdown(), does so in any case. A game
 * that quits with shutdown() ends without an exception from an update() or render() that was still running, and saves
 * first. It may also call shutdown() inside its own update() or render() and go on to look up a loaded picture by name
 * there. One whose player closes the window ends, also while another thread or a shutdown hook of the program quits
 * it, but only after an onShutdown() that is still saving. That save may need the window's thread, as a dialog does, also
 * when onWindowClosing() calls shutdown() itself or is a synchronized method, or when a shutdown hook of the program is
 * what quits the game after the click, and it may run on that very thread. A dialog also takes the focus from the window,
 * and the hooks for that may be synchronized methods too.
 * Each game is its own program, started the way a player starts it. They have no window, because the engine's tests run
 * without a display, so a game here reports its closing window to the engine itself.
 */
public class FailedGameTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void aManifestValueThatIsNotANumberEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "manifest").contains("For input string: \"big\""));
    }

    /** Art held in static fields fails this way: Java wraps the exception in an Error. */
    @Test
    public void aStaticFieldThatFailsToLoadEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "static-field").contains("For input string: \"wide\""));
    }

    @Test
    public void anExceptionInOnEngineStartEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "onEngineStart").contains("failed in onEngineStart"));
    }

    @Test
    public void anExceptionInUpdateEndsTheGameAfterItSaves() throws Exception
    {
        String log = logOfGameEndingWith(1, "update");
        assertTrue(log, log.contains("failed in update"));
        assertTrue(log, log.contains(SAVED));
    }

    @Test
    public void anExceptionInRenderEndsTheGameAfterItSaves() throws Exception
    {
        String log = logOfGameEndingWith(1, "render");
        assertTrue(log, log.contains("failed in render"));
        assertTrue(log, log.contains(SAVED));
    }

    @Test
    public void aStaticFieldThatFailsToLoadWhileRunningEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "static-field-in-update").contains("For input string: \"wide\""));
    }

    @Test
    public void aCrashReportThatFailsStillEndsTheGame() throws Exception
    {
        String log = logOfGameEndingWith(1, "static-field-in-update,crash-report");
        assertTrue(log, log.contains("failed in crash-report"));
        assertTrue(log, log.contains(SAVED));
    }

    @Test
    public void aSaveThatFailsStillEndsTheGame() throws Exception
    {
        String log = logOfGameEndingWith(1, "update,onShutdown");
        assertTrue(log, log.contains("failed in update"));
        assertTrue(log, log.contains("failed in onShutdown"));
    }

    @Test
    public void aSaveThatFailsWhileTheWindowClosesEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "onWindowClosing").contains("failed in onWindowClosing"));
    }

    @Test
    public void aSaveThatFailsWhileTheWindowClosesEndsAGameThatGoesOnAfterExceptions() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "go-on,onWindowClosing").contains("failed in onWindowClosing"));
    }

    @Test
    public void aSaveThatFailsWhileTheGameQuitsEndsTheGame() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "quit,onShutdown").contains("failed in onShutdown"));
    }

    @Test
    public void aSaveThatFailsWhileTheGameQuitsEndsAGameThatGoesOnAfterExceptions() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "go-on,quit,onShutdown").contains("failed in onShutdown"));
    }

    @Test
    public void aSaveThatFailsWhileASynchronizedMethodQuitsEndsAGameWithAShutdownHook() throws Exception
    {
        assertTrue(logOfGameEndingWith(1, "shutdown-hook,quit-locked,quit,onShutdown").contains("failed in onShutdown"));
    }

    @Test
    public void aSaveThatFailsWhileTheGameQuitsEndsAGameWhoseCrashReportNeedsItsLock() throws Exception
    {
        String log = logOfGameEndingWith(1, "quit,onShutdown,crash-report-needs-lock");
        assertTrue(log, log.contains("failed in onShutdown"));
        assertTrue(log, log.contains(REPORTED));
    }

    /** The closing window would end the program with exit code 0, as if the game had saved. */
    @Test
    public void aSaveThatFailsWhileTwoThreadsQuitEndsTheGame() throws Exception
    {
        String log = logOfGameEndingWith(1, "quit-while-updating,window-closes-too,onShutdown");
        assertTrue(log, log.contains("failed in onShutdown"));
    }

    @Test
    public void aSaveThatFailsWhileTheProgramExitsLetsItEnd() throws Exception
    {
        assertTrue(logOfGameEndingWith(0, "shutdown-hook,exit-in-update,onShutdown").contains("failed in onShutdown"));
    }

    @Test
    public void aGameThatQuitsInUpdateLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit");
    }

    @Test
    public void aGameThatLooksUpAPictureAfterItQuitsInUpdateLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit,picture");
    }

    @Test
    public void aGameThatLooksUpAPictureAfterItQuitsInRenderLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit-in-render,picture");
    }

    @Test
    public void aGameThatQuitsWhileAnotherThreadDrawsLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit-while-drawing");
    }

    @Test
    public void aGameThatQuitsWhileAnotherThreadUpdatesLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating");
    }

    @Test
    public void aGameThatQuitsWhileAnotherThreadIsAboutToPauseItLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,pause");
    }

    @Test
    public void aGameThatTwoThreadsQuitAtOnceLogsNoException() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,quit-in-update-too");
    }

    /** A window that closes ends the program as soon as onWindowClosing(), where a game may quit, returns. */
    @Test
    public void aGameWhoseWindowClosesWhileAnotherThreadQuitsItStillSaves() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,window-closes-too");
    }

    @Test
    public void aGameWhoseWindowClosesWhileItSavesFinishesTheSave() throws Exception
    {
        assertQuitsWithoutException("quit,window-closes-in-save");
    }

    @Test
    public void aGameWhoseWindowClosesWhileItSavesAfterAFailedUpdateFinishesTheSave() throws Exception
    {
        String log = logOfGameEndingWith(1, "update,window-closes-in-save");
        assertTrue(log, log.contains(SAVED));
    }

    @Test
    public void aSaveThatFailsAfterTheWindowClosesEndsTheGame() throws Exception
    {
        String log = logOfGameEndingWith(1, "quit,window-closes-in-save,onShutdown");
        assertTrue(log, log.contains("failed in onShutdown"));
    }

    /** The second click must not end the program with exit code 0 either, as if closing it had not failed. */
    @Test
    public void aGameWhoseWindowIsClosedTwiceWhileItSavesIsToldOnce() throws Exception
    {
        String log = logOfGameEndingWith(1, "quit,window-closes-in-save,window-closes-again,onWindowClosing");
        assertTrue(log, log.contains(SAVED));
        assertEquals(log, 1, log.lines().filter(line -> line.contains("Exception in onWindowClosing()")).count());
    }

    @Test
    public void aGameWhoseClosingWindowQuitsItTooFinishesASaveThatNeedsTheWindow() throws Exception
    {
        assertQuitsWithoutException("window-closes,quit-while-closing,closing-quits,save-needs-window");
    }

    /** The thread that saves holds that lock all the while. */
    @Test
    public void aGameWhoseClosingWindowNeedsItsLockFinishesASaveThatNeedsTheWindow() throws Exception
    {
        assertQuitsWithoutException("quit,window-closes-in-save,quit-locked");
    }

    /** The click comes while onShutdown() handles events, as a dialog does there. The game is still told about it. */
    @Test
    public void aGameWhoseWindowClosesWhileItSavesOnTheWindowsThreadFinishesTheSave() throws Exception
    {
        String log = logOfGameEndingWith(0, "quit-on-window-thread,window-closes-in-save");
        assertTrue(log, log.contains(SAVED));
        assertTrue(log, log.indexOf(SAVED) < log.indexOf(CLOSING));
    }

    /** Java stops the window's thread after an idle second when no window is left. Here there never was one. */
    @Test
    public void aGameWhoseWindowIsGoneWhileItSavesFinishesALongSave() throws Exception
    {
        assertQuitsWithoutException("window-closes,quit-while-closing,long-save,save-needs-window");
    }

    /** What onWindowClosing() does after shutdown() fails here, so exit code 1 tells that it was not cut off. */
    @Test
    public void aGameWhoseClosingWindowQuitsItTooIgnoresASecondClick() throws Exception
    {
        String log = logOfGameEndingWith(1,
            "window-closes,window-closes-again,quit-while-closing,closing-quits,save-needs-window,onWindowClosing");
        assertTrue(log, log.contains(SAVED));
        assertEquals(log, 1, log.lines().filter(line -> line.contains(CLOSING)).count());
    }

    /** The other thread needs the lock of that method once the last frame is over. */
    @Test
    public void aGameWhoseClosingWindowQuitsItInASynchronizedMethodSaves() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,window-closes,quit-while-closing,quit-locked");
    }

    /** The save runs on the window's thread then, where it can show a dialog. */
    @Test
    public void aGameThatAnotherThreadQuitsWhileItsClosingWindowHoldsItsLockSaves() throws Exception
    {
        assertQuitsWithoutException("window-closes,quit-locked,quit-meanwhile");
    }

    /** Java's event loops handle nothing on an interrupted thread. */
    @Test
    public void aGameWhoseWindowThreadIsInterruptedFinishesASaveThatNeedsTheWindow() throws Exception
    {
        assertQuitsWithoutException("window-closes,quit-while-closing,closing-quits,save-needs-window,interrupted");
    }

    @Test
    public void aGameThatIsStartedAgainWhileItQuitsEnds() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,start-again");
    }

    /** A listener of the game's own may do so, on the window's thread. */
    @Test
    public void aGameThatIsPausedWhileItSavesFinishesTheSaveWhenItsWindowCloses() throws Exception
    {
        assertQuitsWithoutException("quit,window-closes-in-save,paused-in-save");
    }

    /** The thread that saves holds that lock all the while. */
    @Test
    public void aGameWhoseFocusHooksNeedItsLockFinishesASaveThatNeedsTheWindow() throws Exception
    {
        assertQuitsWithoutException("quit,focus-changes-in-save,save-needs-window");
    }

    /** The last update holds that lock when the hook begins. The hook then ends before the save begins. */
    @Test
    public void aGameThatQuitsWhileAFocusHookNeedsItsLockFinishesASaveThatNeedsTheWindow() throws Exception
    {
        String log = logOfGameEndingWith(0, "quit,quit-locked,focus-changes-before-quit,save-needs-window");
        assertTrue(log, log.contains(SAVED));
        assertTrue(log, log.contains(FOCUS_LOST));
        assertTrue(log, log.indexOf(FOCUS_LOST) < log.indexOf(SAVED));
    }

    @Test
    public void aGameWhoseShutdownHookQuitsItSavesAndEndsWhenItsWindowCloses() throws Exception
    {
        assertQuitsWithoutException("shutdown-hook,window-closes");
    }

    /** That hook runs only while the program ends, and the program waits for it. */
    @Test
    public void aGameWhoseShutdownHookQuitsItFinishesASaveThatNeedsTheWindow() throws Exception
    {
        assertQuitsWithoutException("shutdown-hook,window-closes,save-needs-window");
    }

    @Test
    public void aGameWhoseShutdownHookQuitsItFinishesSuchASaveAfterItsClosingWindowFails() throws Exception
    {
        String log = logOfGameEndingWith(1, "shutdown-hook,window-closes,save-needs-window,onWindowClosing");
        assertTrue(log, log.contains("failed in onWindowClosing"));
        assertTrue(log, log.contains(SAVED));
    }

    /** The window loses its focus between the click and the hook's shutdown(), which needs the lock that saving holds. */
    @Test
    public void aGameWhoseShutdownHookQuitsItIsNotToldThatItsClosingWindowLosesFocus() throws Exception
    {
        String log = logOfGameEndingWith(0, "shutdown-hook,window-closes,focus-changes-before-quit,save-needs-window");
        assertTrue(log, log.contains(SAVED));
        assertFalse(log, log.contains(FOCUS_LOST));
    }

    /** An open window keeps the program alive. */
    @Test
    public void aGameThatAnotherThreadQuitsClosesItsWindow() throws Exception
    {
        assertQuitsWithoutException("quit-while-updating,window");
    }

    @Test
    public void aGameThatExitsInUpdateDoesNotWaitForThatUpdate() throws Exception
    {
        String log = logOfGameEndingWith(0, "shutdown-hook,exit-in-update");
        assertTrue(log, log.contains(SAVED));
        assertFalse(log, log.contains(LATE));
    }

    @Test
    public void aGameThatQuitsWhileItsDrawWaitsForTheQuittingThreadEnds() throws Exception
    {
        assertTrue(logOfGameEndingWith(0, "draw-waits-for-quit").contains(SAVED));
    }

    /** onShutdown() waits for the game thread, so that nothing changes while it saves. */
    @Test
    public void aGameThatQuitsWhileItsLastFrameFailsEnds() throws Exception
    {
        String log = logOfGameEndingWith(0, "last-frame");
        assertTrue(log, log.contains("failed in last-frame"));
        assertTrue(log, log.contains(SAVED));
    }

    @Test
    public void aGameThatGoesOnAfterExceptionsStillUpdates() throws Exception
    {
        String log = logOfGameEndingWith(UPDATED, "go-on,onEngineStart,manifest,update,render");
        assertTrue(log, log.contains("failed in onEngineStart"));
        assertTrue(log, log.contains("For input string: \"big\""));
        assertTrue(log, log.contains("failed in update"));
        assertTrue(log, log.contains("failed in render"));
    }

    private static final int UPDATED = 42;
    private static final String SAVED = "progress saved";
    private static final String CLOSING = "window closing";
    private static final String FOCUS_LOST = "window lost its focus";
    private static final String REPORTED = "crash reported";
    private static final String LATE = "quit a second late";

    private void assertQuitsWithoutException(String failure) throws Exception
    {
        String log = logOfGameEndingWith(0, failure);
        assertTrue(log, log.contains(SAVED));
        assertFalse(log, log.contains("Exception"));
    }

    private String logOfGameEndingWith(int code, String failure) throws Exception
    {
        Path manifest = Files.writeString(temp.newFile("gamespec.properties").toPath(),
            "title=RPG Example\nwidth=320\nheight=240\nworld.cols=40\nworld.rows=20\nworld.tile=big\n");
        Path log = temp.newFile().toPath();
        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process program = new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp",
            System.getProperty("java.class.path"), FailingGame.class.getName(), failure, manifest.toString())
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try
        {
            assertTrue("still running after 30 seconds", program.waitFor(30, TimeUnit.SECONDS));
            String output = Files.readString(log);
            assertEquals(output, code, program.exitValue());
            return output;
        }
        finally
        {
            program.destroyForcibly();
        }
    }

    public static final class FailingGame extends TransmuteCore
    {
        // Static, because onEngineStart() runs before a game's own fields are set.
        private static List<String> failures;
        private final GameSpec spec;
        private final CompletableFuture<Thread> inFrame = new CompletableFuture<>();
        private final CompletableFuture<Void> quitting = new CompletableFuture<>();
        private final CompletableFuture<Void> clicked = new CompletableFuture<>();
        private final CompletableFuture<Void> losingFocus = new CompletableFuture<>();
        private StringBuilder scene = new StringBuilder("village");
        private long exitedAt;
        private int updates;
        private int renders;

        private FailingGame(GameConfig config, GameSpec spec)
        {
            super(config);
            this.spec = spec;
            if (!Collections.disjoint(failures, List.of("window", "window-closes", "window-closes-too",
                "window-closes-in-save")))
            {
                gameWindow = new StandInWindow();
                gameWindow.setClosingGate(this::closeOnceSaved);
            }
        }

        public static void main(String[] args)
        {
            failures = List.of(args[0].split(","));
            if (failures.contains("crash-report"))
            {
                Thread.setDefaultUncaughtExceptionHandler((thread, error) -> failIn("crash-report"));
            }
            GameConfig config = new GameConfig.Builder()
                .headless(true)
                .showStartScreen(false)
                .stopOnException(!failures.contains("go-on"))
                .build();
            FailingGame game = new FailingGame(config, GameSpec.loadFile(Path.of(args[1])));
            if (failures.contains("crash-report-needs-lock"))
            {
                Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                {
                    Thread report = new Thread(game::pause);
                    report.start();
                    waitFor(report);
                    System.out.println(REPORTED);
                });
            }
            if (failures.contains("shutdown-hook"))
            {
                Runtime.getRuntime().addShutdownHook(new Thread(game::quitLocked));
            }
            game.start();
            if (failures.contains("window-closes-too"))
            {
                game.inFrame.join();
                new Thread(game::shutdown).start();
                game.waitUntilStopped();
                game.clickClose();
                return;
            }
            if (failures.contains("quit-on-window-thread"))
            {
                game.inFrame.join();
                EventQueue.invokeLater(game::shutdown);
            }
            if (failures.contains("window-closes-in-save"))
            {
                game.quitting.join();
                game.clickClose();
                if (failures.contains("window-closes-again"))
                {
                    game.clickClose();
                }
                if (failures.contains("paused-in-save"))
                {
                    EventQueue.invokeLater(game::pause);
                    EventQueue.invokeLater(game::resume);
                }
                game.clicked.complete(null);
                return;
            }
            if (failures.contains("window-closes"))
            {
                game.inFrame.join();
                game.clickClose();
                if (failures.contains("window-closes-again"))
                {
                    game.clickClose();
                }
                return;
            }
            if (failures.contains("start-again"))
            {
                game.inFrame.join();
                new Thread(game::shutdown).start();
                game.waitUntilStopped();
                game.start();
                return;
            }
            if (!Collections.disjoint(failures,
                List.of("last-frame", "quit-while-drawing", "quit-while-updating", "draw-waits-for-quit")))
            {
                game.inFrame.join();
                game.shutdown();
            }
            if (failures.contains("onWindowClosing"))
            {
                game.inFrame.join();
                game.windowEvents.onWindowClosing();
            }
        }

        private static void failIn(String method)
        {
            if (failures.contains(method))
            {
                throw new IllegalStateException("failed in " + method);
            }
        }

        @Override
        public void onEngineStart()
        {
            failIn("onEngineStart");
        }

        @Override
        public void init()
        {
            if (failures.contains("static-field"))
            {
                System.out.println(Art.width);
            }
            if (failures.contains("manifest"))
            {
                spec.createWorld();
            }
            if (failures.contains("picture"))
            {
                getManager().bootstrapDefaults();
                AssetPack.create(getManager().getAssetManager())
                    .image("letters", AssetPack.DEFAULT_FONT_RESOURCE).registerAndLoad();
            }
        }

        @Override
        public void update(Manager manager, double delta)
        {
            if (failures.contains("static-field-in-update"))
            {
                System.out.println(Art.width);
            }
            if (failures.contains("quit"))
            {
                scene.append(" by day");
                if (updates == 0)
                {
                    // The loop makes up for a slow update with several in a row, so more are due when the game quits.
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(200));
                }
                else if (failures.contains("quit-locked"))
                {
                    quitLocked();
                }
                else
                {
                    shutdown();
                    lookUpPicture(manager);
                }
            }
            if (failures.contains("quit-while-updating"))
            {
                inFrame.complete(Thread.currentThread());
                goOnAfterShutdown();
                if (failures.contains("pause"))
                {
                    pause();
                }
                if (failures.contains("quit-in-update-too"))
                {
                    shutdown();
                }
                scene.append(" by day");
            }
            if (failures.contains("exit-in-update"))
            {
                exitedAt = System.nanoTime();
                System.exit(0);
            }
            if (failures.contains("last-frame"))
            {
                inFrame.complete(Thread.currentThread());
                quitting.join();
                failIn("last-frame");
            }
            if (!failures.contains("quit") && !Collections.disjoint(failures,
                List.of("onWindowClosing", "window-closes", "quit-on-window-thread")))
            {
                inFrame.complete(Thread.currentThread());
                return;
            }
            if (++updates == 1)
            {
                failIn("update");
            }
            if (renders > 0 && !failures.contains("quit"))
            {
                System.exit(UPDATED);
            }
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
            renders++;
            if (failures.contains("quit-in-render"))
            {
                shutdown();
                lookUpPicture(manager);
                return;
            }
            if (failures.contains("quit-while-drawing"))
            {
                inFrame.complete(Thread.currentThread());
                goOnAfterShutdown();
            }
            if (failures.contains("draw-waits-for-quit"))
            {
                inFrame.complete(Thread.currentThread());
                quitting.join();
            }
            scene.append(" at night");
            failIn("render");
        }

        @Override
        public void onWindowFocusLost()
        {
            losingFocus.complete(null);
            goToBackground();
        }

        private synchronized void goToBackground()
        {
            System.out.println(FOCUS_LOST);
        }

        @Override
        public synchronized void onWindowFocusGained()
        {
            scene.append(" in front");
        }

        @Override
        public void onWindowClosing()
        {
            System.out.println(CLOSING);
            if (failures.contains("interrupted"))
            {
                Thread.currentThread().interrupt();
            }
            if (failures.contains("quit-while-closing"))
            {
                new Thread(this::shutdown).start();
                waitUntilStopped();
            }
            if (failures.contains("quit-locked"))
            {
                quitLocked();
            }
            else if (!Collections.disjoint(failures, List.of("window-closes-too", "closing-quits")))
            {
                shutdown();
            }
            failIn("onWindowClosing");
        }

        @Override
        public void onShutdown()
        {
            quitting.complete(null);
            if (failures.contains("window-closes-in-save"))
            {
                clicked.join();
            }
            if (failures.contains("focus-changes-in-save"))
            {
                windowEvents.onWindowFocusLost();
                windowEvents.onWindowFocusGained();
            }
            if (failures.contains("long-save"))
            {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(2500));
            }
            if (!Collections.disjoint(failures, List.of("window-closes-in-save", "quit-meanwhile", "save-needs-window")))
            {
                handleWindowEvents();
            }
            failIn("onShutdown");
            if (failures.contains("last-frame"))
            {
                waitFor(inFrame.join());
            }
            if (failures.contains("exit-in-update") && System.nanoTime() - exitedAt >= TimeUnit.SECONDS.toNanos(1))
            {
                System.out.println(LATE);
            }
            System.out.println(SAVED);
            scene = null;
        }

        /** As a dialog does. The window's thread comes to the end of this only after its events, if they let it go on. */
        private static void handleWindowEvents()
        {
            if (!EventQueue.isDispatchThread())
            {
                runOnWindowThread(() -> { });
                return;
            }
            SecondaryLoop events = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            EventQueue.invokeLater(events::exit);
            events.enter();
        }

        private static void lookUpPicture(Manager manager)
        {
            if (failures.contains("picture"))
            {
                manager.getAssetManager().getImage("letters").getWidth();
            }
        }

        /** As Java's window code does it: all on the event dispatch thread. */
        private void clickClose()
        {
            EventQueue.invokeLater(() -> gameWindow.handleClosing(() ->
            {
                windowEvents.onWindowClosing();
                gameWindow.afterClosingListeners();
                System.exit(0);
            }));
        }

        private synchronized void quitLocked()
        {
            if (failures.contains("quit-meanwhile"))
            {
                new Thread(this::shutdown).start();
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(200));
            }
            if (failures.contains("focus-changes-before-quit"))
            {
                windowEvents.onWindowFocusLost();
                // Comes after that event, so this goes on also when the engine leaves the hook out.
                EventQueue.invokeLater(() -> losingFocus.complete(null));
                losingFocus.join();
            }
            shutdown();
        }

        /** Long enough for a shutdown() that does not wait for this frame to let go of the scene it uses. */
        private void goOnAfterShutdown()
        {
            waitUntilStopped();
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(200));
        }

        private void waitUntilStopped()
        {
            while (isRunning())
            {
                Thread.onSpinWait();
            }
        }

        private static void waitFor(Thread thread)
        {
            try
            {
                thread.join();
            }
            catch (InterruptedException e)
            {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Like a real window, it keeps the program alive until it closes, and closes only on the event dispatch thread. */
    private static final class StandInWindow extends GameWindow
    {
        private final CompletableFuture<Void> closed = new CompletableFuture<>();

        private StandInWindow()
        {
            super("RPG Example", 320, 240, 1);
            new Thread(closed::join).start();
            // Behind a real window that thread already runs. Its slow start would let a save end before a click.
            runOnWindowThread(() -> { });
        }

        /** Another thread waits for that one, as in java.awt.Window.dispose(). */
        @Override
        void close()
        {
            if (EventQueue.isDispatchThread())
            {
                closed.complete(null);
                return;
            }
            runOnWindowThread(() -> closed.complete(null));
        }

        @Override
        boolean endsProgram()
        {
            return true;
        }
    }

    private static void runOnWindowThread(Runnable task)
    {
        try
        {
            EventQueue.invokeAndWait(task);
        }
        catch (InterruptedException | InvocationTargetException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static final class Art
    {
        static int width = Integer.parseInt("wide");
    }
}
