package TransmuteCore.graphics;

import TransmuteCore.graphics.sprites.Spritesheet;
import org.junit.Test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: sprites draw on a machine without a display, and show the right part as they leave
 * the left and top edges. The engine's test task sets java.awt.headless.
 */
public class SpriteDrawingTest
{
    private static final int R = 0xFFFF0000;
    private static final int G = 0xFF00FF00;
    private static final int B = 0xFF0000FF;
    private static final int W = 0xFFFFFFFF;
    private static final int K = 0xFF000000;

    /** Three by three, every column and row different, so a wrong part is visible. */
    private static Bitmap sprite()
    {
        return new Bitmap(new int[] {
            R, G, B,
            G, B, W,
            B, W, R}, 3, 3);
    }

    @Test
    public void aSpriteDrawsWithoutADisplay()
    {
        Context ctx = new Context(3, 3);
        ctx.renderBitmap(sprite(), 0, 0);
        assertArrayEquals(new int[] {R, G, B, G, B, W, B, W, R}, ctx.getPixels());
    }

    @Test
    public void aScaledSpriteKeepsHardPixelEdges()
    {
        Bitmap doubled = sprite().getScaled(2f);
        assertEquals(6, doubled.getWidth());
        assertArrayEquals(new int[] {R, R, G, G, B, B}, java.util.Arrays.copyOf(doubled.getData(), 6));
    }

    @Test
    public void aScaledSpriteSheetKeepsItsCells()
    {
        BufferedImage image = sprite().getImage();
        Spritesheet doubled = new Spritesheet(image, 3).getScaled(2f);
        assertEquals(6, doubled.crop(0, 0).getWidth());
    }

    @Test
    public void leavingTheLeftEdgeShowsTheRightHandColumns()
    {
        Context ctx = new Context(3, 3);
        ctx.clear(K);
        ctx.renderBitmap(sprite(), -2, 0);
        assertArrayEquals(new int[] {B, K, K, W, K, K, R, K, K}, ctx.getPixels());
    }

    @Test
    public void leavingTheTopEdgeShowsTheBottomRows()
    {
        Context ctx = new Context(3, 3);
        ctx.clear(K);
        ctx.renderBitmap(sprite(), 0, -2);
        assertArrayEquals(new int[] {B, W, R, K, K, K, K, K, K}, ctx.getPixels());
    }

    /**
     * A game's headless check is its own program, started without java.awt.headless. Drawing that
     * starts the window toolkit on macOS leaves that program running after its last line.
     */
    @Test
    public void aProgramThatDrewASpriteExits() throws Exception
    {
        String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process program = new ProcessBuilder(java, "-Djava.awt.headless=false",
            "-cp", System.getProperty("java.class.path"), DrawOnce.class.getName())
            .inheritIO().start();
        try
        {
            assertTrue("still running 30 seconds after drawing", program.waitFor(30, TimeUnit.SECONDS));
            assertEquals(0, program.exitValue());
        }
        finally
        {
            program.destroyForcibly();
        }
    }

    public static final class DrawOnce
    {
        public static void main(String[] args)
        {
            new Context(8, 8).renderBitmap(sprite(), 0, 0);
        }
    }
}
