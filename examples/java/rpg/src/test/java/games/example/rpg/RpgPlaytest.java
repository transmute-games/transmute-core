package games.example.rpg;

import TransmuteCore.core.GameSpec;
import TransmuteCore.graphics.Context;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.util.verify.FrameAssert;
import TransmuteCore.util.verify.GameHarness;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RpgPlaytest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void movesRightUntilBlockedByWall()
    {
        try (GameHarness harness = GameHarness.of(() -> {
            GameSpec spec = RpgGame.loadSpec();
            return new RpgGame(RpgGame.config(spec, true), spec);
        }))
        {
            harness.step(1);
            RpgGame game = (RpgGame) harness.game();
            int startX = game.getPlayer().getX();
            int startY = game.getPlayer().getY();

            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();
            input.holdKey(KeyEvent.VK_RIGHT);
            harness.step(20);

            assertTrue(game.getPlayer().getX() > startX);
            assertEquals(startY, game.getPlayer().getY());
            FrameAssert.assertPixel(
                harness.renderer(),
                game.getCamera().worldToScreenX(game.getPlayer().getX() + Player.SIZE / 2),
                game.getCamera().worldToScreenY(game.getPlayer().getY() + Player.SIZE / 2),
                Player.COLOR);

            // Drive into the right border wall and ensure we stop
            int prev = -1;
            int stable = 0;
            for (int i = 0; i < 500 && stable < 5; i++)
            {
                harness.step(1);
                int x = game.getPlayer().getX();
                if (x == prev)
                {
                    stable++;
                }
                else
                {
                    stable = 0;
                    prev = x;
                }
            }
            assertTrue("should stop against solid border", stable >= 5);
            assertFalse(game.getWorld().blocks(
                game.getPlayer().getX(), game.getPlayer().getY(), Player.SIZE, Player.SIZE));
        }
    }

    @Test
    public void cannotEnterInteriorSolidTiles()
    {
        try (GameHarness harness = GameHarness.of(() -> {
            GameSpec spec = RpgGame.loadSpec();
            return new RpgGame(RpgGame.config(spec, true), spec);
        }))
        {
            harness.step(1);
            RpgGame game = (RpgGame) harness.game();
            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();

            // Down to row 7, then right into the solid tile at column 5 (x = 80).
            input.holdKey(KeyEvent.VK_DOWN);
            harness.step(40);
            input.releaseKey(KeyEvent.VK_DOWN);
            input.holdKey(KeyEvent.VK_RIGHT);
            harness.step(100);

            assertEquals(80 - Player.SIZE, game.getPlayer().getX());
            assertFalse(
                "player AABB must never overlap solids",
                game.getWorld().blocks(
                    game.getPlayer().getX(),
                    game.getPlayer().getY(),
                    Player.SIZE,
                    Player.SIZE));
        }
    }

    @Test
    public void collectingTriggerFiresWhenWalkingIntoPickup()
    {
        try (GameHarness harness = GameHarness.of(() -> {
            GameSpec spec = RpgGame.loadSpec();
            return new RpgGame(RpgGame.config(spec, true), spec);
        }))
        {
            harness.step(1);
            RpgGame game = (RpgGame) harness.game();
            assertEquals(0, game.getCollected());
            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();
            input.holdKey(KeyEvent.VK_RIGHT);
            harness.step(20);
            assertTrue(game.getCollected() >= 1);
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

        try (GameHarness harness = GameHarness.of(() -> new RpgGame(RpgGame.config(spec, true), spec)))
        {
            Context screen = (Context) harness.renderer();
            assertEquals(400, screen.getWidth());
            assertEquals(200, screen.getHeight());
            assertEquals(3, harness.game().getConfig().getScale());

            // In the level's far corner the player is at (608, 288) of 640x320,
            // and the camera stops at (240, 120).
            harness.step(1);
            SimulatedInput input = (SimulatedInput) harness.game().getManager().getInputHandler();
            input.holdKey(KeyEvent.VK_DOWN);
            harness.step(130);
            input.holdKey(KeyEvent.VK_RIGHT);
            harness.step(290);
            FrameAssert.assertPixel(harness.renderer(), 376, 176, Player.COLOR);
        }
    }
}
