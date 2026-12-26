package TransmuteCore.core;

import TransmuteCore.core.interfaces.WindowEventCallbacks;
import TransmuteCore.util.Logger;

import java.awt.EventQueue;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Passes window events on to a game. Until the game is initialized, focus events wait and a closing window is not
 * passed on: the window opens inside the engine's constructor, before the game loop and the game's own fields exist.
 */
final class WindowEventRelay implements WindowEventCallbacks
{
    private final WindowEventCallbacks game;
    private final Consumer<Boolean> closing;
    private final CompletableFuture<Void> gameReady = new CompletableFuture<>();
    // Each focus event waits for the one before it. Events that all waited for gameReady would run newest first.
    private CompletableFuture<Void> lastFocusEvent = gameReady;
    private boolean isClosing; //Whether a closing window is inside closing
    private boolean closingFailed; //Whether the game's onWindowClosing() threw when it was last called

    /**
     * @param closing Runs each time the window closes, before Java ends the program for it. Takes whether the
     *                game's {@code onWindowClosing()} threw, for which the reason is logged by then
     */
    WindowEventRelay(WindowEventCallbacks game, Consumer<Boolean> closing)
    {
        this.game = game;
        this.closing = closing;
    }

    /**
     * Passes on the focus events that waited, in order, and from now on each one as it comes.
     */
    void gameReady()
    {
        gameReady.complete(null);
    }

    @Override
    public void onWindowFocusLost()
    {
        passOnWhenReady(game::onWindowFocusLost);
    }

    @Override
    public void onWindowFocusGained()
    {
        passOnWhenReady(game::onWindowFocusGained);
    }

    @Override
    public void onWindowClosing()
    {
        // Not held back like the focus events, because the program ends right after this one. A game may save its
        // progress in this hook, and until it is ready it may not have loaded any.
        // A second click comes here while the first still waits in closing. A game may not expect the hook twice.
        if (gameReady.isDone() && !isClosing)
        {
            closingFailed = !passOnClosing();
        }
        isClosing = true;
        closing.accept(closingFailed);
        isClosing = false;
    }

    /**
     * @return Whether the game's hook ended normally
     */
    private boolean passOnClosing()
    {
        try
        {
            game.onWindowClosing();
            return true;
        }
        catch (Throwable e)
        {
            // Passed on to Java's window code, it would skip the step there that closes the window.
            Logger.error("Exception in onWindowClosing(): " + e);
            GameLoop.reportUncaught(e);
            return false;
        }
    }

    @Override
    public void onWindowResized(int newWidth, int newHeight)
    {
        game.onWindowResized(newWidth, newHeight);
    }

    private void passOnWhenReady(Runnable hook)
    {
        // Queued, not called: the hook runs on the event dispatch thread even when the game thread completes
        // gameReady, and an exception in it reaches the terminal instead of ending the chain.
        lastFocusEvent = lastFocusEvent.thenRun(() -> EventQueue.invokeLater(hook));
    }
}
