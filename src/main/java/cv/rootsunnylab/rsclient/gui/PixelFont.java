package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;

/** Tiny 3x5 capital font drawn from squares, so it works while resources are loading. */
public final class PixelFont {
    private static final String[] GLYPHS = new String[128];

    static {
        put('A', "010101111101101");
        put('B', "110101110101110");
        put('C', "011100100100011");
        put('D', "110101101101110");
        put('E', "111100110100111");
        put('F', "111100110100100");
        put('G', "011100101101011");
        put('H', "101101111101101");
        put('I', "111010010010111");
        put('J', "001001001101010");
        put('K', "101101110101101");
        put('L', "100100100100111");
        put('M', "101111111101101");
        put('N', "110101101101101");
        put('O', "010101101101010");
        put('P', "110101110100100");
        put('Q', "010101101111011");
        put('R', "110101110101101");
        put('S', "011100010001110");
        put('T', "111010010010010");
        put('U', "101101101101111");
        put('V', "101101101101010");
        put('W', "101101111111101");
        put('X', "101101010101101");
        put('Y', "101101010010010");
        put('Z', "111001010100111");
        put('0', "111101101101111");
        put('1', "010110010010111");
        put('2', "110001010100111");
        put('3', "110001010001110");
        put('4', "101101111001001");
        put('5', "111100110001110");
        put('6', "011100111101111");
        put('7', "111001010010010");
        put('8', "111101111101111");
        put('9', "111101111001110");
        put('.', "000000000000010");
        put(',', "000000000010100");
        put(':', "000010000010000");
        put('-', "000000111000000");
        put('_', "000000000000111");
        put('/', "001001010100100");
        put('(', "010100100100010");
        put(')', "010001001001010");
        put('[', "110100100100110");
        put(']', "011001001001011");
        put('%', "101001010100101");
        put('!', "010010010000010");
        put('|', "010010010010010");
        put('+', "000010111010000");
        put('=', "000111000111000");
        put('\'', "010010000000000");
    }

    private PixelFont() {}

    private static void put(char c, String bits) {
        GLYPHS[c] = bits;
    }

    public static int width(String text) {
        return Math.max(0, text.length() * 4 - 1);
    }

    public static void draw(DrawContext ctx, String text, int x, int y, int color) {
        for (int i = 0; i < text.length(); i++) {
            char c = Character.toUpperCase(text.charAt(i));
            String bits = c < 128 ? GLYPHS[c] : null;
            if (bits == null) continue;
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 3; col++) {
                    if (bits.charAt(row * 3 + col) != '1') continue;
                    int px = x + i * 4 + col;
                    ctx.fill(px, y + row, px + 1, y + row + 1, color);
                }
            }
        }
    }
}
