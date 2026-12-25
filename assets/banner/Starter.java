import TransmuteCore.core.GameConfig;
import TransmuteCore.core.GameSpec;
import TransmuteCore.core.TransmuteCore;
import TransmuteCore.graphics.Context;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.util.verify.GameHarness;

import java.awt.event.KeyEvent;
import java.io.File;

import javax.imageio.ImageIO;

/** Records frames of one generated starter, compiled against that starter's own Game class. */
public class Starter {
    private static final int FRAMES = 40;

    /** Arguments: basic, platformer or rpg, then the folder for the frames. */
    public static void main(String[] args) throws Exception {
        String name = args[0];
        File out = new File(args[1]);
        out.mkdirs();
        // Each starter's own screen size, as its main method sets it.
        int width = name.equals("basic") ? 640 : 320;
        int height = name.equals("basic") ? 480 : 240;
        GameConfig config =
                new GameConfig.Builder()
                        .title(name)
                        .version("1")
                        .size(width, height)
                        .scale(1)
                        .headless(true)
                        .showStartScreen(false)
                        .build();
        GameSpec spec = GameSpec.loadClasspath("gamespec.properties");
        Class<?> game = Class.forName("com.example.mygame.Game");

        try (GameHarness harness = GameHarness.of(() -> create(game, name, config, spec))) {
            SimulatedInput in = (SimulatedInput) harness.game().getManager().getInputHandler();
            harness.step(1);
            for (int i = 0; i < FRAMES; i++) {
                if (name.equals("platformer")) {
                    if (i == 8) in.holdKey(KeyEvent.VK_RIGHT);
                    if (i == 14 || i == 28) {
                        in.releaseKey(KeyEvent.VK_SPACE);
                        in.pressKey(KeyEvent.VK_SPACE);
                    }
                }
                if (name.equals("rpg")) {
                    if (i == 0) in.holdKey(KeyEvent.VK_DOWN);
                    if (i == 16) {
                        in.clear();
                        in.holdKey(KeyEvent.VK_RIGHT);
                    }
                }
                harness.step(3);
                // The basic starter draws only in its top left corner; the rest is its clear color.
                ImageIO.write(
                        ((Context) harness.renderer()).getImage().getSubimage(0, 0, 320, 240),
                        "png",
                        new File(out, String.format("%03d.png", i)));
            }
        }
        System.exit(0);
    }

    private static TransmuteCore create(
            Class<?> game, String name, GameConfig config, GameSpec spec) {
        try {
            return (TransmuteCore)
                    switch (name) {
                        case "basic" ->
                                game.getConstructor(GameConfig.class, int.class)
                                        .newInstance(config, spec.getClearColor());
                        case "rpg" ->
                                game.getConstructor(GameConfig.class, GameSpec.class)
                                        .newInstance(config, spec);
                        default -> game.getConstructor(GameConfig.class).newInstance(config);
                    };
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
