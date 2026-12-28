package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;

/** "RS CLIENT" drawn from squares, for when fonts and textures are not loaded yet. */
public final class BlockLogo {
    private static final String[][] GLYPHS = {
            {"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"}, // R
            {".####", "#....", "#....", ".###.", "....#", "....#", "####."}, // S
            {".....", ".....", ".....", ".....", ".....", ".....", "....."}, // space
            {".####", "#....", "#....", "#....", "#....", "#....", ".####"}, // C
            {"#....", "#....", "#....", "#....", "#....", "#....", "#####"}, // L
            {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"}, // I
            {"#####", "#....", "#....", "####.", "#....", "#....", "#####"}, // E
            {"#...#", "##..#", "##..#", "#.#.#", "#..##", "#..##", "#...#"}, // N
            {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."}, // T
    };

    private BlockLogo() {}

    public static int width(int pixel) {
        return (GLYPHS.length * 6 - 1) * pixel;
    }

    public static void draw(DrawContext ctx, int x, int y, int pixel, int color) {
        for (int g = 0; g < GLYPHS.length; g++) {
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    if (GLYPHS[g][row].charAt(col) != '#') continue;
                    int px = x + (g * 6 + col) * pixel;
                    int py = y + row * pixel;
                    ctx.fill(px, py, px + pixel, py + pixel, color);
                }
            }
        }
    }
}
