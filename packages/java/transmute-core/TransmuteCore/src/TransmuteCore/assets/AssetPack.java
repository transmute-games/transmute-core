package TransmuteCore.assets;

import TransmuteCore.assets.types.Audio;
import TransmuteCore.assets.types.Font;
import TransmuteCore.assets.types.Image;
import TransmuteCore.util.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * Deep asset-loading module: one manifest in, assets registered and loaded.
 * <p>
 * Manifest format ({@code gamespec.properties} / {@code assets.properties}):
 * <pre>
 * font=fonts/font.png
 * image.player=sprites/player.png
 * audio.jump=sounds/jump.wav
 * </pre>
 * Paths are classpath resources relative to the classloader root
 * (typically {@code src/main/resources/}).
 */
public final class AssetPack
{
    public static final String DEFAULT_FONT_RESOURCE = "fonts/font.png";

    private final AssetManager assetManager;
    private final Map<String, String> images = new LinkedHashMap<>();
    private final Map<String, String> audio = new LinkedHashMap<>();
    private String fontPath;

    private AssetPack(AssetManager assetManager)
    {
        this.assetManager = Objects.requireNonNull(assetManager, "assetManager");
    }

    /**
     * Creates a pack bound to {@code assetManager}.
     */
    public static AssetPack create(AssetManager assetManager)
    {
        return new AssetPack(assetManager);
    }

    /**
     * Loads a manifest from the classpath and registers + loads all assets.
     *
     * @param resourcePath classpath path, e.g. {@code "gamespec.properties"}
     * @return the loaded pack
     */
    public static AssetPack loadClasspath(AssetManager assetManager, String resourcePath)
    {
        AssetPack pack = create(assetManager);
        try (InputStream in = AssetPack.class.getClassLoader().getResourceAsStream(resourcePath))
        {
            if (in == null)
            {
                throw new IllegalArgumentException("AssetPack manifest not found on classpath: " + resourcePath);
            }
            pack.readManifest(in);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Failed to read AssetPack manifest: " + resourcePath, e);
        }
        pack.registerAndLoad();
        return pack;
    }

    /**
     * Loads a manifest from a filesystem path.
     */
    public static AssetPack loadFile(AssetManager assetManager, Path manifestPath)
    {
        AssetPack pack = create(assetManager);
        try (InputStream in = Files.newInputStream(manifestPath))
        {
            pack.readManifest(in);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Failed to read AssetPack manifest: " + manifestPath, e);
        }
        pack.registerAndLoad();
        return pack;
    }

    /**
     * Ensures the engine default bitmap font is initialized from the bundled resource
     * {@link #DEFAULT_FONT_RESOURCE}, or from {@code fontPath} if set on this pack.
     */
    public AssetPack ensureDefaultFont()
    {
        String path = fontPath != null ? fontPath : DEFAULT_FONT_RESOURCE;
        if (Font.defaultFont == null || !Font.defaultFont.isLoaded())
        {
            replaceDefaultFont(path);
            assetManager.load();
            Logger.info("AssetPack: default font loaded from %s", path);
        }
        else if (!assetManager.containsKey(Font.TYPE, "$default"))
        {
            assetManager.register(Font.defaultFont);
        }
        return this;
    }

    public AssetPack font(String classpathPath)
    {
        this.fontPath = classpathPath;
        return this;
    }

    public AssetPack image(String name, String classpathPath)
    {
        images.put(name, classpathPath);
        return this;
    }

    public AssetPack sound(String name, String classpathPath)
    {
        audio.put(name, classpathPath);
        return this;
    }

    /**
     * Registers configured assets and runs {@link AssetManager#load()}.
     */
    public AssetPack registerAndLoad()
    {
        if (fontPath != null)
        {
            replaceDefaultFont(fontPath);
        }
        for (Map.Entry<String, String> entry : images.entrySet())
        {
            Image image = new Image(entry.getKey(), entry.getValue());
            assetManager.register(image);
        }
        for (Map.Entry<String, String> entry : audio.entrySet())
        {
            Audio clip = new Audio(entry.getKey(), entry.getValue());
            assetManager.register(clip);
        }
        assetManager.load();
        return this;
    }

    /**
     * Registers sprite sheet images from {@code spritesheet.<name>=path} keys and optional
     * {@code spritesheet.<name>.tile=N} (documented convention for agents).
     * Sheets are registered as {@link Image} assets named {@code sheet-<name>}.
     */
    public AssetPack registerSpritesheetsFrom(java.util.Properties props)
    {
        for (String name : props.stringPropertyNames())
        {
            if (!name.startsWith("spritesheet.") || name.endsWith(".tile") || name.endsWith(".cols") || name.endsWith(".rows"))
            {
                continue;
            }
            String sheetName = name.substring("spritesheet.".length());
            String path = props.getProperty(name).trim();
            if (!path.isEmpty())
            {
                image("sheet-" + sheetName, path);
            }
        }
        return this;
    }

    private void replaceDefaultFont(String path)
    {
        // A second "$default" is rejected as a duplicate and would never load, so the old one goes first.
        if (assetManager.containsKey(Font.TYPE, "$default"))
        {
            assetManager.remove(Font.TYPE, "$default");
        }
        Font.initializeDefaultFont(path);
        // A new font registers itself with the global manager only, which may not be this one.
        if (!assetManager.containsKey(Font.TYPE, "$default"))
        {
            assetManager.register(Font.defaultFont);
        }
    }

    public AssetManager getAssetManager()
    {
        return assetManager;
    }

    private void readManifest(InputStream in) throws IOException
    {
        Properties props = new Properties();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
        {
            props.load(reader);
        }
        for (String name : props.stringPropertyNames())
        {
            String value = props.getProperty(name).trim();
            if (value.isEmpty())
            {
                continue;
            }
            if (name.equals("font"))
            {
                fontPath = value;
            }
            else if (name.startsWith("image."))
            {
                images.put(name.substring("image.".length()), value);
            }
            else if (name.startsWith("audio."))
            {
                audio.put(name.substring("audio.".length()), value);
            }
        }
    }
}
