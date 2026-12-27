package TransmuteCore.core;

import TransmuteCore.core.interfaces.services.IGameWindow;
import TransmuteCore.core.interfaces.WindowEventCallbacks;

import java.awt.BorderLayout;
import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Graphics;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.awt.image.BufferStrategy;
import java.util.function.Consumer;

import javax.swing.JFrame;

/**
 * {@code GameWindow} is a window handling class.
 * <br>
 * This class should be used for handling the creation of a window.
 */
public class GameWindow implements IGameWindow
{
    private JFrame frame; //The game window object
    private Canvas canvas; //The canvas element holds all the items in the window
    private BufferStrategy bs; //Controls the amount of times the game is updated
    private Graphics g; //The graphics object
    private String windowTitle; //The title of the game window
    private int windowWidth; //The width of the game window
    private int windowHeight; //The height of the game window
    private int windowScale; //The scale of the game window
    private WindowEventCallbacks windowEventCallbacks; //Optional window event callbacks
    private Consumer<Runnable> closingGate = Runnable::run; //Runs the handling of a click on the close button, maybe later
    private boolean isClosing; //Whether a click on the close button waits or is still being handled

    /**
     * Creates the game window object with given
     * title, width, height, and scale.
     *
     * @param windowTitle  The title of the window.
     * @param windowWidth  The width of the window.
     * @param windowHeight The height of the window.
     * @param windowScale  The scale of the window.
     */
    public GameWindow(String windowTitle, int windowWidth, int windowHeight, int windowScale)
    {
        this.windowTitle = windowTitle;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
        this.windowScale = windowScale;
    }

    /**
     * Sets the window event callbacks.
     *
     * @param callbacks The callback handler for window events
     */
    public void setWindowEventCallbacks(WindowEventCallbacks callbacks)
    {
        this.windowEventCallbacks = callbacks;
    }

    /**
     * @param gate Takes what a click on the close button does, and runs it on the event dispatch thread at once or later
     */
    void setClosingGate(Consumer<Runnable> gate)
    {
        closingGate = gate;
    }
    
    /**
     * Method used to create a window using the internal window properties.
     *
     * @param config The game configuration (used for buffer strategy setup).
     */
    public void createWindow(GameConfig config)
    {
        if (config == null) {
            throw new IllegalArgumentException("GameConfig cannot be null");
        }
        frame = new JFrame(windowTitle)
        {
            @Override
            protected void processWindowEvent(WindowEvent event)
            {
                if (event.getID() == WindowEvent.WINDOW_CLOSING)
                {
                    handleClosing(() -> super.processWindowEvent(event));
                    return;
                }
                super.processWindowEvent(event);
            }
        };
        Dimension wDimension = new Dimension(windowWidth * windowScale, windowHeight * windowScale);
        // Size the canvas (content), not the frame — otherwise macOS title-bar insets
        // shrink the drawable area and clip the bottom of the framebuffer.
        canvas = new Canvas();
        canvas.setMinimumSize(wDimension);
        canvas.setMaximumSize(wDimension);
        canvas.setPreferredSize(wDimension);
        frame.setFocusable(true);
        frame.setResizable(false);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.add(canvas, BorderLayout.CENTER);
        frame.pack();
        // Re-assert content size after pack — some LAFs shrink the canvas for insets.
        canvas.setSize(wDimension);
        canvas.setPreferredSize(wDimension);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        // Add window event listeners
        if (windowEventCallbacks != null)
        {
            frame.addWindowFocusListener(new WindowFocusListener()
            {
                @Override
                public void windowGainedFocus(WindowEvent e)
                {
                    windowEventCallbacks.onWindowFocusGained();
                }
                
                @Override
                public void windowLostFocus(WindowEvent e)
                {
                    windowEventCallbacks.onWindowFocusLost();
                }
            });
            
            frame.addWindowListener(new WindowAdapter()
            {
                @Override
                public void windowClosing(WindowEvent e)
                {
                    windowEventCallbacks.onWindowClosing();
                }
            });
        }
        
        canvas.createBufferStrategy(config.getBufferCount());
        bs = canvas.getBufferStrategy();
        canvas.requestFocus();
        g = bs.getDrawGraphics();
    }

    @Override
    public void cleanUp()
    {
        if (EventQueue.isDispatchThread())
        {
            close();
        }
        else
        {
            // Not waited for, as frame.dispose() would do on this thread. The window's thread may itself be waiting for
            // this one: in System.exit() for a shutdown hook that quits the game, or for the lock of a game that quits.
            EventQueue.invokeLater(this::close);
        }
    }

    // Not private: the tests have no screen to open a window on, so their stand-in closes itself here.
    void close()
    {
        g.dispose();
        bs.dispose();
        frame.dispose();
    }

    /**
     * Ignores a click on the close button that comes while an earlier one waits for a save and lets events through.
     * Java ends the program after each click, so the later one would cut off what the game does after that wait. A
     * game may not expect {@code onWindowClosing()} twice either.
     *
     * @param javasHandling What Java does for a click: it calls the window's listeners, then ends the program
     */
    void handleClosing(Runnable javasHandling)
    {
        if (isClosing) return;
        isClosing = true;
        closingGate.accept(() ->
        {
            try
            {
                javasHandling.run();
            }
            finally
            {
                isClosing = false;
            }
        });
    }

    /**
     * @return Whether Java ends the program when the player closes this window
     */
    boolean endsProgram()
    {
        return frame.getDefaultCloseOperation() == JFrame.EXIT_ON_CLOSE;
    }

    /**
     * @return The game title.
     */
    @Override
    public String getTitle()
    {
        return windowTitle;
    }

    /**
     * @return The game window's width.
     */
    @Override
    public int getWidth()
    {
        return windowWidth;
    }

    /**
     * @return The game window's height.
     */
    @Override
    public int getHeight()
    {
        return windowHeight;
    }

    /**
     * @return The game window's scaled width.
     */
    public int getScaledWidth()
    {
        return windowWidth * windowScale;
    }

    /**
     * @return The game window's scaled height.
     */
    public int getScaledHeight()
    {
        return windowHeight * windowScale;
    }

    /**
     * @return The game window's scale.
     */
    @Override
    public int getScale()
    {
        return windowScale;
    }

    /**
     * @return The game window's graphic's object.
     */
    public Graphics getGraphics()
    {
        return g;
    }

    /**
     * @return The game window's buffer strategy.
     */
    @Override
    public BufferStrategy getBufferStrategy()
    {
        return bs;
    }

    /**
     * @return The frame object.
     */
    public JFrame getFrame()
    {
        return frame;
    }

    /**
     * @return The canvas object.
     */
    @Override
    public Canvas getCanvas()
    {
        return canvas;
    }
}