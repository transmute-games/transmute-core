import TransmuteCore.core.*;
import TransmuteCore.core.interfaces.services.*;
import TransmuteCore.graphics.*;
import TransmuteCore.graphics.sprites.*;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.state.*;
import TransmuteCore.util.verify.*;
import TransmuteCore.world.*;

import java.awt.event.KeyEvent;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

import javax.imageio.ImageIO;

interface Scene {
    void reset();

    void drive(SimulatedInput in, int t);

    void update(Manager m, int t);

    void render(Context c, int t);
}

/** 1: the sheet, and what comes off it. */
class Sprites implements Scene {
    public void reset() {}

    public void drive(SimulatedInput in, int t) {}

    public void update(Manager m, int t) {}

    public void render(Context c, int t) {
        c.renderFilledRectangle(0, 0, 288, 192, 0xFF1B2A20);
        for (int y = 0; y < 192; y += 16)
            for (int x = (y / 16 & 1) * 16; x < 288; x += 32)
                c.renderFilledRectangle(x, y, 16, 16, 0xFF1F3025);
        int f = 1 + (t / 10) % 4;
        int[][] k = {{1, 0}, {2, 0}, {3, 0}, {4, 0}, {6, 0}, {7, 0}, {8, 0}, {12, 0}};
        for (int i = 0; i < 8; i++) {
            int x = 12 + i * 33;
            boolean on = i < 4 ? i + 1 == f : i < 7 ? i - 4 == (t / 10) % 3 : true;
            Kit.panel(c, x, 10, 33, 36, on ? 0xFF35503A : 0xFF243529, on ? Kit.LEAF : Kit.EDGE);
            Art.at(c, k[i][0], k[i][1], x + 1, 12, 2f);
        }
        Art.at(c, f, 0, 14, 66, 7f);
        Art.at(c, 6 + (t / 10) % 4, 0, 130, 56, 4f);
        Art.at(c, 12 + (t / 20) % 2, 0, 206, 46, 4f);
        Art.big(c, 8, 2, 2, 2, 140, 138);
        Art.big(c, 8, 4, 2, 2, 178, 138);
        Art.big(c, 8, 6, 2, 2, 216, 138);
        Art.big(c, 8, 8, 2, 2, 252, 138);
    }
}

/** 2 and 5: a small meadow with ledges. */
class Meadow implements Scene {
    final boolean sound;
    Ground g;
    Hero h;
    List<Coin> coins;
    final Deque<int[]> trail = new ArrayDeque<>();
    AudioProbe probe;

    Meadow(boolean s) {
        sound = s;
    }

    public void reset() {
        int L = sound ? 112 : 160;
        g =
                new Ground(
                        192,
                        sound
                                ? new int[] {
                                    112, 112, 112, 96, 96, 112, 112, 112, 112, 96, 96, 96, 112, 112,
                                    112, 112, 112, 112
                                }
                                : new int[] {
                                    160, 160, 160, 144, 128, 128, -1, -1, 112, 112, 112, -1, 128,
                                    144, 160, 160, 160, 160
                                },
                        new int[18]);
        h = new Hero(sound ? 6 : 10, L - 40, sound ? 1.9f : 1.5f);
        trail.clear();
        coins = new ArrayList<>();
        int[][] q =
                sound
                        ? new int[][] {
                            {24, 94}, {58, 76}, {106, 94}, {130, 94}, {160, 76}, {180, 76},
                            {216, 94}, {244, 94}
                        }
                        : new int[][] {{64, 96}, {136, 80}, {152, 80}, {192, 80}};
        for (int[] p : q) coins.add(new Coin(p[0], p[1]));
        if (sound) {
            if (probe != null) probe.close();
            probe = AudioProbe.install();
        }
    }

    public void drive(SimulatedInput in, int t) {
        if (t == 0) {
            in.clear();
            in.holdKey(KeyEvent.VK_RIGHT);
        }
        if (h.needJump(g.solids, 1)) Art.tap(in, KeyEvent.VK_SPACE);
        if (h.b.getX() > 268) in.releaseKey(KeyEvent.VK_RIGHT);
    }

    public void update(Manager m, int t) {
        h.update(m, g.solids);
        for (Coin k : coins) k.hit(h.b.getX(), h.b.getY(), t);
        trail.add(
                new int[] {
                    Math.round(h.b.getX()) + 5, Math.round(h.b.getY()) + 8, h.b.isOnGround() ? 0 : 1
                });
    }

