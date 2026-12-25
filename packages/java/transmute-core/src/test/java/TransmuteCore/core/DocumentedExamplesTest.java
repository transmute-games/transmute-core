package TransmuteCore.core;

import TransmuteCore.assets.AssetManager;
import TransmuteCore.assets.types.Font;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
import TransmuteCore.graphics.sprites.Animation;
import TransmuteCore.util.verify.GameHarness;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: the engine README's quick start shows its text when run; tutorial 2's sprite sheet
 * example compiles, and its walk and the cookbook's sprite atlas walk change frame at the speed they
 * state and keep going. All are taken from the documents, as a newcomer copies them; the sheet they
 * load is this project's own test picture, four steps of a walking figure.
 */
public class DocumentedExamplesTest
{
    private static final Path README = Path.of("README.md");
    private static final Path SPRITES_TUTORIAL = Path.of("../../../docs/tutorials/02-sprites-and-animation.md");
    private static final Path COOKBOOK = Path.of("../../../docs/COOKBOOK.md");

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Before
    public void startWithoutADefaultFont()
    {
        // The default font outlives a game, so one loaded by another test would hide a missing one.
        Font.defaultFont = null;
    }

    @Test
    public void theQuickStartShowsItsText() throws Exception
    {
        compile("MyGame", javaBlocks(README, "class MyGame"));

        GameConfig config = new GameConfig.Builder()
            .title("My Game").version("1.0")
            .dimensions(320, GameConfig.ASPECT_RATIO_SQUARE).scale(3)
            .headless(true).showStartScreen(false)
            .build();
        try (URLClassLoader loader = compiledClasses(); GameHarness harness = start(loader, "MyGame", config))
        {
            harness.step(1);
            int white = Color.toPixelInt(255, 255, 255, 255);
            assertTrue("no text was drawn",
                Arrays.stream(((Context) harness.renderer()).getPixels()).anyMatch(pixel -> pixel == white));
        }
    }

    @Test
    public void theSpriteSheetExampleWalksAtItsStatedSpeed() throws Exception
    {
        // The tutorial shows members to add to tutorial 1's class, so only its imports and shell are supplied here.
        String game = "import TransmuteCore.core.*;\n"
            + "import TransmuteCore.core.interfaces.services.IRenderer;\n"
            + "import TransmuteCore.graphics.*;\n"
            + "import TransmuteCore.graphics.sprites.*;\n"
            + "import TransmuteCore.math.Tuple2i;\n"
            + "public class Game extends TransmuteCore {\n"
            + "public Game(GameConfig config) { super(config); }\n"
            + javaBlocks(SPRITES_TUTORIAL, "@Override")
            + "}\n";

        compile("Game", game);

        GameConfig config = new GameConfig.Builder()
            .title("Sprites").version("1.0")
            .size(320, 180).scale(2)
            .headless(true).showStartScreen(false)
            .build();
        try (URLClassLoader loader = compiledClasses(); GameHarness harness = start(loader, "Game", config))
        {
            assertWalks(4, 200, () -> {
                harness.step(1);
                return Arrays.hashCode(((Context) harness.renderer()).getPixels());
            });
        }
    }

    @Test
    public void theSpriteAtlasExampleWalksAtItsStatedSpeed() throws Exception
    {
        // The recipe starts from a game's loaded assets, so only the method around it is supplied here.
        compile("Recipe", "import TransmuteCore.assets.AssetManager;\n"
            + "import TransmuteCore.graphics.sprites.*;\n"
            + "public class Recipe {\n"
            + "public static Animation walk(AssetManager assets) {\n"
            + javaBlocks(COOKBOOK, "SpriteAtlas")
            + "return walk;\n"
            + "}\n"
            + "}\n");

        AssetManager assets = new AssetManager();
        GameSpec.loadFile(Files.writeString(folder.newFile("gamespec.properties").toPath(),
            blocks("properties", COOKBOOK, "image.player"))).loadAssets(assets);
        try (URLClassLoader loader = compiledClasses())
        {
            Animation walk = (Animation) loader.loadClass("Recipe")
                .getMethod("walk", AssetManager.class).invoke(null, assets);
            assertWalks(3, 150, () -> {
                walk.update();
                return walk.getSprite();
            });
        }
    }

    /**
     * Updates until the walk is back at its first frame. Each update is judged by the clock readings on
     * either side of it, so a slow machine stretches the test without failing it.
     */
    private static void assertWalks(int frames, long frameMs, Supplier<Object> update)
    {
        List<Object> shown = new ArrayList<>();
        long earliestChange = System.currentTimeMillis();
        shown.add(update.get());
        long latestChange = System.currentTimeMillis();
        while (shown.size() <= frames)
        {
            long before = System.currentTimeMillis();
            Object frame = update.get();
            long after = System.currentTimeMillis();
            String step = "frame " + shown.size() + " of a " + frames + " frame walk ";
            if (frame.equals(shown.get(shown.size() - 1)))
            {
                assertTrue(step + "stayed past " + frameMs + " ms", before - latestChange <= frameMs);
            }
            else
            {
                assertTrue(step + "left before " + frameMs + " ms", after - earliestChange >= frameMs);
                shown.add(frame);
                earliestChange = before;
                latestChange = after;
            }
        }
        assertEquals("the walk did not show every frame", frames, new HashSet<>(shown).size());
        assertEquals("the walk did not start over", shown.get(0), shown.get(frames));
    }

    private URLClassLoader compiledClasses() throws IOException
    {
        return new URLClassLoader(new URL[] {folder.getRoot().toURI().toURL()}, getClass().getClassLoader());
    }

    private static GameHarness start(ClassLoader loader, String className, GameConfig config) throws Exception
    {
        TransmuteCore game = (TransmuteCore) loader.loadClass(className)
            .getConstructor(GameConfig.class).newInstance(config);
        return GameHarness.of(() -> game);
    }

    private static String javaBlocks(Path document, String containing) throws IOException
    {
        return blocks("java", document, containing);
    }

    private static String blocks(String language, Path document, String containing) throws IOException
    {
        Pattern block = Pattern.compile("```" + language + "\\n(.*?)```", Pattern.DOTALL);
        String blocks = block.matcher(Files.readString(document)).results()
            .map(match -> match.group(1))
            .filter(text -> text.contains(containing))
            .collect(Collectors.joining("\n"));
        assertFalse("no example with " + containing + " in " + document, blocks.isEmpty());
        return blocks;
    }

    private void compile(String className, String source) throws Exception
    {
        Path file = Files.writeString(folder.getRoot().toPath().resolve(className + ".java"), source);
        Path engine = Path.of(TransmuteCore.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        StringWriter messages = new StringWriter();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null))
        {
            boolean compiled = compiler.getTask(messages, files, null,
                List.of("-classpath", engine.toString(), "-d", folder.getRoot().getPath()), null,
                files.getJavaFileObjects(file)).call();
            assertTrue(messages.toString(), compiled);
        }
    }
}
