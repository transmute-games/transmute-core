package games.transmute.cli.templates;

import games.transmute.cli.ProjectConfig;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import static games.transmute.cli.templates.TemplateUtils.writeCommonFiles;
import static games.transmute.cli.templates.TemplateUtils.writeFile;

/**
 * RPG template aligned with {@code examples/java/rpg} (GameSpec World + Camera + triggers).
 */
public class RPGTemplate implements ProjectTemplate {
    
    @Override
    public void generate(Path projectPath, ProjectConfig config, Map<String, String> vars) throws IOException {
        String packagePath = config.getPackagePath();
        Path javaPath = projectPath.resolve("src/main/java").resolve(packagePath);
        
        // The level's 16 pixel tiles cover the screen, which would otherwise show empty space outside the walls.
        int cols = Math.max(40, (config.getScreenWidth() + 15) / 16);
        int rows = Math.max(20, (config.getScreenHeight() + 15) / 16);
        
        writeCommonFiles(projectPath, vars);
        writeFile(projectPath.resolve("src/main/resources/gamespec.properties"), """
            title=%s
            version=%s
            width=%s
            height=%s
            scale=%s
            clear.r=20
            clear.g=20
            clear.b=30
            font=fonts/font.png
            world.cols=%s
            world.rows=%s
            world.tile=16
            world.border=true
            world.solid=5,7;6,7;10,3
            spawn.player=2,2
            spawn.player.color=100,150,255
            trigger.coin=6,2
            trigger.coin.audio=pickup
            state.initial=play
            """.formatted(
                vars.get("GAME_TITLE"),
                vars.get("GAME_VERSION"),
                vars.get("SCREEN_WIDTH"),
                vars.get("SCREEN_HEIGHT"),
                vars.get("SCREEN_SCALE"),
                cols,
                rows
            ));
        writeFile(javaPath.resolve("Game.java"), generateGameClass(vars));
        writeFile(javaPath.resolve("Player.java"), generatePlayerClass(vars));
    }
    
    @Override
    public String getName() {
        return "rpg";
    }
    
    private String generateGameClass(Map<String, String> vars) {
        return """
            package %s;
            
            import TransmuteCore.assets.AssetPack;
            import TransmuteCore.core.GameConfig;
            import TransmuteCore.core.GameSpec;
            import TransmuteCore.core.Manager;
            import TransmuteCore.core.TransmuteCore;
            import TransmuteCore.core.interfaces.services.IRenderer;
            import TransmuteCore.graphics.Camera;
            import TransmuteCore.graphics.Color;
            import TransmuteCore.graphics.Context;
            import TransmuteCore.util.verify.FrameAssert;
            import TransmuteCore.util.verify.GameHarness;
            import TransmuteCore.world.World;
            
            public class Game extends TransmuteCore {
            
                private final GameSpec spec;
                private World world;
                private Player player;
                private Camera camera;
                private int collected;
            
                public Game(GameConfig config, GameSpec spec) {
                    super(config);
                    this.spec = spec;
                }
            
                @Override
                public void init() {
                    getManager().bootstrapDefaults();
                    AssetPack.create(getManager().getAssetManager())
                        .font(AssetPack.DEFAULT_FONT_RESOURCE)
                        .ensureDefaultFont();
            
                    world = spec.createWorld();
                    world.solidColor(Color.toPixelInt(60, 60, 80, 255));
            
                    // spawn.player makes an actor that no key moves, so a Player takes its place.
                    player = new Player(world.removeActor("player"));
                    world.add(player);
            
                    var coin = world.findTrigger("coin");
                    if (coin != null) {
                        coin.setOnEnter(a -> collected++);
                    }
            
                    camera = new Camera(getConfig().getWidth(), getConfig().getHeight());
                }
            
                @Override
                public void update(Manager manager, double delta) {
                    world.update(manager, delta);
                    camera.lookAt(player.getX() + player.getWidth() / 2f,
                        player.getY() + player.getHeight() / 2f);
                    camera.clampToWorld(world.pixelWidth(), world.pixelHeight());
                }
            
                @Override
                public void render(Manager manager, IRenderer renderer) {
                    world.render(manager, renderer, camera);
                    Context ctx = (Context) renderer;
                    ctx.renderText("WASD MOVE", 10, 10, Color.toPixelInt(255, 255, 255, 255));
                }
            
                public int getCollected() { return collected; }
            
                public static void main(String[] args) {
                    GameSpec spec = GameSpec.loadClasspath("gamespec.properties");
                    // Read before the window opens: a game that fails after that leaves it open and blank.
                    World.Actor spawn = spec.createWorld().findActor("player");
                    if (spawn == null) {
                        throw new IllegalStateException("gamespec.properties must define spawn.player");
                    }
                    boolean headless = args.length > 0 && "--headless".equals(args[0]);
                    GameConfig manifest = spec.toGameConfig();
                    GameConfig config = new GameConfig.Builder()
                        .title(manifest.getTitle())
                        .version(manifest.getVersion())
                        .size(manifest.getWidth(), manifest.getHeight())
                        .scale(manifest.getScale())
                        .headless(headless)
                        .showStartScreen(false)
                        .build();
                    if (headless) {
                        try (GameHarness harness = GameHarness.of(() -> new Game(config, spec))) {
                            harness.step(1);
                            Camera camera = ((Game) harness.game()).camera;
                            // Looks where the manifest puts the player, so a game that ignores spawn.player fails.
                            FrameAssert.assertPixel(
                                harness.renderer(),
                                camera.worldToScreenX(spawn.getX()) + spawn.getWidth() / 2,
                                camera.worldToScreenY(spawn.getY()) + spawn.getHeight() / 2,
                                Color.tint(spec.getClearColor(), spawn.getColor()));
                            System.out.println("headless ok");
                        }
                        return;
                    }
                    new Game(config, spec).start();
                }
            }
            """.formatted(vars.get("PACKAGE_NAME"));
    }
    
    private String generatePlayerClass(Map<String, String> vars) {
        return """
            package %s;
            
            import TransmuteCore.core.Manager;
            import TransmuteCore.world.World;
            import java.awt.event.KeyEvent;
            
            public class Player extends World.Actor {
                private final int moveSpeed = 2;
            
                public Player(World.Actor spawn) {
                    super(spawn.getX(), spawn.getY(), spawn.getWidth(), spawn.getHeight(), spawn.getColor());
                    named(spawn.getName());
                }
            
                @Override
                public void update(Manager manager, double delta) {
                    var input = manager.getInputHandler();
                    if (input == null) {
                        return;
                    }
                    int dx = 0, dy = 0;
                    if (input.isKeyHeld(KeyEvent.VK_A, KeyEvent.VK_LEFT)) dx -= moveSpeed;
                    if (input.isKeyHeld(KeyEvent.VK_D, KeyEvent.VK_RIGHT)) dx += moveSpeed;
                    if (input.isKeyHeld(KeyEvent.VK_W, KeyEvent.VK_UP)) dy -= moveSpeed;
                    if (input.isKeyHeld(KeyEvent.VK_S, KeyEvent.VK_DOWN)) dy += moveSpeed;
                    if (dx != 0) tryMove(dx, 0);
                    if (dy != 0) tryMove(0, dy);
                }
            }
            """.formatted(vars.get("PACKAGE_NAME"));
    }
}