    public void render(Context c, int t) {
        Kit.sky(c, 0, 288, 0, sound ? 130 : 175, 12, 0xFF16251C, 0xFF3B5A41, 0xFF6E8E5E);
        for (int i = 0; i < 18; i++) {
            int x = (i * 71) % 288, y = 8 + (i * 37) % 60;
            c.renderFilledRectangle(x, y, 1, 1, 0xFFA9BFA0);
        }
        c.renderFilledCircle(238, 28, 12, 0xFFD7DDAE);
        c.renderFilledCircle(234, 25, 2, 0xFFBFC695);
        c.renderFilledCircle(242, 32, 3, 0xFFBFC695);
        int b = sound ? 112 : 160;
        for (int x = 0; x < 288; x++) {
            int y = (int) (b - 26 - 14 * Math.sin(x / 37.0) - 7 * Math.sin(x / 13.0 + 1));
            c.renderFilledRectangle(x, y, 1, 192 - y, 0xFF30493A);
        }
        g.draw(c);
        Art.big(c, 8, 2, 2, 2, sound ? 98 : 224, b - 32);
        Art.d(c, 3, 2, sound ? 208 : 16, b - 16);
        Art.d(c, 4, 2, sound ? 256 : 32, b - 16);
        if (!sound) {
            int i = 0;
            for (int[] p : trail) {
                if (p[2] == 1 && i % 5 == 0)
                    c.renderFilledRectangle(p[0] - 1, p[1] - 1, 2, 2, 0xFFF3EFD0);
                i++;
            }
            for (int[] w : new int[][] {{96, 2}, {176, 1}})
                for (int x = 0; x < w[1] * 16; x++) {
                    int y = 182 + (int) (1.4 * Math.sin((x + t * .6) / 3));
                    c.renderFilledRectangle(w[0] + x, y, 1, 192 - y, 0xFF4C7F9F);
                    c.blitPixel(w[0] + x, y, 0xFF8CC3DD);
                }
        }
        for (Coin k : coins) k.draw(c, t);
        h.draw(c, t);
        if (sound) {
            c.renderFilledRectangle(0, 136, 288, 56, 0xFF0F1A13);
            c.renderFilledRectangle(0, 136, 288, 1, Kit.EDGE);
            int last = -99;
            List<AudioProbe.Event> ev = probe.events();
            for (Coin k : coins) last = Math.max(last, k.got);
            for (int i = 0; i < 46; i++) {
                double a = Math.max(0, 1 - (t - last) / 26.0);
                int v =
                        (int)
                                (1
                                        + a
                                                * 17
                                                * Math.abs(
                                                        Math.sin(i * .9 + t * .35)
                                                                * Math.cos(i * .33)));
                c.renderFilledRectangle(
                        10 + i * 3, 164 - v, 2, 2 * v, a > .05 ? Kit.GOLD : Kit.EDGE);
            }
            Kit.text(c, "Heard by the test:", 160, 143, Kit.DIM);
            int n = ev.size();
            for (int i = 0; i < Math.min(3, n); i++) {
                var e = ev.get(n - 1 - i);
                Kit.text(
                        c,
                        e.getKind() + "  " + e.getName(),
                        160,
                        155 + i * 11,
                        i == 0 ? Kit.GOLD : Kit.DIM);
            }
            Kit.text(c, "" + n, 262, 155, Kit.LEAF, 2);
        }
    }
}

/** 3: a tile world from a GameSpec file, with the camera following the hero. */
class Village implements Scene {
    World w;
    Camera cam;
    World.Actor hero;
    int dir, coins;
    final int[][] coinAt = {{17, 7}, {17, 10}, {20, 15}, {24, 15}};
    boolean[] got;
    int gt;
    static GameSpec spec;
    int[][] route = {{1, 0, 64}, {0, 1, 88}, {1, 0, 80}};
    boolean mv;

    public void reset() {
        w = spec.createWorld();
        cam = new Camera(288, 192);
        hero = w.findActor("hero");
        got = new boolean[4];
        dir = 4;
        for (int i = 0; i < 4; i++) {
            final int k = i;
            w.addTrigger(
                    new Trigger(
                            coinAt[i][0] * 16,
                            coinAt[i][1] * 16,
                            16,
                            16,
                            a -> {
                                if (!got[k]) {
                                    got[k] = true;
                                    coins++;
                                }
                            }));
        }
    }

