package TransmuteCore.core;

import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;

/**
 * Stated intent: when a player closes a game's window before init() is done, onWindowClosing() is not called with
 * progress the game never loaded. Nor is onShutdown() when the game quits with shutdown() before then, as from a
 * shutdown hook on Ctrl+C. The game saves from both hooks, as the examples in WindowEventCallbacks and
 * LifecycleCallbacks do. The engine's tests run without a display, so they report the closing window themselves and
 * cannot see it close.
 */
public class EarlyCloseTest
{
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void closingAGameWhileItLoadsKeepsTheSavedProgress() throws Exception
    {
        Path save = saveWith("coins=120");
        SavingGame game = new SavingGame(save);
        game.start();
        try
        {
            game.loading.get(10, TimeUnit.SECONDS);
            game.windowEvents.onWindowClosing();
            assertEquals("coins=120", Files.readString(save));
        }
        finally
        {
            game.finishLoading.complete(null);
            game.shutdown();
        }
    }

    @Test
    public void quittingAGameWhileItLoadsKeepsTheSavedProgress() throws Exception
    {
        Path save = saveWith("coins=120");
        SavingGame game = new SavingGame(save);
        game.start();
        try
        {
            game.loading.get(10, TimeUnit.SECONDS);
            game.shutdown();
            assertEquals("coins=120", Files.readString(save));
        }
        finally
        {
            game.finishLoading.complete(null);
        }
    }

    @Test
    public void closingAGameWhilePlayingSavesItsProgress() throws Exception
    {
        Path save = saveWith("coins=120");
        SavingGame game = new SavingGame(save);
        game.finishLoading.complete(null);
        game.start();
        try
        {
            game.fiveCoinsFound.get(10, TimeUnit.SECONDS);
            game.windowEvents.onWindowClosing();
            assertEquals("coins=125", Files.readString(save));
        }
        finally
        {
            game.shutdown();
        }
    }

    private Path saveWith(String progress) throws IOException
    {
        return Files.writeString(temp.newFile("save.txt").toPath(), progress);
    }

    private static final class SavingGame extends TransmuteCore
    {
        private final CompletableFuture<Void> loading = new CompletableFuture<>();
        private final CompletableFuture<Void> finishLoading = new CompletableFuture<>();
        private final CompletableFuture<Void> fiveCoinsFound = new CompletableFuture<>();
        private final Path save;
        private volatile int coins;

        private SavingGame(Path save)
        {
            // Goes on after exceptions: a failed init() would end the program that runs the tests.
            super(new GameConfig.Builder().headless(true).showStartScreen(false).stopOnException(false).build());
            this.save = save;
        }

        @Override
        public void init()
        {
            loading.complete(null);
            finishLoading.join();
            try
            {
                coins = Integer.parseInt(Files.readString(save).split("=")[1]);
            }
            catch (IOException e)
            {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void update(Manager manager, double delta)
        {
            if (!fiveCoinsFound.isDone())
            {
                coins += 5;
                fiveCoinsFound.complete(null);
            }
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
        }

        @Override
        public void onWindowClosing()
        {
            saveProgress();
        }

        @Override
        public void onShutdown()
        {
            saveProgress();
        }

        private void saveProgress()
        {
            try
            {
                Files.writeString(save, "coins=" + coins);
            }
            catch (IOException e)
            {
                throw new UncheckedIOException(e);
            }
        }
    }
}
