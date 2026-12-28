package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;

/** Pure black, monochrome. No neon. */
public final class Theme {
    public static final int TEXT = 0xFFF2F2F2;
    public static final int MUTED = 0xFF808080;
    public static final int ACCENT = 0xFFFFFFFF;
    public static final int PANEL = 0xF2080808;
    public static final int BUTTON = 0xFF101010;
    public static final int BUTTON_OFF = 0xFF070707;
    public static final int BORDER = 0xFF262626;

    private Theme() {}

    /** Panels and buttons have sharp square corners; the radius argument is ignored. */
    public static void rounded(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        ctx.fill(x, y, x + w, y + h, color);
    }

    private static void circle(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    /** Black night with faint twinkling stars. */
    public static void background(DrawContext ctx, int width, int height) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        double t = (System.currentTimeMillis() % 600_000L) / 900.0;
        for (int i = 0; i < 70; i++) {
            int drift = (int) (System.currentTimeMillis() / (i % 3 == 0 ? 180 : 420) % 1_000_000);
            int x = Math.floorMod(i * 7919 + drift, Math.max(1, width));
            int y = Math.floorMod(i * 4447, Math.max(1, height));
            int a = 25 + (int) (65 * (0.5 + 0.5 * Math.sin(t + i)));
            ctx.fill(x, y, x + 1, y + 1, (a << 24) | 0xFFFFFF);
        }
        shootingStar(ctx, width, height);
    }

    /** One short streak every few seconds. */
    private static void shootingStar(DrawContext ctx, int width, int height) {
        long now = System.currentTimeMillis();
        float t = (now % 7000L) / 900f;
        if (t > 1f) return;
        int seed = (int) (now / 7000L);
        int startX = width / 3 + Math.floorMod(seed * 613, Math.max(1, width / 2));
        int startY = 8 + Math.floorMod(seed * 271, Math.max(1, height / 5));
        for (int i = 0; i < 14; i++) {
            int x = startX + (int) (t * 90) - i * 2;
            int y = startY + (int) (t * 40) - i;
            int alpha = (int) ((1f - i / 14f) * (1f - t) * 220);
            ctx.fill(x, y, x + 2, y + 1, (alpha << 24) | 0xFFFFFF);
        }
    }

    public static void button(DrawContext ctx, int x, int y, int w, int h, boolean active, float hover) {
        ctx.fill(x, y, x + w, y + h, active ? BUTTON : BUTTON_OFF);
        ctx.fill(x, y, x + w, y + h, Anim.fade(0x26FFFFFF, hover));
        ctx.drawBorder(x, y, w, h, BORDER);
        int half = Math.round(w / 2f * hover);
        ctx.fill(x + w / 2 - half, y + h - 2, x + w / 2 + half, y + h, ACCENT);
    }
}
