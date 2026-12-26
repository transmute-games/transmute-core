package games.transmute.cli;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

public class NewGameTest {

    private static final String JAVA_HOME = System.getProperty("java.home");
    private static final Path CLI_JAR = Path.of(System.getProperty("transmute.cli.jar"));

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    /**
     * The bug: a game made outside this repository called an installed {@code gradle} and asked for an engine that
     * no public repository serves, so the CLI's own next step, {@code ./gradlew run}, failed on a newcomer's computer.
     */
    @Test
    public void newGameRunsWithoutGradleOrThisRepository() throws Exception {
        Path games = folderWithNewGame();

        String output = run(games.resolve("my-game"), "./gradlew", "--no-daemon", "--console=plain",
            "-Dmaven.repo.local=" + temp.newFolder("empty-maven-local"), "run", "--args=--headless");

        assertTrue(output, output.contains("headless ok"));
    }

    /** The bug: the CLI asked which template to use, then made a basic game whatever the answer. */
    @Test
    public void newGameIsMadeFromTheTemplatePickedAtThePrompt() throws Exception {
        Path games = temp.newFolder("games").toPath();

        // Picks 2, platformer, then presses Enter at each of the CLI's other questions.
        String output = run(games, "sh", "-ec",
            "printf '2\\n\\n\\n\\n\\n\\n' | \"$JAVA_HOME/bin/java\" -jar \"$0\" new my-game",
            CLI_JAR.toString());

        // Of the three templates, only platformer has this file.
        assertTrue(output, Files.exists(games.resolve("my-game/src/main/java/com/example/mygame/Platform.java")));
    }

    /** The bug: without -y, a script or an agent that gave the questions no answer got a Java stack trace and no game. */
    @Test
    public void newGameTakesTheDefaultsWhenNothingAnswersThePrompt() throws Exception {
        Path installed = temp.newFolder("installed").toPath();
        Files.copy(Path.of("bin/transmute"), installed.resolve("transmute"));
        Files.copy(CLI_JAR, installed.resolve("transmute-cli.jar"));
        Path games = temp.newFolder("games").toPath();

        // GNU nohup gives a command the unreadable input.
        String output = run(games, "sh", "-ec", """
            PATH="$JAVA_HOME/bin:$PATH"
            sh "$0" new empty < /dev/null
            sh "$0" new unreadable 0> /dev/null
            sh "$0" new closed <&-
            echo platformer | sh "$0" new answered
            """, installed.resolve("transmute").toString());

        for (String game : new String[] {"empty", "unreadable", "closed"}) {
            Path spec = games.resolve(game + "/src/main/resources/gamespec.properties");
            assertTrue(output, Files.readString(spec).contains("title=" + game + "\n"));
        }
        // An answer given before the input ends still counts: of the templates, only platformer has this file.
        assertTrue(output, Files.exists(games.resolve("answered/src/main/java/com/example/answered/Platform.java")));
    }

    /** The bug: platformer and rpg games were 320x240, whatever width was typed and whatever size the CLI showed. */
    @Test
    public void newGameUsesTheScreenSizeTheCliShows() throws Exception {
        for (String template : CliConstants.AVAILABLE_TEMPLATES) {
            Path games = temp.newFolder(template).toPath();
            // An empty width presses Enter, as the empty lines do at the CLI's other questions. No game starts at 0.
            for (String width : new String[] {"", "0", "800"}) {
                String game = "game" + width;
                String shown = run(games, "sh", "-ec",
                    "printf '%s\\n' \"$2\" '' '' \"$3\" '' '' | \"$JAVA_HOME/bin/java\" -jar \"$0\" new \"$1\"",
                    CLI_JAR.toString(), game, template, width);

                String size = sizeAfter("Screen: ", shown);
                assertEquals(template, size, sizeAfter("Drawing at ", runReportingItsScreen(games.resolve(game))));
                if (width.equals("800")) {
                    assertEquals(template, "800x600", size);
                }
            }
        }
    }

