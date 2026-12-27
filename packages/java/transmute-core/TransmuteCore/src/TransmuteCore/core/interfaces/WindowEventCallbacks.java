package TransmuteCore.core.interfaces;

/**
 * Interface for window event callbacks.
 * <p>
 * Implement this interface to respond to window events like focus changes,
 * window closing, and resizing. All methods have default empty implementations.
 * <p>
 * Example usage:
 * <pre>{@code
 * public class MyGame extends TransmuteCore implements WindowEventCallbacks {
 *     &#64;Override
 *     public void onWindowFocusLost() {
 *         pause(); // Auto-pause when window loses focus
 *     }
 *     
 *     &#64;Override
 *     public void onWindowFocusGained() {
 *         resume(); // Auto-resume when window gains focus
 *     }
 *     
 *     &#64;Override
 *     public void onWindowClosing() {
 *         // Save game state before closing
 *         saveProgress();
 *     }
 * }
 * }</pre>
 */
public interface WindowEventCallbacks
{
    /**
     * Called when the game window loses focus.
     * This is a good place to auto-pause the game.
     * <p>
     * The window opens before the game is ready. If it loses focus before {@code init()} has finished, this is
     * called right after, so it can use everything {@code init()} sets up.
     * <p>
     * This is not called once the game quits, so a dialog that {@code onShutdown()} shows does not lead here.
     */
    default void onWindowFocusLost()
    {
        // Default: do nothing
    }
    
    /**
     * Called when the game window gains focus.
     * This is a good place to auto-resume the game.
     * <p>
     * The window opens before the game is ready. If it gains focus before {@code init()} has finished, this is
     * called right after, so it can use everything {@code init()} sets up.
     * <p>
     * This is not called once the game quits, for example when a dialog that {@code onShutdown()} shows is closed.
     */
    default void onWindowFocusGained()
    {
        // Default: do nothing
    }
    
    /**
     * Called when the user attempts to close the window.
     * This is called before the window actually closes, allowing you
     * to save game state or show a confirmation dialog.
     * <p>
     * This is not called if the user closes the window before {@code init()} and {@code onGameLoopStart()} have
     * finished, because the game may not have loaded its state yet. The window still closes.
     * <p>
     * If the game is quitting at that moment, the window stays open until {@code onShutdown()} has returned. This is
     * called after that, when the window may already be gone. It is not called if {@code onShutdown()} throws, or if a
     * failed {@code update()} or {@code render()} ends the game. Clicking the close button again meanwhile has no effect.
     * <p>
     * If another thread begins to quit the game while this runs, the window also stays open until {@code onShutdown()}
     * has returned. If this then calls {@code shutdown()} itself, that returns once {@code onShutdown()} has. Do not
     * call it in a synchronized method of the game then, or an {@code onShutdown()} that shows a dialog never returns.
     * <p>
     * To quit the game here, call {@code shutdown()} and not {@code System.exit()}. The latter waits on this thread for
     * the program's shutdown hooks. If one of them calls {@code shutdown()}, an {@code onShutdown()} that shows a dialog
     * never returns then.
     * <p>
     * If this throws, the engine logs why, closes the window and ends the program with exit code 1, also with
     * {@code stopOnException(false)}. A window that the game gave another close operation keeps to that instead.
     * <p>
     * Note: This does not prevent the window from closing. If you need
     * to prevent closing, handle it in your window close operation.
     */
    default void onWindowClosing()
    {
        // Default: do nothing
    }
    
    /**
     * Called when the window is resized.
     * Note: By default, TransmuteCore windows are not resizable.
     *
     * @param newWidth  New window width
     * @param newHeight New window height
     */
    default void onWindowResized(int newWidth, int newHeight)
    {
        // Default: do nothing
    }
}
