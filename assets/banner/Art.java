import TransmuteCore.assets.types.AudioPlayer;
import TransmuteCore.core.*;
import TransmuteCore.graphics.*;
import TransmuteCore.graphics.sprites.*;
import TransmuteCore.input.SimulatedInput;
import TransmuteCore.math.Collision;
import TransmuteCore.physics.Body2D;

import java.awt.event.KeyEvent;
import java.util.*;

class Art {
    static void tap(SimulatedInput in, int k) {
        in.releaseKey(k);
        in.pressKey(k);
    }

    static SpriteAtlas at;
    static final Map<Integer, Bitmap> M = new HashMap<>();

    static Bitmap cell(int x, int y) {
        return M.computeIfAbsent(y * 16 + x, k -> at.crop(x, y).bitmap);
    }

    static void d(Context c, int cx, int cy, int x, int y) {
        c.renderBitmap(cell(cx, cy), x, y);
    }

    static void big(Context c, int cx, int cy, int w, int h, int x, int y) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) d(c, cx + i, cy + j, x + i * 16, y + j * 16);
    }

    static void at(Context c, int cx, int cy, int x, int y, float k) {
        c.renderBitmap(cell(cx, cy), x, y, 1f, k);
    }
}

record Box(float x, float y, float w, float h) implements Body2D.Solid {
    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public float getWidth() {
        return w;
    }

    public float getHeight() {
        return h;
    }
}

/** A side-view hero on the engine's Body2D, moved by key presses. */
class Hero {
    Body2D b;
    float speed;
    boolean moving;

    Hero(float x, float y, float s) {
        b = new Body2D(x, y, 10, 15).gravity(.22f).jumpStrength(-3.9f);
        speed = s;
    }

    void update(Manager m, List<Box> solids) {
        var in = m.getInputHandler();
        float v = 0;
        if (in.isKeyHeld(KeyEvent.VK_RIGHT)) v = speed;
        if (in.isKeyPressed(KeyEvent.VK_SPACE)) b.jump();
        moving = v != 0;
        b.setVelocityX(v);
        b.step(solids);
    }

    boolean needJump(List<Box> s) {
        if (!b.isOnGround()) return false;
        boolean wall = false, floor = false;
        for (Box q : s) {
            if (Collision.aabb(b.getX() + 10, b.getY(), 9, 14, q.x(), q.y(), q.w(), q.h()))
                wall = true;
            if (Collision.aabb(b.getX() + 10, b.getY() + 16, 4, 30, q.x(), q.y(), q.w(), q.h()))
                floor = true;
        }
        return wall || !floor;
    }

    void draw(Context c, int t) {
        int f = !b.isOnGround() ? 5 : moving ? 1 + (t / 6) % 4 : 0;
        Art.d(c, f, 0, Math.round(b.getX()) - 3, Math.round(b.getY()));
    }
}

class Coin {
    final int x, y;
    int got = -1;

    Coin(int x, int y) {
        this.x = x;
        this.y = y;
    }

    void hit(float hx, float hy, int t) {
        if (got < 0 && Collision.aabb(hx, hy, 10, 15, x + 3, y + 2, 10, 10)) {
            got = t;
            AudioPlayer.play("coin");
        }
    }

    void draw(Context c, int t) {
        if (got < 0) Art.d(c, 6 + (t / 7) % 4, 0, x, y);
        else if (t - got < 10) Art.d(c, 10 + ((t - got) / 5), 0, x, y - (t - got) / 2);
    }
}

/** Side-view ground made of the sheet's tiles. h[i] is the top of column i, or -1 for a gap. */
class Ground {
    final int[] h;
    final List<Box> solids = new ArrayList<>();
    final int H;

    Ground(int H, int[] h) {
        this.h = h;
        this.H = H;
        for (int i = 0; i < h.length; i++)
            if (h[i] >= 0) solids.add(new Box(i * 16, h[i], 16, H - h[i] + 40));
    }

    void draw(Context c) {
        for (int i = 0; i < h.length; i++)
            if (h[i] >= 0)
                for (int y = h[i], k = 0; y < H; y += 16, k++)
                    Art.d(c, k == 0 ? 0 : (i * 7 + k * 3) % 3 == 0 ? 2 : 1, 2, i * 16, y);
    }
}
