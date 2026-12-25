package TransmuteCore.core;

import TransmuteCore.assets.types.Font;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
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
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Stated intent: the engine README's quick start shows its text when run, and tutorial 2's sprite
 * sheet example compiles. Both are taken from the documents, as a newcomer copies them.
 */
public class DocumentedExamplesTest
{
    private static final Path README = Path.of("README.md");
    private static final Path SPRITES_TUTORIAL = Path.of("../../../docs/tutorials/02-sprites-and-animation.md");
    private static final Pattern JAVA_BLOCK = Pattern.compile("```java\\n(.*?)```", Pattern.DOTALL);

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
        URL[] classes = {folder.getRoot().toURI().toURL()};
        try (URLClassLoader loader = new URLClassLoader(classes, getClass().getClassLoader()))
        {
            TransmuteCore game = (TransmuteCore) loader.loadClass("MyGame")
                .getConstructor(GameConfig.class).newInstance(config);
            try (GameHarness harness = GameHarness.of(() -> game))
            {
                harness.step(1);
                int white = Color.toPixelInt(255, 255, 255, 255);
                assertTrue("no text was drawn",
                    Arrays.stream(((Context) harness.renderer()).getPixels()).anyMatch(pixel -> pixel == white));
            }
        }
    }

    @Test
    public void theSpriteSheetExampleCompiles() throws Exception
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
    }

    private static String javaBlocks(Path document, String containing) throws IOException
    {
        String blocks = JAVA_BLOCK.matcher(Files.readString(document)).results()
            .map(block -> block.group(1))
            .filter(block -> block.contains(containing))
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
