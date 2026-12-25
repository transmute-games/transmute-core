package games.transmute.cli;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The bug: a game made outside this repository called an installed {@code gradle} and asked for an engine that
 * no public repository serves, so the CLI's own next step, {@code ./gradlew run}, failed on a newcomer's computer.
 */
public class NewGameTest {

    private static final String JAVA_HOME = System.getProperty("java.home");

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void newGameRunsWithoutGradleOrThisRepository() throws Exception {
        Path games = temp.newFolder("games").toPath();
        run(games, JAVA_HOME + "/bin/java", "-jar", System.getProperty("transmute.cli.jar"), "new", "my-game", "-y");

        String output = run(games.resolve("my-game"), "./gradlew", "--no-daemon", "--console=plain",
            "-Dmaven.repo.local=" + temp.newFolder("empty-maven-local"), "run", "--args=--headless");

        assertTrue(output, output.contains("headless ok"));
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
