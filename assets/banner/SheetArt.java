import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

import javax.imageio.ImageIO;

class SheetArt {
    // ---- sprite sheet
    static BufferedImage S;
    static final Map<Character, Integer> P = new HashMap<>();

    static {
        palette();
    }

    static void px(int x, int y, int c) {
        if (x >= 0 && y >= 0 && x < 256 && y < 256) S.setRGB(x, y, c);
    }

    static void rc(int x, int y, int w, int h, int c) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) px(x + i, y + j, c);
    }

    static void art(int cx, int cy, int ox, int oy, String... r) {
        for (int y = 0; y < r.length; y++)
            for (int x = 0; x < r[y].length(); x++) {
                char ch = r[y].charAt(x);
                if (ch != '.' && ch != ' ') px(cx * 16 + ox + x, cy * 16 + oy + y, P.get(ch));
            }
    }

    static void outline(int cx, int cy, int w, int h, int col) {
        int X = cx * 16, Y = cy * 16, W = w * 16, H = h * 16;
        boolean[][] a = new boolean[W][H];
        for (int x = 0; x < W; x++)
            for (int y = 0; y < H; y++) a[x][y] = (S.getRGB(X + x, Y + y) >>> 24) != 0;
        for (int x = 0; x < W; x++)
            for (int y = 0; y < H; y++)
                if (!a[x][y]
                        && ((x > 0 && a[x - 1][y])
                                || (x < W - 1 && a[x + 1][y])
                                || (y > 0 && a[x][y - 1])
                                || (y < H - 1 && a[x][y + 1]))) px(X + x, Y + y, col);
    }

    static void flip(int cx, int cy, int dx, int dy) {
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                px(dx * 16 + x, dy * 16 + y, S.getRGB(cx * 16 + 15 - x, cy * 16 + y));
    }

    static final int[][] BIO = {
        {0xFFA5B47C, 0xFF647554, 0xFF45513D, 0xFF566149},
        {0xFFEBCB8B, 0xFFC08F55, 0xFF85603C, 0xFF9C7348},
        {0xFFF1F6F4, 0xFF9DB7C2, 0xFF5C7685, 0xFF6F8B9A},
        {0xFFA08BD0, 0xFF5B4B87, 0xFF362C55, 0xFF4A3D70}
    };

    static void palette() {
        int K = 0xFF141D18;
        P.put('c', 0xFFF3EFD0);
        P.put('C', 0xFFD9D3A6);
        P.put('f', 0xFFC6D1AF);
        P.put('F', 0xFFA9B78E);
        P.put('k', K);
        P.put('g', 0xFF8FBF6A);
        P.put('G', 0xFF6C9A4E);
        P.put('y', 0xFFF2D77E);
        P.put('Y', 0xFFC79A3E);
        P.put('w', 0xFFFFFFFF);
        P.put('r', 0xFFD9705C);
        P.put('R', 0xFFA84A42);
        P.put('b', 0xFF6FA8C9);
        P.put('B', 0xFF4C7F9F);
        P.put('t', 0xFF8C6B45);
        P.put('T', 0xFF6A4E32);
        P.put('l', 0xFF7FA365);
        P.put('L', 0xFF5F8450);
        P.put('s', 0xFFB9C2B0);
        P.put('m', 0xFF9BCB74);
        P.put('M', 0xFF6F9F55);
        P.put('v', 0xFFC9B6F2);
        P.put('V', 0xFF8A74C4);
    }

    static void writeSheet(File f) throws Exception {
        S = new BufferedImage(256, 256, 2);
        int K = 0xFF141D18;
        String[] top = {
            "...cccccc...",
            "..cccccccc..",
            "..ccccccCC..",
            ".cffffffff..",
            ".ffffffkkff.",
            ".ffffffkkff.",
            ".fffffffffF.",
            "..fffffffF..",
            "..gggggggg..",
            ".cgggggggGc.",
            ".cggggggGGc.",
            "..gggggGGG.."
        };
        String[][] legs = {
            {"..ggg..ggG..", "..cc....cc..", "..ccc...ccc."},
            {".ggg....gGG.", "cc.......cc.", "c........ccc"},
            {"...ggggg....", "...cc.cc....", "...ccc.cc..."},
            {".ggg...gGG..", ".cc.....ccc.", "ccc........."},
            {"....gggG....", "....cccc....", "....ccccc..."},
            {"..ggg..ggG..", ".ccc....ccc.", "............"}
        };
        for (int i = 0; i < 6; i++) {
            art(i, 0, 2, 1, top);
            art(i, 0, 2, 13, legs[i]);
            outline(i, 0, 1, 1, K);
        }
        art(
                6,
                0,
                4,
                2,
                "..yyyy..",
                ".yyyyyy.",
                "yyyYYyyy",
                "yyYyyYyy",
                "yyYyyyyy",
                "yyYyyyyy",
                "yyYyyYyy",
                "yyyYYyyy",
                ".yyyyyy.",
                "..YYYY..");
        art(
                7, 0, 5, 2, ".yyyy.", "yyyyyy", "yyYYyy", "yYyyyy", "yYyyyy", "yYyyyy", "yYyyyy",
                "yyYYyy", "yyyyyy", ".YYYY.");
        art(8, 0, 7, 2, "yy", "yY", "yY", "yY", "yY", "yY", "yY", "yY", "yY", "YY");
        art(
                9, 0, 5, 2, ".yyyy.", "yyyyyy", "yyYYyy", "yyyyYy", "yyyyYy", "yyyyYy", "yyyyYy",
                "yyYYyy", "yyyyyy", ".YYYY.");
        for (int i = 6; i < 10; i++) outline(i, 0, 1, 1, K);
        art(
                10,
                0,
                3,
                3,
                "....w....",
                "....w....",
                ".........",
                "ww.....ww",
                ".........",
                "....w....",
                "....w....");
        art(
                11,
                0,
                1,
                1,
                "w.....w.....w",
                ".............",
                ".............",
                ".............",
                ".............",
                ".............",
                "w...........w",
                ".............",
                ".............",
                ".............",
                ".............",
                ".............",
                "w.....w.....w");
        art(
                12,
                0,
                2,
                6,
                "...rrrrr...",
                "..rrrrrrr..",
                ".rrkrrkrrr.",
                ".rrkrrkrrr.",
                "rrrrrrrrrrr",
                "rRrrrrrrrRr",
                "RRRRRRRRRRR");
        art(
                13,
                0,
                1,
                8,
                "...rrrrrrr...",
                ".rrkrrrkrrrr.",
                ".rrkrrrkrrrr.",
                "rrrrrrrrrrrrr",
                "RRRRRRRRRRRRR");
        outline(12, 0, 1, 1, K);
        outline(13, 0, 1, 1, K);
        art(
                14,
                0,
                3,
                1,
                "s.........",
                "sgggggg...",
                "sggggggggg",
                "sgggggg...",
                "sggg......",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........");
        art(
                15,
                0,
                3,
                1,
                "s.........",
                "sggg......",
                "sgggggg...",
                "sggggggggg",
                "sgggggg...",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........",
                "s.........");
        // seen from above: down, up, side
        String[]
                dn =
                        {
                            "...cccccc...",
                            "..cccccccc..",
                            "..cccccccc..",
                            "..cffffffc..",
                            "..fkffffkf..",
                            "..fkffffkf..",
                            "...ffffff...",
                            "..gggggggg..",
                            ".cgggggggGc.",
                            ".cggggggGGc.",
                            "..gggggGGG.."
                        },
                up =
                        {
                            "...cccccc...",
                            "..cccccccc..",
                            "..cccccccc..",
                            "..cccccccc..",
                            "..cccccccc..",
                            "..ccccccCC..",
                            "...CCCCCC...",
                            "..gggggggg..",
                            ".cgggggggGc.",
                            ".cggggggGGc.",
                            "..gggggGGG.."
                        },
                sd =
                        {
                            "...cccccc...",
                            "..cccccccc..",
                            "..cccccccc..",
                            "..ccffffff..",
                            "..cfffffkf..",
                            "..cfffffkf..",
                            "...ffffff...",
                            "...gggggg...",
                            "...ggcgGg...",
                            "...ggcGGg...",
                            "...ggGGGg..."
                        };
        String[] l1 = {"..ggg..cc...", "..cc........"},
                l2 = {"...cc..gGG..", "........cc.."},
                s1 = {"..ggg..gg...", "..cc....cc.."},
                s2 = {"....gggg....", "....cccc...."};
        String[][] bod = {dn, dn, up, up, sd, sd}, leg = {l1, l2, l1, l2, s1, s2};
        for (int i = 0; i < 6; i++) {
            art(i, 1, 2, 1, bod[i]);
            art(i, 1, 2, 12, leg[i]);
            outline(i, 1, 1, 1, K);
        }
        flip(4, 1, 6, 1);
        flip(5, 1, 7, 1);
        for (int b = 0; b < 4; b++) {
            int[] q = BIO[b];
            int y = (2 + 2 * b) * 16;
            rc(0, y, 16, 16, q[1]);
            rc(0, y, 16, 4, q[0]);
            for (int x = 0; x < 16; x += 4)
                rc(x + (b == 3 ? 1 : 0), y + 4, 2, 1 + ((x / 4) & 1), q[0]);
            rc(0, y + 13, 16, 3, q[2]);
            for (int x = 1; x < 16; x += 5) rc(x, y + 12, 2, 1, q[2]);
            rc(16, y, 16, 16, q[2]);
            rc(18, y + 4, 4, 3, q[3]);
            rc(26, y + 10, 4, 3, q[3]);
            rc(32, y, 16, 16, q[2]);
            rc(36, y + 9, 3, 2, q[3]);
            rc(43, y + 2, 2, 2, q[3]);
        }
        // meadow: tuft, flower, tree
        int y = 32;
        rc(48 + 3, y + 12, 1, 4, 0xFF8FBF6A);
        rc(48 + 6, y + 10, 1, 6, 0xFFA5B47C);
        rc(48 + 9, y + 12, 1, 4, 0xFF8FBF6A);
        rc(48 + 12, y + 13, 1, 3, 0xFFA5B47C);
        rc(64 + 7, y + 9, 1, 7, 0xFF6C9A4E);
        rc(64 + 6, y + 6, 3, 3, 0xFFF2D77E);
        rc(64 + 7, y + 7, 1, 1, 0xFFD9705C);
        int tx = 128;
        rc(tx + 13, y + 20, 5, 12, 0xFF85896A);
        rc(tx + 17, y + 20, 1, 12, 0xFF62664C);
        rc(tx + 9, y + 1, 14, 6, 0xFF7F9F70);
        rc(tx + 3, y + 6, 26, 14, 0xFF6B8661);
        rc(tx + 7, y + 20, 18, 3, 0xFF55704E);
        rc(tx + 3, y + 16, 26, 4, 0xFF5C7854);
        rc(tx + 10, y + 3, 5, 2, 0xFFA5C08E);
        rc(tx + 6, y + 9, 4, 2, 0xFF8FAC7E);
        rc(tx + 20, y + 11, 4, 2, 0xFF8FAC7E);
        outline(8, 2, 2, 2, 0xFF1B261C);
        // desert: stone, cactus
        y = 64;
        rc(48 + 4, y + 12, 8, 4, 0xFFC08F55);
        rc(48 + 5, y + 11, 5, 1, 0xFFEBCB8B);
        rc(64 + 6, y + 10, 4, 6, 0xFF6F9F55);
        rc(64 + 7, y + 8, 2, 2, 0xFFD9705C);
        rc(tx + 13, y + 4, 7, 28, 0xFF6F9F55);
        rc(tx + 14, y + 4, 2, 28, 0xFF8FBF6A);
        rc(tx + 5, y + 12, 4, 9, 0xFF6F9F55);
        rc(tx + 5, y + 18, 9, 4, 0xFF6F9F55);
        rc(tx + 23, y + 8, 4, 9, 0xFF6F9F55);
        rc(tx + 19, y + 14, 8, 4, 0xFF5C8A48);
        rc(tx + 15, y + 2, 3, 2, 0xFFD9705C);
        outline(8, 4, 2, 2, 0xFF3A2A1C);
        // snow: drift, snowman-ish stone, pine
        y = 96;
        rc(48 + 3, y + 13, 10, 3, 0xFFF1F6F4);
        rc(48 + 5, y + 12, 5, 1, 0xFFFFFFFF);
        rc(64 + 5, y + 11, 6, 5, 0xFF9DB7C2);
        rc(64 + 5, y + 10, 5, 2, 0xFFF1F6F4);
        rc(tx + 14, y + 27, 4, 5, 0xFF6A4E32);
        int[][] tier = {{12, 3, 8}, {9, 9, 14}, {6, 15, 20}, {3, 21, 26}};
        for (int[] q : tier) {
            rc(tx + q[0], y + q[1], q[2], 6, 0xFF4F7A74);
            rc(tx + q[0] + 2, y + q[1] - 1, q[2] - 4, 2, 0xFFF1F6F4);
            rc(tx + q[0], y + q[1] + 1, 3, 1, 0xFFF1F6F4);
            rc(tx + q[0] + q[2] - 3, y + q[1] + 1, 3, 1, 0xFFD6E4E6);
        }
        outline(8, 6, 2, 2, 0xFF24343C);
        // cave: small crystal, mushroom, big crystal
        y = 128;
        rc(48 + 5, y + 9, 3, 7, 0xFFC9B6F2);
        rc(48 + 8, y + 12, 3, 4, 0xFF8A74C4);
        rc(64 + 7, y + 11, 2, 5, 0xFFE9E2F7);
        rc(64 + 4, y + 8, 8, 3, 0xFF6FD0C0);
        rc(64 + 5, y + 7, 6, 1, 0xFF6FD0C0);
        for (int i = 0; i < 24; i++) {
            int w = Math.min(8, 2 + i / 2);
            rc(tx + 15 - w / 2, y + 8 + i, w, 1, 0xFF9A84DA);
            rc(tx + 15 - w / 2, y + 8 + i, Math.max(1, w / 3), 1, 0xFFD9CBFA);
        }
        for (int i = 0; i < 14; i++) {
            int w = Math.min(6, 1 + i / 2);
            rc(tx + 6 - w / 2, y + 18 + i, w, 1, 0xFF7B66BC);
            rc(tx + 24 - w / 2, y + 16 + i + 2, w, 1, 0xFF7B66BC);
            rc(tx + 24 - w / 2, y + 18 + i, 1, 1, 0xFFC9B6F2);
        }
        outline(8, 8, 2, 2, 0xFF1C1631);
        // from above: grass, tuft, path, water x2, fence, bush tree, flowers, chest closed/open
        int g = 0xFF6F9A58, g2 = 0xFF7FAB65;
        y = 160;
        for (int i = 0; i < 10; i++) rc(i * 16, y, 16, 16, g);
        rc(0 + 4, y + 5, 2, 1, g2);
        rc(0 + 11, y + 11, 2, 1, g2);
        rc(16 + 4, y + 6, 1, 3, 0xFF93C077);
        rc(16 + 6, y + 5, 1, 4, 0xFF93C077);
        rc(16 + 8, y + 7, 1, 2, 0xFF93C077);
        rc(32, y, 16, 16, 0xFFD8BE8A);
        rc(32 + 3, y + 4, 3, 2, 0xFFC4A672);
        rc(32 + 10, y + 10, 3, 2, 0xFFC4A672);
        for (int i = 0; i < 2; i++) {
            rc(48 + 16 * i, y, 16, 16, 0xFF5B9BC0);
            rc(48 + 16 * i + (i == 0 ? 2 : 7), y + 4, 5, 1, 0xFF8CC3DD);
            rc(48 + 16 * i + (i == 0 ? 9 : 3), y + 11, 4, 1, 0xFF8CC3DD);
        }
        rc(80, y + 4, 16, 3, 0xFFB08B5C);
        rc(80, y + 10, 16, 3, 0xFFB08B5C);
        rc(80 + 2, y + 2, 3, 13, 0xFFCBA672);
        rc(80 + 11, y + 2, 3, 13, 0xFFCBA672);
        rc(96 + 7, y + 11, 3, 5, 0xFF6A4E32);
        rc(96 + 3, y + 1, 10, 11, 0xFF3F6B40);
        rc(96 + 1, y + 3, 14, 7, 0xFF3F6B40);
        rc(96 + 4, y + 2, 6, 3, 0xFF5F9356);
        rc(96 + 2, y + 5, 3, 2, 0xFF5F9356);
        rc(112 + 4, y + 4, 2, 2, 0xFFF2D77E);
        rc(112 + 10, y + 9, 2, 2, 0xFFF3EFD0);
        rc(112 + 5, y + 11, 2, 2, 0xFFD9705C);
        rc(128 + 2, y + 4, 12, 10, 0xFF8C5A34);
        rc(128 + 2, y + 4, 12, 4, 0xFFB87A44);
        rc(128 + 7, y + 7, 2, 3, 0xFFF2D77E);
        rc(144 + 2, y + 7, 12, 7, 0xFF8C5A34);
        rc(144 + 2, y + 3, 12, 3, 0xFFB87A44);
        rc(144 + 4, y + 6, 8, 2, 0xFFF2D77E);
        // house 48 x 48 at cells 11..13, 10..12
        int hx = 176;
        rc(hx + 4, y + 20, 40, 28, 0xFFE6DABB);
        rc(hx + 4, y + 44, 40, 4, 0xFFB9A987);
        rc(hx + 20, y + 32, 9, 16, 0xFF6A4E32);
        rc(hx + 26, y + 40, 1, 2, 0xFFF2D77E);
        rc(hx + 9, y + 29, 7, 7, 0xFF5B9BC0);
        rc(hx + 33, y + 29, 7, 7, 0xFF5B9BC0);
        rc(hx + 9, y + 32, 7, 1, 0xFFF7F7F2);
        rc(hx + 33, y + 32, 7, 1, 0xFFF7F7F2);
        for (int i = 0; i < 18; i++)
            rc(
                    hx + Math.max(0, 9 - i / 2),
                    y + 5 + i,
                    48 - 2 * Math.max(0, 9 - i / 2),
                    1,
                    i % 6 == 5 ? 0xFF8E3F38 : 0xFFB9574A);
        rc(hx, y + 22, 48, 2, 0xFF6E302C);
        outline(11, 10, 3, 3, 0xFF2A2016);
        // controller mark, pixel version of the logo
        rc(hx, y + 48 + 1, 16, 14, 0xFF526447);
        rc(hx + 1, y + 48, 14, 16, 0xFF526447);
        art(
                11,
                13,
                2,
                4,
                "..wwwwwwww..",
                ".wwkwwwwwww.",
                ".wkkkwwwkww.",
                "wwwkwwwwwwkw",
                "wwwwwwwwwwww",
                "www......www",
                "ww........ww");
        for (int j = 0; j < 16; j++)
            for (int i = 0; i < 16; i++) {
                int q = S.getRGB(hx + i, 208 + j);
                if (q == K) px(hx + i, 208 + j, 0xFF526447);
            }
        f.getParentFile().mkdirs();
        ImageIO.write(S, "png", f);
    }
}