    /** The bug: a new game kept its size when its manifest was edited, because Game.java held a size of its own. */
    @Test
    public void newGameTakesItsSizeFromItsManifest() throws Exception {
        Path games = temp.newFolder("games").toPath();
        for (String template : CliConstants.AVAILABLE_TEMPLATES) {
            run(games, JAVA_HOME + "/bin/java", "-jar", CLI_JAR.toString(), "new", template, "-t", template, "-y");
            Path manifest = games.resolve(template + "/src/main/resources/gamespec.properties");
            Files.writeString(manifest, Files.readString(manifest)
                .replaceFirst("(?m)^width=.*", "width=400")
                .replaceFirst("(?m)^height=.*", "height=200")
                .replaceFirst("(?m)^scale=.*", "scale=3"));

            String output = runReportingItsScreen(games.resolve(template));
            assertTrue(template + "\n" + output, output.contains("Drawing at 400x200, scaled by 3\n"));
        }
    }

    /**
     * The bug: with another background in its manifest, a platformer game kept the old one, and an rpg game drew the
     * new one but failed its own check, because each Game.java held a color of its own.
     */
    @Test
    public void newGameTakesItsBackgroundFromItsManifest() throws Exception {
        Path games = temp.newFolder("games").toPath();
        for (String template : CliConstants.AVAILABLE_TEMPLATES) {
            run(games, JAVA_HOME + "/bin/java", "-jar", CLI_JAR.toString(), "new", template, "-t", template, "-y");
            Path manifest = games.resolve(template + "/src/main/resources/gamespec.properties");
            Files.writeString(manifest, Files.readString(manifest)
                .replaceFirst("(?m)^clear\\.r=.*", "clear.r=150")
                .replaceFirst("(?m)^clear\\.g=.*", "clear.g=90")
                .replaceFirst("(?m)^clear\\.b=.*", "clear.b=200"));

            String output = runReportingItsScreen(games.resolve(template));
            assertTrue(template + "\n" + output, output.contains("Mostly colored 150,90,200\n"));
            assertTrue(template + "\n" + output, output.contains("headless ok"));
        }
    }

    /** The bug: an rpg game kept its blue player at tile 2,2 whatever its manifest said, and its own check passed. */
    @Test
    public void newRpgGameTakesItsPlayerFromItsManifest() throws Exception {
        Path games = temp.newFolder("games").toPath();
        run(games, JAVA_HOME + "/bin/java", "-jar", CLI_JAR.toString(), "new", "rpg", "-t", "rpg", "-y");
        Path manifest = games.resolve("rpg/src/main/resources/gamespec.properties");
        String unedited = Files.readString(manifest);

        // Tiles are 16 pixels. At 1,1 the camera rests in the level's corner. At 19,9 it has scrolled by 152,32.
        // One start puts the player, the other a wall, in the screen's top left, and the game's check must allow both.
        for (Map.Entry<String, String> player : Map.of("1,1", "16,16", "19,9", "152,112").entrySet()) {
            Files.writeString(manifest, unedited
                .replaceFirst("(?m)^spawn\\.player=.*", "spawn.player=" + player.getKey())
                .replaceFirst("(?m)^spawn\\.player\\.color=.*", "spawn.player.color=255,60,60"));

            String output = runReportingItsScreen(games.resolve("rpg"));
            assertTrue(output, output.contains("Colored 255,60,60 from " + player.getValue() + "\n"));
            assertTrue(output, output.contains("headless ok"));
        }
    }

    /** The bug: the CLI printed a Java stack trace under its plain message when the game's folder already existed. */
    @Test
    public void newGameInAFolderThatExistsEndsWithOneLine() throws Exception {
        Path games = folderWithNewGame();

        assertEquals("Error generating project: Directory 'my-game' already exists\n", failToMakeMyGame(games));
    }

    /** The same stack trace was all that said why a game could not be written: the message above it was only a path. */
    @Test
    public void newGameThatCannotBeWrittenSaysWhyInOneLine() throws Exception {
        Path games = temp.newFolder("games").toPath().toRealPath();
        assertTrue(games.toFile().setWritable(false));
        assumeFalse("root can write to any folder", Files.isWritable(games));

        assertEquals("Generating project 'my-game' with template 'basic'...\n"
            + "Error generating project: " + games.resolve("my-game") + ": Permission denied\n", failToMakeMyGame(games));
    }