    public void drive(SimulatedInput in, int t) {
        in.clear();
        int k = t;
        for (int[] r : route) {
            if (k < r[2]) {
                in.holdKey(
                        r[0] > 0
                                ? KeyEvent.VK_RIGHT
                                : r[1] > 0 ? KeyEvent.VK_DOWN : KeyEvent.VK_UP);
                return;
            }
            k -= r[2];
        }
    }

    public void update(Manager m, int t) {
        var in = m.getInputHandler();
        int dx = in.isKeyHeld(KeyEvent.VK_RIGHT) ? 2 : 0,
                dy = in.isKeyHeld(KeyEvent.VK_DOWN) ? 2 : in.isKeyHeld(KeyEvent.VK_UP) ? -2 : 0;
        mv = dx != 0 || dy != 0;
        if (dx != 0) {
            hero.tryMove(dx, 0);
            dir = 4;
        }
        if (dy != 0) {
            hero.tryMove(0, dy);
            dir = dy > 0 ? 0 : 2;
        }
        w.update(m, 1);
        cam.lookAt(hero.getX() + 8, hero.getY() + 8);
        cam.clampToWorld(w.pixelWidth(), w.pixelHeight());
    }

    static boolean path(int x, int y) {
        return (y == 4 && x >= 4 && x <= 17)
                || (x == 17 && y >= 4 && y <= 15)
                || (x == 16 && y >= 4 && y <= 15)
                || (y == 15 && x >= 16 && x <= 27)
                || (y == 16 && x >= 16 && x <= 27)
                || (y == 5 && x >= 4 && x <= 17)
                || (x == 27 && y >= 9 && y <= 16)
                || (x == 26 && y >= 9 && y <= 16);
    }

    static boolean water(int x, int y) {
        int a = x - 9, b = y - 13;
        return a * a + b * b * 2 < 22;
    }

    void tile(Context c, int x, int y, int sx, int sy, int t) {
        if (water(x, y)) Art.d(c, 3 + ((t / 16 + x + y) & 1), 10, sx, sy);
        else if (path(x, y)) Art.d(c, 2, 10, sx, sy);
        else {
            Art.d(
                    c,
                    (x * 31 + y * 17) % 5 == 0 ? 1 : (x * 13 + y * 29) % 11 == 0 ? 7 : 0,
                    10,
                    sx,
                    sy);
            if (w.isSolid(x, y) && !house(x, y)) Art.d(c, 6, 10, sx, sy);
        }
    }

    static boolean house(int x, int y) {
        return (x >= 6 && x <= 8 && y >= 1 && y <= 3)
                || (x >= 21 && x <= 23 && y >= 11 && y <= 13)
                || (x >= 12 && x <= 14 && y >= 1 && y <= 3);
    }

    public void render(Context c, int t) {
        Context v = new Context(320, 224);
        int ox = (int) cam.getX(), oy = (int) cam.getY();
        for (int y = oy / 16; y <= oy / 16 + 12 && y < w.getRows(); y++)
            for (int x = ox / 16; x <= ox / 16 + 18 && x < w.getCols(); x++)
                tile(v, x, y, x * 16 - ox + 16, y * 16 - oy + 16, t);
        for (int[] h : new int[][] {{6, 1}, {12, 1}, {21, 11}}) {
            int hx = h[0] * 16 - ox + 16, hy = h[1] * 16 - oy + 16;
            Art.big(v, 11, 10, 3, 3, hx, hy);
        }
        for (int i = 0; i < 4; i++)
            if (!got[i])
                Art.d(
                        v,
                        6 + (t / 7) % 4,
                        0,
                        coinAt[i][0] * 16 - ox + 16,
                        coinAt[i][1] * 16 - oy + 16);
        int kx = 27 * 16 - ox + 8, ky = 8 * 16 - oy + 16;
        Art.d(v, 8, 10, kx, ky);
        Art.d(v, dir + (mv ? (t / 7) % 2 : 0), 1, hero.getX() - ox + 16, hero.getY() - oy + 13);
        Kit.stamp(c, new Bitmap(v.getImage()).getRegionAsBitmap(16, 16, 304, 208), 0, 0);
        int mx = 202, my = 138;
        Kit.panel(
                c, mx - 3, my - 3, w.getCols() * 2 + 6, w.getRows() * 2 + 6, 0xFF1B2A20, Kit.PAPER);
        for (int y = 0; y < w.getRows(); y++)
            for (int x = 0; x < w.getCols(); x++)
                c.renderFilledRectangle(
                        mx + x * 2,
                        my + y * 2,
                        2,
                        2,
                        water(x, y)
                                ? 0xFF5B9BC0
                                : house(x, y)
                                        ? 0xFFB9574A
                                        : path(x, y)
                                                ? 0xFFD8BE8A
                                                : w.isSolid(x, y) ? 0xFF3F6B40 : 0xFF6F9A58);
        Kit.frame(c, mx + ox / 8, my + oy / 8, 36, 24, Kit.PAPER);
        c.renderFilledRectangle(mx + hero.getX() / 8, my + hero.getY() / 8, 3, 3, 0xFFD9705C);
    }
}

