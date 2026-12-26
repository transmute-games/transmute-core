package games.example.platformer;

import TransmuteCore.assets.AssetPack;
import TransmuteCore.core.GameConfig;
import TransmuteCore.core.GameSpec;
import TransmuteCore.core.Manager;
import TransmuteCore.core.TransmuteCore;
import TransmuteCore.core.interfaces.services.IRenderer;
import TransmuteCore.graphics.Color;
import TransmuteCore.graphics.Context;
import TransmuteCore.util.verify.FrameAssert;
import TransmuteCore.util.verify.GameHarness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Verified platformer recipe: Collision + SimulatedInput playthrough.
 * Agents should copy this pattern for action games.
 */
public class PlatformerGame extends TransmuteCore
{
    public static final int GROUND_HEIGHT = 20;

    private final int clearColor;
    private Player player;
    private List<Platform> platforms;

    public PlatformerGame(GameConfig config, int clearColor)
    {
        super(config);
        this.clearColor = clearColor;
    }

    @Override
    public void init()
    {
        getManager().bootstrapDefaults();
        AssetPack.create(getManager().getAssetManager())
            .font(AssetPack.DEFAULT_FONT_RESOURCE)
            .ensureDefaultFont();

        int groundY = getConfig().getHeight() - GROUND_HEIGHT;
        player = new Player(10, groundY - 170);
        platforms = new ArrayList<>();
        platforms.add(new Platform(0, groundY, getConfig().getWidth(), GROUND_HEIGHT));
        platforms.add(new Platform(80, groundY - 40, 80, 20));
        platforms.add(new Platform(200, groundY - 80, 80, 20));
        platforms.add(new Platform(50, groundY - 120, 60, 20));
    }

    @Override
    public void update(Manager manager, double delta)
    {
        player.update(manager, platforms);
    }

    @Override
    public void render(Manager manager, IRenderer renderer)
    {
        Context ctx = (Context) renderer;
        ctx.renderFilledRectangle(0, 0, ctx.getWidth(), ctx.getHeight(), clearColor);
        for (Platform platform : platforms)
        {
            platform.render(ctx);
        }
        player.render(ctx);
        ctx.renderText("SPACE JUMP", 10, 10, Color.toPixelInt(255, 255, 255, 255));
    }

    public Player getPlayer()
    {
        return player;
    }

    public List<Platform> getPlatforms()
    {
        return Collections.unmodifiableList(platforms);
    }

    public static GameSpec loadSpec()
    {
        return GameSpec.loadClasspath("gamespec.properties");
    }

    public static GameConfig config(GameSpec spec, boolean headless)
    {
        GameConfig manifest = spec.toGameConfig();
        return new GameConfig.Builder()
            .title(manifest.getTitle())
            .version(manifest.getVersion())
            .size(manifest.getWidth(), manifest.getHeight())
            .scale(manifest.getScale())
            .headless(headless)
            .showStartScreen(false)
            .build();
    }

    public static void main(String[] args)
    {
        GameSpec spec = loadSpec();
        boolean headless = args.length > 0 && "--headless".equals(args[0]);
        GameConfig config = config(spec, headless);

        if (headless)
        {
            try (GameHarness harness = GameHarness.of(() -> new PlatformerGame(config, spec.getClearColor())))
            {
                harness.step(90);
                PlatformerGame game = (PlatformerGame) harness.game();
                FrameAssert.assertPixel(harness.renderer(), 0, 0, spec.getClearColor());
                System.out.println("platformer headless ok onGround="
                    + game.getPlayer().isOnGround()
                    + " y=" + game.getPlayer().getY()
                    + " hash=0x" + Integer.toHexString(FrameAssert.hash(harness.renderer())));
            }
            return;
        }

        new PlatformerGame(config, spec.getClearColor()).start();
    }
}
