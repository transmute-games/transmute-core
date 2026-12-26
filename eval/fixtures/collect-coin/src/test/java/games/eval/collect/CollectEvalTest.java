package games.eval.collect;

import TransmuteCore.assets.types.AudioPlayer;
import TransmuteCore.core.GameSpec;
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
            FrameAssert.assertPixel(harness.renderer(), CollectGame.TILE + 1, CollectGame.TILE + 1, CollectGame.CLEAR);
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
}