/** 4: title, game and pause on the engine's state stack. */
class Screens implements Scene {
    StateManager sm;
    Meadow play = new Meadow(false);
    int now;
    final TransmuteCore owner;
    SimulatedInput in;

    Screens(TransmuteCore o) {
        owner = o;
    }

    abstract class S extends State {
        S(String n) {
            super(n, sm);
        }

        public void init() {}

        public void update(Manager m, double d) {}
    }

    public void reset() {
        play.reset();
        sm = new StateManager(owner);
        sm.push(
                new S("title") {
                    public void update(Manager m, double d) {
                        if (m.getInputHandler().isKeyPressed(KeyEvent.VK_ENTER))
                            sm.push(
                                    new S("play") {
                                        int k;

                                        public void update(Manager q, double e) {
                                            if (q.getInputHandler()
                                                    .isKeyPressed(KeyEvent.VK_ESCAPE)) {
                                                sm.push(
                                                        new S("pause") {
                                                            public void update(
                                                                    Manager z, double e2) {
                                                                if (z.getInputHandler()
                                                                        .isKeyPressed(
                                                                                KeyEvent.VK_ESCAPE))
                                                                    sm.pop();
                                                            }

                                                            public void render(
                                                                    Manager z, IRenderer r) {
                                                                Context c = (Context) r;
                                                                play.render(c, k);
                                                                for (int y = 0; y < 192; y++)
                                                                    for (int x = y & 1;
                                                                            x < 288;
                                                                            x += 2)
                                                                        c.blitPixel(x, y, Kit.INK);
                                                                Kit.panel(
                                                                        c, 84, 62, 120, 66,
                                                                        Kit.PANEL, Kit.LEAF);
                                                                Kit.text(
                                                                        c,
                                                                        "Paused",
                                                                        144
                                                                                - Kit.tw(
                                                                                                "Paused",
                                                                                                2)
                                                                                        / 2,
                                                                        72,
                                                                        Kit.PAPER,
                                                                        2);
                                                                Kit.text(
                                                                        c,
                                                                        "> Resume",
                                                                        112,
                                                                        96,
                                                                        Kit.LEAF);
                                                                Kit.text(
                                                                        c, "Quit", 120, 109,
                                                                        Kit.DIM);
                                                            }
                                                        });
                                                return;
                                            }
                                            play.drive((SimulatedInput) q.getInputHandler(), k);
                                            play.update(q, k);
                                            k++;
                                        }

                                        public void render(Manager q, IRenderer r) {
                                            play.render((Context) r, k);
                                        }
                                    });
                    }

                    public void render(Manager m, IRenderer r) {
                        Context c = (Context) r;
                        play.render(c, 0);
                        for (int y = 0; y < 192; y++)
                            for (int x = (y & 1); x < 288; x += 2) c.blitPixel(x, y, 0xFF16251C);
                        Kit.shadow(
                                c,
                                "Moss Hop",
                                144 - Kit.tw("Moss Hop", 4) / 2,
                                48,
                                Kit.LEAF,
                                Kit.INK,
                                4);
                        if (now / 14 % 2 == 0 || now > 30)
                            Kit.shadow(
                                    c,
                                    "Press Enter",
                                    144 - Kit.tw("Press Enter", 1) / 2,
                                    104,
                                    Kit.PAPER,
                                    Kit.INK,
                                    1);
                    }
                });
    }

