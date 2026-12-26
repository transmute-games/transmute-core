package TransmuteCore.core;

import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: a game whose init() throws logs why and ends with a failure code, unless its own exception
 * handling says to go on. Each game is its own program, started the way a player starts it. They have no
 * window, because the engine's tests run without a display.
 */
public class FailedStartTest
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
    public void aGameThatGoesOnAfterExceptionsStillUpdates() throws Exception
    {
        String log = logOfGameEndingWith(UPDATED, "go-on");
        assertTrue(log, log.contains("For input string: \"big\""));
    }

    private static final int UPDATED = 42;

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
        private final String failure;
        private final GameSpec spec;

        private FailingGame(GameConfig config, String failure, GameSpec spec)
        {
            super(config);
            this.failure = failure;
            this.spec = spec;
        }

        public static void main(String[] args)
        {
            GameConfig config = new GameConfig.Builder()
                .headless(true)
                .showStartScreen(false)
                .stopOnException(!args[0].equals("go-on"))
                .build();
            new FailingGame(config, args[0], GameSpec.loadFile(Path.of(args[1]))).start();
        }

        @Override
        public void init()
        {
            if (failure.equals("static-field"))
            {
                System.out.println(Art.width);
            }
            spec.createWorld();
        }

        @Override
        public void update(Manager manager, double delta)
        {
            System.exit(UPDATED);
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
        }
    }

    private static final class Art
    {
        static int width = Integer.parseInt("wide");
    }
}
