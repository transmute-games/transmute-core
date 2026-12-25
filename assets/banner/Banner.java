import TransmuteCore.assets.AssetPack;
import TransmuteCore.assets.types.*;
import TransmuteCore.core.*;
import TransmuteCore.core.interfaces.services.*;
import TransmuteCore.graphics.*;
import TransmuteCore.graphics.sprites.*;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.state.*;
import TransmuteCore.util.verify.*;
import TransmuteCore.world.*;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/**
 * The banner is itself a game: it loads its sheet and font through AssetPack, runs in GameHarness,
 * and the engine draws every frame.
 */
class Banner extends TransmuteCore {
    static final String[]
            N =
                    {
                        "Sprites",
                        "Physics",
                        "Worlds",
                        "Screens",
                        "Sound",
                        "Playtests",
                        "Starters",
                        "Languages"
                    },
            S =
                    {
                        "Cut and animate sprite sheets",
                        "Run, jump and land",
                        "Load a whole map from a text file",
                        "Stack titles, games and pauses",
                        "Play a sound and check it played",
                        "A script plays it and checks it",
                        "Three templates to start from",
                        "One game file, five languages"
                    };
    static final int[] LEN = {110, 170, 232, 150, 150, 150, 180, 144};
    static final int W = 400, H = 222, SCALE = 4, EVERY = 5;
    int t;

    Banner() {
        super(
                new GameConfig.Builder()
                        .title("banner")
                        .version("1")
                        .size(W, H)
                        .scale(1)
                        .headless(true)
                        .showStartScreen(false)
                        .build());
    }

    int total() {
        int s = 0;
        for (int l : LEN) s += l;
        return s;
    }

    Scene[] sc;
    int cur = -1;
    Context v = new Context(288, 192);
    static final String[][] IC = {
        {
            "yyyyyyyyy",
            "y..y..y.y",
            "y.gy.gy.y",
            "y..y..y.y",
            "yyyyyyyyy",
            "y..y..y.y",
            "y.gy.gy.y",
            "y..y..y.y",
            "yyyyyyyyy"
        },
        {
            "...ww....",
            "..w..w...",
            ".w....w..",
            ".w....w..",
            "w......w.",
            "w......w.",
            ".......ww",
            ".......ww",
            "ggggggggg"
        },
        {
            "ggggbbbgg",
            "ggttgbbbg",
            "ggttggbbb",
            "ggggggggb",
            "lggygggll",
            "llgyyygll",
            "ggggygggg",
            "ggggyyyyy",
            "ggggggggg"
        },
        {
            "wwwwww...",
            "w....w...",
            "w.wwwwww.",
            "w.w....w.",
            "w.w.gggggg",
            "www.ggggg",
            "..w.ggggg",
            "..wwggggg",
            "....ggggg"
        },
        {
            "....w....",
            "...ww..y.",
            "wwwww.y.y",
            "wwwww...y",
            "wwwww...y",
            "wwwww.y.y",
            "...ww..y.",
            "....w....",
            "........."
        },
        {
            ".........",
            "........g",
            ".......gg",
            "g.....gg.",
            "gg...gg..",
            ".gg.gg...",
            "..ggg....",
            "...g.....",
            "........."
        },
        {
            "rrr.yyy..",
            "rrr.yyy..",
            "rrr.yyy..",
            ".........",
            "ggg...w..",
            "ggg...w..",
            "ggg.wwwww",
            "......w..",
            "......w.."
        },
        {
            "..wwwww..",
            ".w..w..w.",
            "w...w...w",
            "w...w...w",
            "wwwwwwwww",
            "w...w...w",
            "w...w...w",
            ".w..w..w.",
            "..wwwww.."
        }
    };

    public void init() {
        getManager().bootstrapDefaults();
        AssetPack.create(getManager().getAssetManager())
                .image("sheet", "images/sheet.png")
                .sound("coin", "audio/coin.wav")
                .font("fonts/font.png")
                .registerAndLoad()
                .ensureDefaultFont();
        Kit.kern();
        Art.at = SpriteAtlas.from(new Bitmap(Image.load(Banner.class, "images/sheet.png")), 16);
    }

    public void update(Manager m, double d) {
        step(m, t);
    }

    public void render(Manager m, IRenderer r) {
        Context c = (Context) r;
        c.setFont(Font.defaultFont);
        draw(c, t);
        t++;
    }

