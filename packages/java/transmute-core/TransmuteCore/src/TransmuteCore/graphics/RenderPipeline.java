package TransmuteCore.graphics;

import TransmuteCore.core.interfaces.Cortex;
import TransmuteCore.core.interfaces.services.IGameWindow;
import TransmuteCore.core.interfaces.services.IRenderer;
import TransmuteCore.core.Manager;

import java.awt.*;
import java.awt.image.BufferStrategy;
import java.awt.image.VolatileImage;

/**
 * Handles the rendering pipeline with hardware acceleration.
 * Uses VolatileImage for hardware-accelerated rendering and manages buffer strategies.
 */
public class RenderPipeline
{
    private final Cortex cortex;
    private final IRenderer renderer;
    private final IGameWindow gameWindow;
    private final ManagerProvider managerProvider;
    private final int numBuffers;
    private final int scaledWidth;
    private final int scaledHeight;
    
    /**
     * Functional interface for lazy Manager access.
     */
    @FunctionalInterface
    public interface ManagerProvider {
        Manager getManager();
    }
    
    private VolatileImage nativeImage;
    
    /**
     * Creates a new render pipeline.
     *
     * @param cortex            The game's cortex implementation
     * @param renderer          The renderer (Context)
     * @param gameWindow        The game window
     * @param managerProvider   Provider for lazy Manager access (for backward compatibility)
     * @param numBuffers        Number of buffers for buffer strategy
     * @param width             Unscaled width
     * @param height            Unscaled height
     * @param scale             Scale factor
     */
    public RenderPipeline(Cortex cortex, IRenderer renderer, IGameWindow gameWindow, 
                         ManagerProvider managerProvider, int numBuffers, int width, int height, int scale)
    {
        this.cortex = cortex;
        this.renderer = renderer;
        this.gameWindow = gameWindow;
        this.managerProvider = managerProvider;
        this.numBuffers = numBuffers;
        this.scaledWidth = width * scale;
        this.scaledHeight = height * scale;
    }
    
    /**
     * Executes the render pipeline: clears context, renders game, composites to window.
     */
    public void render()
    {
        int ctxWidth = renderer.getWidth();
        int ctxHeight = renderer.getHeight();
        
        // Create or recreate volatile image if needed
        if (nativeImage == null || nativeImage.contentsLost())
        {
            nativeImage = createNativeImage(ctxWidth, ctxHeight);
        }
        
        BufferStrategy bs = gameWindow.getBufferStrategy();
        if (bs == null)
        {
            gameWindow.getCanvas().createBufferStrategy(numBuffers);
            gameWindow.getCanvas().requestFocus();
            return;
        }
        
        Graphics g = bs.getDrawGraphics();
        
        // Clear and render to context
        renderer.clear();
        cortex.render(managerProvider.getManager(), renderer);
        
        // The game may quit in render(), which cleans up this pipeline and closes the window.
        if (nativeImage == null)
        {
            g.dispose();
            return;
        }

        // Replaces the last frame instead of blending over it: a game may clear its screen with a see-through color.
        Graphics2D volatileGraphics = nativeImage.createGraphics();
        volatileGraphics.setComposite(AlphaComposite.Src);
        volatileGraphics.drawImage(renderer.getImage(), 0, 0, null);
        volatileGraphics.dispose();
        
        // Scale and draw to the actual canvas (may differ slightly from config after insets).
        int outW = gameWindow.getCanvas().getWidth();
        int outH = gameWindow.getCanvas().getHeight();
        if (outW <= 0 || outH <= 0) {
            outW = scaledWidth;
            outH = scaledHeight;
        }
        g.setColor(java.awt.Color.BLACK);
        g.fillRect(0, 0, outW, outH);
        g.drawImage(nativeImage, 0, 0, outW, outH, null);
        g.dispose();
        bs.show();
    }
    
    // Not private: the tests have no screen to ask for an image, so they supply one in memory.
    VolatileImage createNativeImage(int width, int height)
    {
        return GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration()
                .createCompatibleVolatileImage(width, height, VolatileImage.TRANSLUCENT);
    }

    /**
     * Cleans up resources used by the render pipeline.
     */
    public void cleanUp()
    {
        if (nativeImage != null)
        {
            nativeImage.flush();
            nativeImage = null;
        }
    }
}
