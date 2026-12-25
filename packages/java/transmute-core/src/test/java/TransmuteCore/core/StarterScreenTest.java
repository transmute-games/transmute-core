package TransmuteCore.core;

import TransmuteCore.assets.AssetPack;
import TransmuteCore.core.interfaces.services.IRenderer;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
import TransmuteCore.util.verify.GameHarness;
import org.junit.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.imageio.ImageIO;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: new games from the starter templates fill the whole window and show their text,
 * with a font file that holds real letters.
 */
public class StarterScreenTest
{
    private static final int WHITE = Color.toPixelInt(255, 255, 255, 255);

    @Test
    public void scaleEnlargesTheWindowWithoutShrinkingTheDrawingArea()
    {
        try (GameHarness harness = GameHarness.of(() -> new TextGame(starterConfig(), "")))
        {
            assertEquals(320, harness.renderer().getWidth());
            assertEquals(240, harness.renderer().getHeight());
        }
    }

    @Test
    public void textDrawsAfterAStarterLoadsTheDefaultFont()
    {
        try (GameHarness harness = GameHarness.of(() -> new TextGame(starterConfig(), "SPACE JUMP")))
        {
            harness.step(1);
            long lit = Arrays.stream(((Context) harness.renderer()).getPixels())
                .filter(pixel -> pixel == WHITE).count();
            assertTrue("no text was drawn", lit > 0);
        }
    }

    @Test
    public void centeredTextSkipsACharacterTheFontDoesNotHave()
    {
        try (GameHarness harness = GameHarness.of(() -> new TextGame(starterConfig(), "")))
        {
            harness.step(1);
            ((Context) harness.renderer()).renderTextCentered("Caf\u00e9", 160, 120, WHITE);
        }
    }

    @Test
    public void everyLetterAndDigitHasItsOwnShape() throws IOException
    {
        // The sheet is 26 cells of 8 by 10 pixels per row: A-Z, a-z, then the digits.
        BufferedImage sheet;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(AssetPack.DEFAULT_FONT_RESOURCE))
        {
            sheet = ImageIO.read(in);
        }
        Set<String> shapes = new HashSet<>();
        for (int cell = 0; cell < 26 + 26 + 10; cell++)
        {
            int[] pixels = sheet.getRGB(cell % 26 * 8, cell / 26 * 10, 8, 10, null, 0, 8);
            assertTrue("blank glyph in cell " + cell, Arrays.stream(pixels).anyMatch(p -> p >>> 24 != 0));
            shapes.add(Arrays.toString(pixels));
        }
        assertEquals(62, shapes.size());
    }

    private static GameConfig starterConfig()
    {
        return new GameConfig.Builder()
            .title("Starter").version("1.0.0")
            .size(320, 240).scale(2)
            .headless(true).showStartScreen(false)
            .build();
    }

    private static final class TextGame extends TransmuteCore
    {
        private final String text;

        TextGame(GameConfig config, String text)
        {
            super(config);
            this.text = text;
        }

        @Override
        public void init()
        {
            getManager().bootstrapDefaults();
            AssetPack.create(getManager().getAssetManager())
                .font(AssetPack.DEFAULT_FONT_RESOURCE)
                .ensureDefaultFont();
        }

        @Override
        public void update(Manager manager, double delta)
        {
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
            ((Context) renderer).renderText(text, 10, 10, WHITE);
        }
    }
}