    /** The bug: the README said to share a game with {@code ./gradlew fatJar}, a task that no new game has. */
    @Test
    public void readmeCommandsForBuildingANewGameWork() throws Exception {
        // Without --headless, the game would open a window and wait for a player to close it.
        String script = readmeCommands("## Building Generated Projects")
            .replace("./gradlew run", "./gradlew run --args=--headless")
            .replace("./gradlew", "./gradlew --no-daemon --console=plain '-Dmaven.repo.local="
                + temp.newFolder("empty-maven-local") + "'");
        run(folderWithNewGame(), "sh", "-ec", script);
    }

    /** The bug: the README sent authors of an rpg game to its Entity and TileMap classes, which no new game has. */
    @Test
    public void readmeNamesOnlyClassesAndFilesThatNewGamesHave() throws Exception {
        String readme = Files.readString(Path.of("README.md"));
        Path games = temp.newFolder("games").toPath();
        for (String template : CliConstants.AVAILABLE_TEMPLATES) {
            Matcher example = find("transmute new (\\S+) -t " + template + "\n(.*?)```", readme);
            String name = example.group(1);
            run(games, JAVA_HOME + "/bin/java", "-jar", CLI_JAR.toString(), "new", name, "-t", template, "-y");

            String about = find("\n### " + template + "\n(.*?)\n#", readme).group(1) + example.group(2);
            // Matches a path, or the name in "Player class", "Entity base class" and "Player and Platform classes".
            Matcher named = find("src/\\S+|[A-Z]\\w+(?=( base)? class| and \\w+ classes)", about);
            do {
                String file = named.group().startsWith("src/") ? named.group()
                    : "src/main/java/com/example/" + name.replace("-", "") + "/" + named.group() + ".java";
                assertTrue(template + " has no " + file, Files.exists(games.resolve(name).resolve(file)));
            } while (named.find());
        }
    }

    /** The bug: the README ran a JAR named after a version that the build does not use, so Java found no file. */
    @Test
    public void readmeCommandForRunningABuiltCliMakesANewGame() throws Exception {
        assumeFalse("a release build names its JAR after the release, unlike the build in the README",
            Boolean.getBoolean("transmute.cli.release"));

        // Holds only the JAR this build made: the real folder can also hold one from before the version changed.
        Path repository = temp.newFolder("repository").toPath();
        Path jar = repository.resolve(Path.of("../../..").toRealPath().relativize(CLI_JAR.toRealPath()));
        Files.createDirectories(jar.getParent());
        Files.copy(CLI_JAR, jar);

        // The empty lines press Enter at each of the CLI's questions.
        String script = readmeCommands("### For Contributors").lines()
            .filter(line -> line.startsWith("java "))
            .map(line -> "yes '' | \"$JAVA_HOME/bin/java\"" + line.substring("java".length()))
            .collect(Collectors.joining("\n"));
        run(repository, "sh", "-ec", script);

        assertTrue(script, Files.exists(repository.resolve("my-game/build.gradle")));
    }

