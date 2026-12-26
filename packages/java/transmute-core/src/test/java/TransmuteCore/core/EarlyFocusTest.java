package TransmuteCore.core;

import TransmuteCore.core.interfaces.services.IRenderer;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;

/**
 * Stated intent: a game that calls pause() and resume() from its focus hooks, as the example in
 * WindowEventCallbacks does, starts without an exception. The window opens inside the engine's constructor, so its
 * first focus events come before the game is ready. The engine's tests run without a display, so the game reports
 * those events itself, from its constructor.
 */
public class EarlyFocusTest
{
    @Test
    public void focusEventsFromTheConstructorReachTheGameInOrderAfterInit() throws Exception
    {
        assertEquals(List.of("init", "gained", "lost", "paused"), new AutoPausingGame(true).firstEvents(4));
    }

    /** Such a game never reaches onGameLoopStart(), but it runs, so it still has to pause. */
    @Test
    public void aGameThatGoesOnAfterAFailedInitStillPauses() throws Exception
    {
        assertEquals(List.of("init", "gained", "lost", "paused"), new AutoPausingGame(false).firstEvents(4));
    }

    private static final class AutoPausingGame extends TransmuteCore
    {
        private final BlockingQueue<String> events = new LinkedBlockingQueue<>();
        private final boolean initSucceeds;

        private AutoPausingGame(boolean initSucceeds)
        {
            super(new GameConfig.Builder().headless(true).showStartScreen(false).stopOnException(false).build());
            this.initSucceeds = initSucceeds;
        }

        private List<String> firstEvents(int count) throws InterruptedException
        {
            start();
            try
            {
                List<String> first = new ArrayList<>();
                for (int i = 0; i < count; i++)
                {
                    first.add(events.poll(10, TimeUnit.SECONDS));
                }
                return first;
            }
            finally
            {
                shutdown();
            }
        }

        @Override
        public void onEngineStart()
        {
            windowEvents.onWindowFocusGained();
            windowEvents.onWindowFocusLost();
        }

        @Override
        public void onWindowFocusGained()
        {
            events.add("gained");
            resume();
        }

        @Override
        public void onWindowFocusLost()
        {
            events.add("lost");
            pause();
        }

        @Override
        public void onPause()
        {
            events.add("paused");
        }

        @Override
        public void init()
        {
            events.add("init");
            if (!initSucceeds)
            {
                throw new IllegalStateException("init() fails on purpose");
            }
        }

        @Override
        public void update(Manager manager, double delta)
        {
        }

        @Override
        public void render(Manager manager, IRenderer renderer)
        {
        }
    }
}
