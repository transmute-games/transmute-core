package games.example.hello;

import TransmuteCore.core.GameConfig;
import TransmuteCore.core.GameSpec;
import TransmuteCore.graphics.Context;
import TransmuteCore.util.verify.FrameAssert;
import TransmuteCore.util.verify.GameHarness;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

public class HelloGameTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void headlessFrameIsStable()
    {
        GameSpec spec = GameSpec.loadClasspath("gamespec.properties");
        GameConfig config = HelloGame.config(spec, true);

        try (GameHarness harness = GameHarness.of(() -> new HelloGame(config, spec.getClearColor())))
        {
            harness.step(1);
            FrameAssert.assertPixel(harness.renderer(), 0, 0, spec.getClearColor());
            int hash = FrameAssert.hash(harness.renderer());
            harness.step(2);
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

        try (GameHarness harness = GameHarness.of(
            () -> new HelloGame(HelloGame.config(spec, true), spec.getClearColor())))
        {
            Context screen = (Context) harness.renderer();
            assertEquals(400, screen.getWidth());
            assertEquals(200, screen.getHeight());
            assertEquals(3, harness.game().getConfig().getScale());
        }
    }
}
