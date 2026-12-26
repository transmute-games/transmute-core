package games.example.platformer;

import TransmuteCore.core.GameSpec;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.util.verify.FrameAssert;
import TransmuteCore.util.verify.GameHarness;
import TransmuteCore.util.verify.PlaytestScript;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Agent-style playtest: fall, then jump via PlaytestScript + pixel asserts.
 */
public class PlatformerPlaytest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    private static PlatformerGame headlessGame()
    {
        return headlessGame(PlatformerGame.loadSpec());
    }

    private static PlatformerGame headlessGame(GameSpec spec)
    {
        return new PlatformerGame(PlatformerGame.config(spec, true), spec.getClearColor());
    }

    @Test
    public void scriptedJumpLeavesGround()
    {
        try (GameHarness harness = GameHarness.of(PlatformerPlaytest::headlessGame))
        {
            harness.step(1);
            PlatformerGame game = (PlatformerGame) harness.game();
            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();

            int guard = 0;
            while (!game.getPlayer().isOnGround() && guard++ < 200)
            {
                harness.step(1);
            }
            assertTrue(game.getPlayer().isOnGround());
            int groundedY = game.getPlayer().getY();

            PlaytestScript.loadClasspath("playtests/jump.script").play(harness, input);

            assertTrue("player should be above grounded Y after jump script",
                game.getPlayer().getY() < groundedY);
            FrameAssert.assertPixel(harness.renderer(), 0, 0, PlatformerGame.loadSpec().getClearColor());
        }
    }

    @Test
    public void landsBeforeJumpWindow()
    {
        try (GameHarness harness = GameHarness.of(PlatformerPlaytest::headlessGame))
        {
            harness.step(1);
            PlatformerGame game = (PlatformerGame) harness.game();
            int guard = 0;
            while (!game.getPlayer().isOnGround() && guard++ < 200)
            {
                harness.step(1);
            }
            assertTrue(game.getPlayer().isOnGround());
            int groundY = game.getConfig().getHeight() - PlatformerGame.GROUND_HEIGHT;
            assertEquals(groundY - Player.HEIGHT, game.getPlayer().getY());
        }
    }

    @Test
    public void clearColorStableWhenIdleOnGround()
    {
        try (GameHarness harness = GameHarness.of(PlatformerPlaytest::headlessGame))
        {
            harness.step(1);
            PlatformerGame game = (PlatformerGame) harness.game();
            int guard = 0;
            while (!game.getPlayer().isOnGround() && guard++ < 200)
            {
                harness.step(1);
            }
            FrameAssert.assertPixel(harness.renderer(), 0, 0, PlatformerGame.loadSpec().getClearColor());
            int hash = FrameAssert.hash(harness.renderer());
            harness.step(5);
            FrameAssert.assertHash(harness.renderer(), hash);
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

        try (GameHarness harness = GameHarness.of(() -> headlessGame(spec)))
        {
            Context screen = (Context) harness.renderer();
            assertEquals(400, screen.getWidth());
            assertEquals(200, screen.getHeight());
            assertEquals(3, harness.game().getConfig().getScale());

            harness.step(1);
            int ground = Color.toPixelInt(100, 100, 100, 255);
            FrameAssert.assertPixel(harness.renderer(), 399, 199, ground);
        }
    }

    /** The bug: editing the background in gamespec.properties had no effect, because the game held a color of its own. */
    @Test
    public void takesItsBackgroundFromTheManifest() throws IOException
    {
        String manifest = Files.readString(Path.of("src/main/resources/gamespec.properties"))
            .replaceFirst("(?m)^clear\\.r=.*", "clear.r=150")
            .replaceFirst("(?m)^clear\\.g=.*", "clear.g=90")
            .replaceFirst("(?m)^clear\\.b=.*", "clear.b=200")
            // Of a repeated key, the last line counts, so this holds whether or not the manifest sets it.
            + "\nclear.a=255\n";
        GameSpec spec = GameSpec.loadFile(Files.writeString(temp.newFile().toPath(), manifest));

        try (GameHarness harness = GameHarness.of(() -> headlessGame(spec)))
        {
            harness.step(1);
            FrameAssert.assertPixel(harness.renderer(), 0, 0, Color.toPixelInt(150, 90, 200, 255));
        }
    }
}
