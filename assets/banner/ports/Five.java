import TransmuteCore.core.*;
import TransmuteCore.core.interfaces.services.IRenderer;
import TransmuteCore.graphics.*;
import TransmuteCore.util.verify.*;
import TransmuteCore.world.World;

import java.nio.*;
import java.nio.file.*;

/**
 * Java's copy of the small program each of the five languages has here. Each plays
 * gamespec.properties and saves every frame for the banner's Languages scene. They draw the world
 * and no text, because Python's package cannot draw text.
 */
public class Five extends TransmuteCore {
    World w;
    int t;
    GameSpec s;

    Five(GameConfig c, GameSpec s) {
        super(c);
        this.s = s;
    }

    public void init() {
        getManager().bootstrapDefaults();
        w = s.createWorld().solidColor(Color.toPixelInt(82, 100, 71, 255));
    }

    public void update(Manager m, double d) {
        int k = t++ % 96;
        if (!w.findActor("player")
                .tryMove(
                        k < 32 ? 2 : k < 48 ? 0 : k < 80 ? -2 : 0,
                        k < 32 ? 0 : k < 48 ? 2 : k < 80 ? 0 : -2))
            throw new IllegalStateException("blocked");
        w.update(m, d);
    }

    public void render(Manager m, IRenderer r) {
        w.render(m, r);
    }

    public static void main(String[] a) throws Exception {
        GameSpec s = GameSpec.loadFile(Path.of(a[0] + "/gamespec.properties"));
        GameConfig c =
                new GameConfig.Builder()
                        .title("f")
                        .version("1.0.0")
                        .size(88, 56)
                        .scale(1)
                        .headless(true)
                        .showStartScreen(false)
                        .build();
        ByteBuffer b = ByteBuffer.allocate(96 * 88 * 56 * 4).order(ByteOrder.LITTLE_ENDIAN);
        try (GameHarness h = GameHarness.of(() -> new Five(c, s))) {
            for (int i = 0; i < 96; i++) {
                h.step(1);
                for (int p : ((Context) h.renderer()).getPixels()) b.putInt(p);
            }
        }
        Files.write(Path.of(a[0] + "/java.bin"), b.array());
    }
}
