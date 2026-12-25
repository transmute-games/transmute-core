import TransmuteCore.assets.types.Font;
import TransmuteCore.graphics.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

import javax.imageio.ImageIO;

class Kit {
    static final int INK = 0xFF0E1611,
            EDGE = 0xFF526447,
            LEAF = 0xFFB7D99E,
            GOLD = 0xFFDCC78D,
            PAPER = 0xFFF7F7F2,
            SAGE = 0xFFCAD3C3,
            DIM = 0xFF8A9A80,
            PANEL = 0xFF17231A;
    // The engine's default font finds each glyph by its place in this string, so the two must
    // match.
    static final String MAP =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
                    + "abcdefghijklmnopqrstuvwxyz"
                    + "0123456789;'\"            \n"
                    + "!@#$%^&*()-+_=~.,<>?/\\[]|:";
    static final String G =
            "A0E11111F111111 B1E11111E11111E C0E11101010110E D1E11111111111E E1F10101E10101F"
                + " F1F10101E101010 G0E11101711110F H1111111F111111 I1C08080808081C J0F02020202120C"
                + " K11121418141211 L1010101010101F M111B1515111111 N11191513111111 O0E11111111110E"
                + " P1E11111E101010 Q0E11111115120D R1E11111E141211 S0F10100E01011E T1F040404040404"
                + " U1111111111110E V11111111110A04 W11111115151B11 X11110A040A1111 Y11110A04040404"
                + " Z1F01020408101F a00000E010F110F b10101E1111111E c00000E1110110E d01010F1111110F"
                + " e00000E111F100E f0C101810101010 g00000F1111110F010E h10101E11111111"
                + " i10001010101010 j08000808080808081000 k10101214181412 l10101010101010"
                + " m00001A15151515 n00001E11111111 o00000E1111110E p00001E1111111E1010"
                + " q00000F1111110F0101 r00001618101010 s00000F100E011E t10103810101018"
                + " u0000111111110F v000011110A0A04 w0000111515150A x0000110A040A11"
                + " y0000111111110F010E z00001F0204081F 00E11131519110E 1080818080808081C"
                + " 20E11010204081F 31F02040201110E 402060A121F0202 51F101E0101110E 60608101E11110E"
                + " 71F010204080808 80E11110E11110E 90E11110F01020C ;00080000000810 '08080000000000"
                + " \"14140000000000 !10101010100010 @0E11171517100E #0A0A1F0A1F0A0A"
                + " $040F140E051E04 %18190204081303 ^040A1100000000 &0C12140815120D *0015"
                + " 0E1F0E1500 (08101010101008 )10080808080810 -0000001C000000 +0004041F040400"
                + " _0000000000001F =00001F001F0000 ~00000815020000 .00000000000010"
                + " ,0000000000080810 <04081008040000 >10080408100000 ?0E110102040004"
                + " /01020204080810 \\10080804020201 [18101010101018 ]18080808080818"
                + " |10101010101010 :00001000001000 ";

    static int[] rows(char c) {
        int i = 0;
        if (c == '1') return new int[] {8, 24, 8, 8, 8, 8, 28};
        if (c == '*') return new int[] {0, 21, 14, 31, 14, 21, 0};
        if (c == 'j') return new int[] {8, 0, 8, 8, 8, 8, 8, 8, 16};
        if (c == 't') return new int[] {8, 8, 28, 8, 8, 8, 12};
        for (String e : G.trim().split(" "))
            if (e.length() >= 15 && e.charAt(0) == c) {
                String h = e.substring(1);
                int[] r = new int[h.length() / 2];
                for (int k = 0; k < r.length; k++)
                    r[k] = Integer.parseInt(h.substring(2 * k, 2 * k + 2), 16);
                return r;
            }
        return null;
    }

