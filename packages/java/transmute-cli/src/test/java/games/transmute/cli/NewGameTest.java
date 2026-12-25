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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NewGameTest {

    private static final String JAVA_HOME = System.getProperty("java.home");
    private static final Pattern README_COMMANDS =
        Pattern.compile("## Building Generated Projects\n.*?```bash\n(.*?)```", Pattern.DOTALL);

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

    /** The bug: the README said to share a game with {@code ./gradlew fatJar}, a task that no new game has. */
    @Test
    public void readmeCommandsForBuildingANewGameWork() throws Exception {
        Matcher commands = README_COMMANDS.matcher(Files.readString(Path.of("README.md")));
        assertTrue("the README has no commands for building a new game", commands.find());

        // Without --headless, the game would open a window and wait for a player to close it.
        String script = commands.group(1)
            .replace("./gradlew run", "./gradlew run --args=--headless")
            .replace("./gradlew", "./gradlew --no-daemon --console=plain '-Dmaven.repo.local="
                + temp.newFolder("empty-maven-local") + "'");
        run(folderWithNewGame(), "sh", "-ec", script);
    }

    private Path folderWithNewGame() throws IOException, InterruptedException {
        Path games = temp.newFolder("games").toPath();
        run(games, JAVA_HOME + "/bin/java", "-jar", System.getProperty("transmute.cli.jar"), "new", "my-game", "-y");
        return games;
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