    SimulatedInput in() {
        return (SimulatedInput) getManager().getInputHandler();
    }

    void step(Manager m, int t) {
        if (sc == null)
            sc =
                    new Scene[] {
                        new Sprites(),
                        new Meadow(false),
                        new Village(),
                        new Screens(this),
                        new Meadow(true),
                        new Playtest(),
                        new Starters(),
                        new Languages()
                    };
        int k = 0, u = t;
        while (u >= LEN[k]) u -= LEN[k++];
        if (k != cur) {
            in().clear();
            sc[k].reset();
            cur = k;
        }
        sc[k].drive(in(), u);
        sc[k].update(m, u);
        lt = u;
    }

    int lt;

    void draw(Context c, int t) {
        c.renderFilledRectangle(0, 0, 400, 222, Kit.INK);
        Art.d(c, 11, 13, 8, 9);
        Kit.text(c, "Transmute", 29, 8, Kit.PAPER);
        Kit.text(c, "Core", 29, 18, Kit.LEAF);
        c.renderFilledRectangle(8, 31, 90, 1, Kit.EDGE);
        for (int i = 0; i < 8; i++) {
            int y = 39 + i * 20;
            boolean on = i == cur;
            if (on) {
                c.renderFilledRectangle(5, y - 1, 95, 17, 0xFF35503A);
                c.renderFilledRectangle(3, y, 2, 15, Kit.LEAF);
            }
            for (int j = 0; j < 9; j++)
                for (int x = 0; x < 9; x++) {
                    char q = IC[i][j].charAt(x);
                    if (q != '.') c.blitPixel(11 + x, y + 3 + j, SheetArt.P.get(q));
                }
            Kit.text(c, N[i], 27, y + 4, on ? 0xFFF2D77E : Kit.PAPER);
        }
        v.clear(0xFF000000);
        v.setFont(Font.defaultFont);
        sc[cur].render(v, lt);
        Kit.stamp(c, new Bitmap(v.getImage()), 105, 7);
        Kit.frame(c, 104, 6, 290, 194, Kit.LEAF);
        c.renderFilledRectangle(104, 206, 290, 1, 0xFF24352A);
        int w = 290 * lt / LEN[cur];
        c.renderFilledRectangle(104, 206, w, 1, Kit.EDGE);
        Kit.text(c, S[cur], 249 - Kit.tw(S[cur], 1) / 2, 211, Kit.PAPER);
    }

    /**
     * The banner's pixels are 4 times as large in the files. A starter's own pixels are 3 times as
     * large instead, so it fills 240 by 180 banner pixels and its 8 pixel lettering stays readable.
     */
    void write(int[] p, ByteBuffer out) {
        Bitmap s = ((Starters) sc[6]).showing;
        out.clear();
        for (int y = 0; y < H * SCALE; y++)
            for (int x = 0; x < W * SCALE; x++) {
                int q = p[y / SCALE * W + x / SCALE];
                if (cur == 6 && s != null) {
                    int gx = x - (105 + Starters.X) * SCALE, gy = y - (7 + Starters.Y) * SCALE;
                    if (gx >= 0 && gy >= 0 && gx < s.getWidth() * 3 && gy < s.getHeight() * 3)
                        q = s.getData()[gy / 3 * s.getWidth() + gx / 3];
                }
                out.putInt(q | 0xFF000000);
            }
    }

    /** Arguments: the folder holding lang/ and starters/, and where the raw BGRA frames go. */
    public static void main(String[] a) throws Exception {
        Path work = Path.of(a[0]);
        Languages.load(work.resolve("lang"));
        Starters.load(work.resolve("starters"));
        AudioPlayer.setMuted(false);
        Village.spec = GameSpec.loadClasspath("village.properties");
        Banner[] made = new Banner[1];
        try (GameHarness h = GameHarness.of(() -> made[0] = new Banner());
                OutputStream os = new FileOutputStream(a[1])) {
            Banner b = made[0];
            ByteBuffer out =
                    ByteBuffer.allocate(W * SCALE * H * SCALE * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0, n = Arrays.stream(LEN).sum(); i < n; i++) {
                h.step(1);
                if (i % EVERY == 0) {
                    b.write(((Context) h.renderer()).getPixels(), out);
                    os.write(out.array());
                }
            }
        }
        System.exit(0);
    }
}
