package cv.rootsunnylab.rsclient;

import net.minecraft.client.gui.DrawContext;

public final class Crosshair {
    public static final String[] STYLES = {"Vanilla", "Cross", "Dot", "Box"};
    public static final String[] COLOR_NAMES = {"White", "Black", "Sand", "Sage", "Rose", "Sky"};
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF000000, 0xFFD9A679, 0xFF9CC0A0, 0xFFD58A92, 0xFF9AB8D8};

    private Crosshair() {}

    public static void draw(DrawContext ctx, int cx, int cy) {
        Config c = RSClient.config;
        int color = COLORS[Math.floorMod(c.crosshairColor, COLORS.length)];
        int size = Math.max(1, Math.min(12, c.crosshairSize));
        int gap = Math.max(0, Math.min(8, c.crosshairGap));
        switch (Math.floorMod(c.crosshairStyle, STYLES.length)) {
            case 2 -> {
                int half = Math.max(1, size / 3);
                ctx.fill(cx - half, cy - half, cx + half, cy + half, color);
            }
            case 3 -> ctx.drawBorder(cx - size, cy - size, size * 2 + 1, size * 2 + 1, color);
            default -> {
                ctx.fill(cx, cy - gap - size, cx + 1, cy - gap, color);
                ctx.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + size, color);
                ctx.fill(cx - gap - size, cy, cx - gap, cy + 1, color);
                ctx.fill(cx + gap + 1, cy, cx + gap + 1 + size, cy + 1, color);
            }
        }
    }
}