    public void drive(SimulatedInput in, int t) {
        if (t == 32) Art.tap(in, KeyEvent.VK_ENTER);
        if (t == 84 || t == 116) Art.tap(in, KeyEvent.VK_ESCAPE);
    }

    public void update(Manager m, int t) {
        now = t;
        sm.update(m, 1);
    }

    public void render(Context c, int t) {
        sm.render(null, c);
    }
}

/** 6: a playtest file presses the keys and the checks read the result. */
class Playtest implements Scene {
    static String SRC =
            "0 hold RIGHT\n"
                + "16 press SPACE\n"
                + "24 release SPACE\n"
                + "62 press SPACE\n"
                + "108 release RIGHT\n"
                + "114 idle\n";
    PlaytestScript ps;
    Ground g;
    Hero h;
    List<Coin> coins;
    int jumped, landed;
    Context last;

    public void reset() {
        try {
            ps = PlaytestScript.parse(new ByteArrayInputStream(SRC.getBytes()));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        g =
                new Ground(
                        160,
                        new int[] {128, 128, 128, 112, 112, 112, 128, -1, 128, 128, 128, 128},
                        new int[12]);
        h = new Hero(8, 113, 1.35f);
        coins = new ArrayList<>(List.of(new Coin(58, 74), new Coin(112, 62), new Coin(142, 101)));
        jumped = landed = -1;
    }

    public void drive(SimulatedInput in, int t) {
        if (t == 0) in.clear();
        for (var s : ps.getSteps())
            if (s.frame() == t)
                switch (s.action().name()) {
                    case "HOLD" -> in.holdKey(s.keyCode());
                    case "PRESS" -> in.pressKey(s.keyCode());
                    case "RELEASE" -> in.releaseKey(s.keyCode());
                    default -> {}
                }
    }

    public void update(Manager m, int t) {
        boolean was = h.b.isOnGround();
        h.update(m, g.solids);
        for (Coin k : coins) k.hit(h.b.getX(), h.b.getY(), t);
        if (t > 16 && jumped < 0 && !h.b.isOnGround()) jumped = t;
        if (t > 62 && landed < 0 && h.b.isOnGround() && !was) landed = t;
    }

    boolean pixel(int t) {
        if (last == null || t < 114) return false;
        FrameAssert.assertPixel(last, (int) h.b.getX() + 4, (int) h.b.getY() + 10, 0xFF8FBF6A);
        return true;
    }

    public void render(Context c, int t) {
        c.renderFilledRectangle(0, 0, 288, 192, 0xFF0F1A13);
        Kit.text(c, "walk.script", 8, 7, Kit.DIM);
        int i = 0;
        List<PlaytestScript.Step> st = ps.getSteps();
        String[] ln = SRC.trim().split("\n");
        int cur = 0;
        for (int k = 0; k < ln.length; k++) if (Integer.parseInt(ln[k].split(" ")[0]) <= t) cur = k;
        for (String l : ln) {
            int y = 22 + i * 13;
            if (i == cur) {
                c.renderFilledRectangle(4, y - 3, 101, 13, 0xFF35503A);
            }
            String[] p = l.split(" ", 2);
            Kit.text(c, p[0], 8, y, i <= cur ? Kit.GOLD : Kit.EDGE);
            Kit.text(c, p[1], 28, y, i <= cur ? Kit.PAPER : Kit.DIM);
            i++;
        }
        Kit.text(c, "frame " + t, 8, 108, Kit.LEAF);
        Context v = new Context(179, 160);
        Kit.sky(v, 0, 179, 0, 140, 12, 0xFF16251C, 0xFF3B5A41, 0xFF6E8E5E);
        for (int x = 0; x < 192; x++) {
            int y = (int) (100 - 10 * Math.sin(x / 30.0) - 5 * Math.sin(x / 11.0));
            v.renderFilledRectangle(x, y, 1, 50, 0xFF30493A);
        }
        g.draw(v);
        Art.big(v, 8, 2, 2, 2, 146, 96);
        for (Coin k : coins) k.draw(v, t);
        h.draw(v, t);
        last = v;
        Kit.blit(c, v, 109, 0);
        c.renderFilledRectangle(108, 0, 1, 192, Kit.EDGE);
        c.renderFilledRectangle(108, 160, 180, 1, Kit.EDGE);
        int got = 0;
        for (Coin k : coins) if (k.got >= 0) got++;
        String[] n = {"left the ground", "picked up 3", "green pixel"};
        boolean[] ok = {jumped >= 0, got == 3, pixel(t)};
        int[] X = {114, 114, 205};
        int[] Y = {166, 179, 166};
        for (int k = 0; k < 3; k++) {
            int cc = ok[k] ? Kit.LEAF : Kit.EDGE;
            if (ok[k]) {
                c.renderLine(X[k], Y[k] + 4, X[k] + 2, Y[k] + 6, cc);
                c.renderLine(X[k] + 2, Y[k] + 6, X[k] + 7, Y[k] + 1, cc);
            } else Kit.frame(c, X[k], Y[k], 7, 7, cc);
            Kit.text(c, n[k], X[k] + 11, Y[k], ok[k] ? Kit.PAPER : Kit.DIM);
        }
        if (ok[0] && ok[1] && ok[2]) Kit.text(c, "Passed", 216, 179, Kit.LEAF);
    }
}

/** 7: each starter the command line makes: its command is typed, then its own frames play below. */
class Starters implements Scene {
    static final String[] N = {"basic", "platformer", "rpg"};
    static final Bitmap[][] F = new Bitmap[N.length][];
    static final int X = 24, Y = 12, EACH = 60, TYPING = 20;
    Bitmap showing;

