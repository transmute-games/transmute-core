package games.eval.collect;

import TransmuteCore.assets.types.AudioPlayer;
import TransmuteCore.core.GameSpec;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.util.verify.AudioProbe;
import TransmuteCore.util.verify.FrameAssert;
import TransmuteCore.util.verify.GameHarness;
import TransmuteCore.util.verify.PlaytestScript;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Pass criteria for the collect-coin agent eval fixture.
 */
public class CollectEvalTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @After
    public void tearDown()
    {
        AudioPlayer.setMuted(false);
    }

    @Test
    public void scriptWalksOntoCoinAndPlaysPickup()
    {
        var spec = CollectGame.loadSpec();
        try (GameHarness harness = GameHarness.of(() -> new CollectGame(CollectGame.config(spec, true), spec));
             AudioProbe probe = AudioProbe.install())
        {
            AudioPlayer.setMuted(true);
            harness.step(1);
            CollectGame game = (CollectGame) harness.game();
            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();

            PlaytestScript.loadClasspath("playtests/collect.script").play(harness, input);

            assertEquals(1, game.getCollected());
            assertTrue(game.getPlayer().getX() >= CollectGame.TILE * 5);
            probe.assertPlayed("pickup");
            // Interior clear (border tiles are solid-colored at the edges)
            FrameAssert.assertPixel(harness.renderer(), CollectGame.TILE + 1, CollectGame.TILE + 1, spec.getClearColor());
        }
    }

    /** The bug: editing the size in gamespec.properties had no effect, because the game held a size of its own. */
    @Test
    public void takesItsSizeFromTheManifest() throws IOException
    {
        String manifest = Files.readString(Path.of("src/main/resources/gamespec.properties"))
            .replaceFirst("(?m)^width=.*", "width=400")
            .replaceFirst("(?m)^height=.*", "height=200")
            .replaceFirst("(?m)^scale=.*", "scale=3");
        GameSpec spec = GameSpec.loadFile(Files.writeString(temp.newFile().toPath(), manifest));

        try (GameHarness harness = GameHarness.of(() -> new CollectGame(CollectGame.config(spec, true), spec)))
        {
            Context screen = (Context) harness.renderer();
            assertEquals(400, screen.getWidth());
            assertEquals(200, screen.getHeight());
            assertEquals(3, harness.game().getConfig().getScale());
        }
    }

    /**
     * The bug: with another background in gamespec.properties, the game drew it but failed its own headless check,
     * which compared the screen with a color of its own.
     */
    @Test
    public void takesItsBackgroundFromTheManifest() throws Exception
    {
        String manifest = Files.readString(Path.of("src/main/resources/gamespec.properties"))
            .replaceFirst("(?m)^clear\\.r=.*", "clear.r=150")
            .replaceFirst("(?m)^clear\\.g=.*", "clear.g=90")
            .replaceFirst("(?m)^clear\\.b=.*", "clear.b=200")
            // Of a repeated key, the last line counts, so this holds whether or not the manifest sets it.
            + "\nclear.a=255\n";
        Path edited = Files.writeString(temp.getRoot().toPath().resolve("gamespec.properties"), manifest);
        GameSpec spec = GameSpec.loadFile(edited);

        try (GameHarness harness = GameHarness.of(() -> new CollectGame(CollectGame.config(spec, true), spec)))
        {
            harness.step(1);
            FrameAssert.assertPixel(harness.renderer(), CollectGame.TILE + 1, CollectGame.TILE + 1,
                Color.toPixelInt(150, 90, 200, 255));
        }

        // main reads the manifest from the classpath, where the edited copy comes first.
        Process headless = new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", temp.getRoot() + File.pathSeparator + System.getProperty("java.class.path"),
            CollectGame.class.getName(), "--headless").redirectErrorStream(true).start();
        String output = new String(headless.getInputStream().readAllBytes());
        assertEquals(output, 0, headless.waitFor());
    }
}
