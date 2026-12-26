package games.eval.menu;

import TransmuteCore.core.GameSpec;
import TransmuteCore.graphics.Color;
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

public class MenuEvalTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void enterFromMenuPushesPlay()
    {
        var spec = MenuGame.loadSpec();
        assertEquals("menu", spec.getInitialState());

        try (GameHarness harness = GameHarness.of(() -> new MenuGame(MenuGame.config(spec, true), spec)))
        {
            harness.step(1);
            MenuGame game = (MenuGame) harness.game();
            assertEquals("menu", game.states().peek().getName());

            SimulatedInput input = (SimulatedInput) game.getManager().getInputHandler();
            input.pressKey(KeyEvent.VK_ENTER);
            harness.step(1);

            assertEquals("play", game.states().peek().getName());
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

        try (GameHarness harness = GameHarness.of(() -> new MenuGame(MenuGame.config(spec, true), spec)))
        {
            Context screen = (Context) harness.renderer();
            assertEquals(400, screen.getWidth());
            assertEquals(200, screen.getHeight());
            assertEquals(3, harness.game().getConfig().getScale());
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

        try (GameHarness harness = GameHarness.of(() -> new MenuGame(MenuGame.config(spec, true), spec)))
        {
            harness.step(1);
            FrameAssert.assertPixel(harness.renderer(), 0, 0, Color.toPixelInt(150, 90, 200, 255));
        }
    }
}
