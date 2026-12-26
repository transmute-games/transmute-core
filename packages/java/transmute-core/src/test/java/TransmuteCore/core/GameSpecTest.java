package TransmuteCore.core;

import TransmuteCore.graphics.Context;
import TransmuteCore.util.verify.FrameAssert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class GameSpecTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void parsesClasspathManifest()
    {
        GameSpec spec = GameSpec.loadClasspath("gamespec-fixture.properties");
        assertEquals("Fixture Game", spec.getTitle());
        GameConfig config = spec.toGameConfig();
        assertEquals(160, config.getWidth());
        assertEquals(90, config.getHeight());
        assertEquals(2, config.getScale());
        assertFalse(config.isHeadless());
    }

    @Test
    public void createWorldFromManifest()
    {
        GameSpec spec = GameSpec.loadClasspath("gamespec-world-fixture.properties");
        var world = spec.createWorld();
        assertEquals(8, world.getCols());
        assertEquals(6, world.getRows());
        assertTrue(world.isSolid(0, 0));
        assertTrue(world.isSolid(3, 2));
        assertEquals("play", spec.getInitialState());

        var hero = world.findActor("hero");
        assertNotNull(hero);
        assertEquals(32, hero.getX());
        assertEquals(32, hero.getY());

        var coin = world.findTrigger("coin");
        assertNotNull(coin);
        assertEquals(64, coin.getX());
    }

    /**
     * The bug: with clear.a below 255 a game showed its background blended over black, but failed its own checks,
     * which compared the screen with the color before blending.
     */
    @Test
    public void seeThroughBackgroundIsTheColorTheScreenShows() throws IOException
    {
        String manifest = Files.readString(Path.of("src/test/resources/gamespec-world-fixture.properties"));
        for (var shown : Map.of("128", 0xFF321E64, "0", 0xFF000000).entrySet())
        {
            GameSpec spec = GameSpec.loadFile(Files.writeString(temp.newFile().toPath(),
                manifest + "\nclear.r=100\nclear.g=60\nclear.b=200\nclear.a=" + shown.getKey() + "\n"));
            Context screen = new Context(128, 96);
            screen.clear();
            spec.createWorld().render(null, screen);

            // Tile 1,1 is inside the border and holds nothing.
            FrameAssert.assertPixel(screen, 16, 16, shown.getValue());
            FrameAssert.assertPixel(screen, 16, 16, spec.getClearColor());
        }
    }
}
