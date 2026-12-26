package TransmuteCore.graphics;

import TransmuteCore.core.GameWindow;
import TransmuteCore.core.Manager;
import TransmuteCore.core.interfaces.Cortex;
import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Test;

import java.awt.BufferCapabilities;
import java.awt.Canvas;
import java.awt.Graphics;
import java.awt.ImageCapabilities;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.Map;
import java.util.function.BiConsumer;

import static org.junit.Assert.assertEquals;

/**
 * Stated intent: a game that clears its screen with a see-through color, through clear(color) or
 * setClearColor(color), shows only the current frame in its window, so nothing that moves leaves a trail. The
 * engine's tests run without a display, so the window and the image copied to it are pictures in memory here.
 */
public class RenderPipelineTest
{
    // The platformer example's screen, and its player where it starts to fall and where it lands.
    private static final int WIDTH = 320;
    private static final int HEIGHT = 240;
    private static final int PLAYER_SIZE = 16;
    private static final int PLAYER_X = 10;
    private static final int START_Y = 50;
    private static final int GROUND_Y = 204;
    private static final int PLAYER = 0xFF64C8FF;

    /** The example's background, 40, 60, 80, at two strengths, and how each looks over black. */
    private static final Map<Integer, Integer> SHOWN = Map.of(0x80283C50, 0xFF141E28, 0x00283C50, 0xFF000000);

    @Test
    public void clearingWithASeeThroughColorShowsOnlyTheCurrentFrame()
    {
        showsOnlyTheCurrentFrame(Context::clear);
    }

    @Test
    public void aSeeThroughClearColorShowsOnlyTheCurrentFrame()
    {
        showsOnlyTheCurrentFrame(Context::setClearColor);
    }

    private static void showsOnlyTheCurrentFrame(BiConsumer<Context, Integer> setBackground)
    {
        SHOWN.forEach((color, shown) ->
        {
            FallingPlayer game = new FallingPlayer(setBackground, color);
            PictureWindow window = new PictureWindow();
            RenderPipeline pipeline = new RenderPipeline(game, new Context(WIDTH, HEIGHT), window, () -> null,
                2, WIDTH, HEIGHT, 1)
            {
                @Override
                VolatileImage createNativeImage(int width, int height)
                {
                    return window.picture.createGraphics().getDeviceConfiguration()
                        .createCompatibleVolatileImage(width, height, VolatileImage.TRANSLUCENT);
                }
            };
            for (int y = START_Y; y <= GROUND_Y; y += 14)
            {
                game.playerY = y;
                pipeline.render();
            }

            for (int y = 0; y < HEIGHT; y++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    boolean onPlayer = x >= PLAYER_X && x < PLAYER_X + PLAYER_SIZE
                        && y >= GROUND_Y && y < GROUND_Y + PLAYER_SIZE;
                    assertEquals("background " + Integer.toHexString(color) + " at " + x + "," + y,
                        Integer.toHexString(onPlayer ? PLAYER : shown),
                        Integer.toHexString(window.picture.getRGB(x, y)));
                }
            }
        });
    }

    private static final class FallingPlayer implements Cortex
    {
        private final BiConsumer<Context, Integer> setBackground;
        private final int background;
        private int playerY;

        private FallingPlayer(BiConsumer<Context, Integer> setBackground, int background)
        {
            this.setBackground = setBackground;
            this.background = background;
        }

        @Override
        public void init()
        {
        }

        @Override
        public void update(Manager manager, double delta)
        {
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
            Context screen = (Context) renderer;
            setBackground.accept(screen, background);
            screen.renderFilledRectangle(PLAYER_X, playerY, PLAYER_SIZE, PLAYER_SIZE, PLAYER);
        }
    }

    private static final class PictureWindow extends GameWindow
    {
        private final BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        private final Canvas canvas = new Canvas();

        private PictureWindow()
        {
            super("Platformer Example", WIDTH, HEIGHT, 1);
        }

        @Override
        public Canvas getCanvas()
        {
            return canvas;
        }

        @Override
        public BufferStrategy getBufferStrategy()
        {
            return new BufferStrategy()
            {
                @Override
                public BufferCapabilities getCapabilities()
                {
                    ImageCapabilities unaccelerated = new ImageCapabilities(false);
                    return new BufferCapabilities(unaccelerated, unaccelerated, null);
                }

                @Override
                public Graphics getDrawGraphics()
                {
                    return picture.createGraphics();
                }

                @Override
                public boolean contentsLost()
                {
                    return false;
                }

                @Override
                public boolean contentsRestored()
                {
                    return false;
                }

                @Override
                public void show()
                {
                }
            };
        }
    }
}