    /**
     * Runs the game's own main method, with its own check, on the engine it carries. Only the harness is replaced: the
     * game's screen is out of reach from outside main, and the harness is the one engine class that main hands the
     * finished game to.
     */
    private String runReportingItsScreen(Path game) throws IOException, InterruptedException {
        Path harness = Files.writeString(temp.newFolder().toPath().resolve("GameHarness.java"), """
            package TransmuteCore.util.verify;

            import java.util.Arrays;
            import java.util.Map;
            import java.util.function.Function;
            import java.util.stream.Collectors;
            import java.util.stream.IntStream;

            public record GameHarness(TransmuteCore.core.TransmuteCore game) implements AutoCloseable {
                public static GameHarness of(java.util.function.Supplier<? extends TransmuteCore.core.TransmuteCore> game) {
                    var made = game.get();
                    made.initForHarness();
                    return new GameHarness(made);
                }
                public GameHarness step(int frames) {
                    for (int i = 0; i < frames; i++) {
                        game.stepFrame(1);
                    }
                    var screen = game.getPixelContext();
                    System.out.println("Drawing at " + screen.getWidth() + "x" + screen.getHeight()
                        + ", scaled by " + game.getConfig().getScale());
                    int[] pixels = screen.getPixels();
                    int width = screen.getWidth();
                    Arrays.stream(pixels).distinct().forEach(color -> {
                        int[] colored = IntStream.range(0, pixels.length).filter(i -> pixels[i] == color).toArray();
                        System.out.println("Colored " + rgb(color) + " from "
                            + Arrays.stream(colored).map(i -> i % width).min().getAsInt() + "," + colored[0] / width);
                    });
                    System.out.println("Mostly colored " + rgb(Arrays.stream(pixels).boxed()
                        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                        .entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey()));
                    return this;
                }
                private static String rgb(int color) {
                    return (color >> 16 & 255) + "," + (color >> 8 & 255) + "," + (color & 255);
                }
                public TransmuteCore.core.interfaces.services.IRenderer renderer() {
                    return game.getPixelContext();
                }
                public void close() {
                }
            }
            """);
        return run(game, "sh", "-ec", """
            engine=$(find libs -name '*.jar')
            "$JAVA_HOME/bin/javac" -d classes -cp "$engine" "$0" $(find src/main/java -name '*.java')
            main=$(cd classes && find com -name Game.class)
            "$JAVA_HOME/bin/java" -cp "classes:src/main/resources:$engine" "${main%.class}" --headless
            """, harness.toString());
    }

    private static String sizeAfter(String label, String output) {
        Matcher size = Pattern.compile(Pattern.quote(label) + "(\\d+x\\d+)").matcher(output);
        assertTrue(output, size.find());
        return size.group(1);
    }

    private static Matcher find(String pattern, String text) {
        Matcher found = Pattern.compile(pattern, Pattern.DOTALL).matcher(text);
        assertTrue("nothing matches " + pattern, found.find());
        return found;
    }

    private static String readmeCommands(String heading) throws IOException {
        Matcher commands = Pattern.compile(Pattern.quote(heading) + "\n.*?```bash\n(.*?)```", Pattern.DOTALL)
            .matcher(Files.readString(Path.of("README.md")));
        assertTrue("the README has no commands under " + heading, commands.find());
        return commands.group(1);
    }

    private Path folderWithNewGame() throws IOException, InterruptedException {
        Path games = temp.newFolder("games").toPath();
        run(games, JAVA_HOME + "/bin/java", "-jar", CLI_JAR.toString(), "new", "my-game", "-y");
        return games;
    }

    private String failToMakeMyGame(Path games) throws IOException, InterruptedException {
        return run(games, "sh", "-c", "\"$JAVA_HOME/bin/java\" -jar \"$0\" new my-game -y; [ $? -eq 1 ]",
            CLI_JAR.toString());
    }

    private String run(Path folder, String... command) throws IOException, InterruptedException {
        Path log = temp.newFile().toPath();
        ProcessBuilder builder = new ProcessBuilder(command)
            .directory(folder.toFile())
            .redirectErrorStream(true)
            .redirectOutput(log.toFile());
        Map<String, String> environment = builder.environment();
        environment.put("JAVA_HOME", JAVA_HOME);
        environment.put("PATH", folderWhereGradleFails() + File.pathSeparator + environment.get("PATH"));

        int exit = builder.start().waitFor();
        String output = Files.readString(log);
        assertEquals(String.join(" ", command) + "\n" + output, 0, exit);
        return output;
    }

    /** Stands in for a computer without Gradle on machines that have one, such as hosted CI runners. */
    private Path folderWhereGradleFails() throws IOException {
        Path folder = temp.newFolder().toPath();
        Path gradle = Files.writeString(folder.resolve("gradle"), "#!/bin/sh\necho 'gradle: not found'\nexit 127\n");
        assertTrue(gradle.toFile().setExecutable(true));
        return folder;
    }
}