    static void writeFont(File f) throws Exception {
        BufferedImage b = new BufferedImage(208, 40, 2);
        for (int i = 0; i < MAP.length(); i++) {
            int[] r = rows(MAP.charAt(i));
            if (r == null) continue;
            int cx = (i % 26) * 8, cy = (i / 26) * 10;
            for (int y = 0; y < r.length; y++)
                for (int x = 0; x < 5; x++)
                    if ((r[y] >> (4 - x) & 1) == 1) b.setRGB(cx + x, cy + y, 0xFFFFFFFF);
        }
        f.getParentFile().mkdirs();
        ImageIO.write(b, "png", f);
    }

    static void kern() {
        for (char c : MAP.toCharArray()) {
            int[] r = rows(c);
            if (r == null) continue;
            int w = 0;
            for (int v : r)
                for (int x = 0; x < 5; x++) if ((v >> (4 - x) & 1) == 1) w = Math.max(w, x + 1);
            Font.defaultFont.addKerningRule(c, w + 1, 0);
        }
        Font.defaultFont.addKerningRule(' ', 4, 0);
    }

    static int tw(String s, int k) {
        return s.isEmpty() ? 0 : Font.defaultFont.widthOf(s, k) - k;
    }

    static final Map<String, Bitmap> TX = new HashMap<>();

    /** Each string is drawn once and reused: the engine's font scales every glyph on every call. */
    static void text(Context c, String s, int x, int y, int col, int k) {
        if (s.isBlank()) return;
        stamp(
                c,
                TX.computeIfAbsent(
                        s + "|" + col + "|" + k,
                        q -> {
                            Context v = new Context(tw(s, k) + 4 * k, 12 * k);
                            v.clear(0);
                            v.setFont(Font.defaultFont);
                            v.renderText(s, 0, 0, col, (float) k);
                            return new Bitmap(v.getImage());
                        }),
                x,
                y);
    }

    static void stamp(Context c, Bitmap b, int x, int y) {
        int[] d = b.getData();
        int w = b.getWidth(), h = b.getHeight();
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++)
                if (d[j * w + i] >>> 31 == 1
                        && x + i >= 0
                        && y + j >= 0
                        && x + i < c.getWidth()
                        && y + j < c.getHeight())
                    c.getPixels()[(y + j) * c.getWidth() + x + i] = d[j * w + i];
    }

    static void text(Context c, String s, int x, int y, int col) {
        text(c, s, x, y, col, 1);
    }

    static void shadow(Context c, String s, int x, int y, int col, int sh, int k) {
        text(c, s, x + k, y + k, sh, k);
        text(c, s, x, y, col, k);
    }

    static void frame(Context c, int x, int y, int w, int h, int col) {
        c.renderFilledRectangle(x + 1, y, w - 2, 1, col);
        c.renderFilledRectangle(x + 1, y + h - 1, w - 2, 1, col);
        c.renderFilledRectangle(x, y + 1, 1, h - 2, col);
        c.renderFilledRectangle(x + w - 1, y + 1, 1, h - 2, col);
    }

    static void panel(Context c, int x, int y, int w, int h, int fill, int edge) {
        c.renderFilledRectangle(x + 1, y + 1, w - 2, h - 2, fill);
        frame(c, x, y, w, h, edge);
    }

    static void blit(Context c, Context s, int x, int y) {
        stamp(c, new Bitmap(s.getImage()), x, y);
    }

    static int mix(int a, int b, double t) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8)
            r = r << 8 | (int) Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t);
        return r;
    }

    static final int[] BAY = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** Dithered vertical gradient through the given colors, drawn pixel by pixel. */
    static void sky(Context c, int x0, int x1, int y0, int y1, int steps, int... cols) {
        for (int y = y0; y < y1; y++) {
            double t = (double) (y - y0) / (y1 - y0) * steps;
            for (int x = x0; x < x1; x++) {
                int q = (int) Math.floor(t + (BAY[(y & 3) * 4 + (x & 3)] + .5) / 16);
                double u = Math.min(1, (double) q / steps) * (cols.length - 1);
                int k = (int) Math.min(cols.length - 2, Math.floor(u));
                c.blitPixel(x, y, mix(cols[k], cols[k + 1], u - k));
            }
        }
    }
}
