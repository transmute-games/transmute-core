package TransmuteCore.core;

import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: a game whose onEngineStart(), init(), update() or render() throws logs why and ends with a
 * failure code, unless its own exception handling says to go on. Each game is its own program, started the way
 * a player starts it. They have no window, because the engine's tests run without a display.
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

    /** After shutdown() the engine still draws the frame it is in, without what the game has let go of. */
    @Test
    public void aGameThatQuitsIsNotAFailedGame() throws Exception
    {
        String log = logOfGameEndingWith(0, "quit");
        assertTrue(log, log.contains(SAVED));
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

    private String logOfGameEndingWith(int code, String failure) throws Exception
    {
        Path manifest = Files.writeString(temp.newFile("gamespec.properties").toPath(),
            "title=RPG Example\nwidth=320\nheight=240\nworld.cols=40\nworld.rows=20\nworld.tile=big\n");
        Path log = temp.newFile().toPath();
        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process program = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
            FailingGame.class.getName(), failure, manifest.toString())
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
        private final CompletableFuture<Thread> updating = new CompletableFuture<>();
        private final CompletableFuture<Void> quitting = new CompletableFuture<>();
        private StringBuilder scene = new StringBuilder("village");
        private int updates;
        private int renders;

        private FailingGame(GameConfig config, GameSpec spec)
        {
            super(config);
            this.spec = spec;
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
            game.start();
            if (failures.contains("last-frame"))
            {
                game.updating.join();
                game.shutdown();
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
                shutdown();
            }
            if (failures.contains("last-frame"))
            {
                updating.complete(Thread.currentThread());
                quitting.join();
                failIn("last-frame");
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
            scene.append(" at night");
            failIn("render");
        }

        @Override
        public void onShutdown()
        {
            failIn("onShutdown");
            if (failures.contains("last-frame"))
            {
                quitting.complete(null);
                waitFor(updating.join());
            }
            System.out.println(SAVED);
            scene = null;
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

    private static final class Art
    {
        static int width = Integer.parseInt("wide");
    }
}