    static void load(Path dir) throws IOException {
        for (int k = 0; k < N.length; k++) {
            File[] files = dir.resolve(N[k]).toFile().listFiles();
            if (files == null || files.length < EACH - TYPING)
                throw new IOException("no recorded frames for " + N[k]);
            Arrays.sort(files);
            F[k] = new Bitmap[files.length];
            for (int i = 0; i < files.length; i++) F[k][i] = new Bitmap(ImageIO.read(files[i]));
        }
    }

    public void reset() {
        showing = null;
    }

    public void drive(SimulatedInput in, int t) {}

    public void update(Manager m, int t) {}

    public void render(Context c, int t) {
        int k = Math.min(N.length - 1, t / EACH), u = t - k * EACH;
        String s = "transmute new my-game -t " + N[k];
        s = s.substring(0, Math.min(s.length(), 2 + u * 2));
        c.renderFilledRectangle(0, 0, 288, 192, 0xFF0B100C);
        Kit.text(c, "$", X, 2, Kit.LEAF);
        Kit.text(c, s, X + 10, 2, Kit.PAPER);
        showing = u < TYPING ? null : F[k][u - TYPING];
        if (showing == null) c.renderFilledRectangle(X + 12 + Kit.tw(s, 1), 2, 5, 8, Kit.LEAF);
    }
}

/** 8: one gamespec file played by all five ports; each window is that port's own pixels. */
class Languages implements Scene {
    static final String[] N = {"java", "python", "javascript", "typescript", "c"},
            L = {"Java", "Python", "JavaScript", "TypeScript", "C"};
    static final Map<String, int[][]> F = new HashMap<>();

    public void reset() {}

    public void drive(SimulatedInput in, int t) {}

    public void update(Manager m, int t) {}

    static void load(Path dir) throws IOException {
        for (String n : N) {
            ByteBuffer b =
                    ByteBuffer.wrap(Files.readAllBytes(dir.resolve(n + ".bin")))
                            .order(ByteOrder.LITTLE_ENDIAN);
            int[][] f = new int[96][88 * 56];
            for (int[] q : f) for (int i = 0; i < q.length; i++) q[i] = b.getInt();
            F.put(n, f);
        }
    }

    public void render(Context c, int t) {
        c.renderFilledRectangle(0, 0, 288, 192, 0xFF17231A);
        for (int i = 0; i < 5; i++) {
            int x = i < 3 ? 9 + i * 92 : 55 + (i - 3) * 92, y = i < 3 ? 16 : 104;
            Kit.frame(c, x - 1, y - 1, 90, 58, Kit.LEAF);
            Kit.stamp(c, new Bitmap(F.get(N[i])[(t * 2 / 3) % 96], 88, 56), x, y);
            Kit.text(c, L[i], x + 44 - Kit.tw(L[i], 1) / 2, y + 61, Kit.PAPER);
        }
    }
}
