package TransmuteCore.assets;

import TransmuteCore.assets.types.Font;
import TransmuteCore.graphics.Bitmap;
import TransmuteCore.graphics.sprites.SpriteAtlas;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/** Stated intent: asking the engine for a loaded picture or sprite sheet by name returns it. */
public class AssetLookupTest
{
    private AssetManager assets;

    @Before
    public void loadAPictureAndASheet()
    {
        assets = new AssetManager();
        AssetManager.setGlobalInstance(assets);
        AssetPack.create(assets)
            .image("Letters", AssetPack.DEFAULT_FONT_RESOURCE)
            .image("sheet-letters", AssetPack.DEFAULT_FONT_RESOURCE)
            .registerAndLoad();
    }

    @Test
    public void aLoadedPictureComesBackByName()
    {
        Bitmap picture = assets.getImage("letters");
        assertEquals(208, picture.getWidth());
        assertEquals(40, picture.getHeight());
    }

    @Test
    public void aLoadedSheetIsCutByName()
    {
        SpriteAtlas atlas = SpriteAtlas.fromAsset(assets, "sheet-letters", 8);
        assertEquals(8, atlas.crop(25, 4).getWidth());
    }

    @Test
    public void theLoadedDefaultFontComesBack()
    {
        Font.defaultFont = null;
        AssetPack.create(assets).ensureDefaultFont();

        assertSame(Font.defaultFont, assets.getDefaultFont());
    }

    @Test
    public void anUnknownNameIsNull()
    {
        assertNull(assets.getImage("missing"));
    }
}
