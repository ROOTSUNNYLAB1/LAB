package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;

/** Warm, soft palette. No neon. */
public final class Theme {
    public static final int TEXT = 0xFFF3EEE6;
    public static final int MUTED = 0xFFA9A39B;
    public static final int ACCENT = 0xFFD9A679;
    public static final int PANEL = 0xB81A1B22;
    public static final int BUTTON = 0xD0262833;
    public static final int BUTTON_HOVER = 0xF0353846;
    public static final int BUTTON_OFF = 0x90202128;
    public static final int BORDER = 0x30FFFFFF;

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

    /** Dusk sky with layered hills. Cheap: only flat fills and one gradient. */
    public static void background(DrawContext ctx, int width, int height) {
        ctx.fillGradient(0, 0, width, height, 0xFF1B1F33, 0xFF6B4C5C);
        sky(ctx, width, height);
        double drift = (System.currentTimeMillis() % 600_000L) / 9000.0;
        hills(ctx, width, height, 0.66, 22, 0.011, drift * 0.4, 0xFF4A3A50);
        hills(ctx, width, height, 0.76, 18, 0.017, drift * 0.7 + 2, 0xFF2F2A3F);
        hills(ctx, width, height, 0.87, 12, 0.025, drift + 4, 0xFF1C1B28);
    }

    /** Soft moon and slowly twinkling stars. */
    private static void sky(DrawContext ctx, int width, int height) {
        double t = (System.currentTimeMillis() % 600_000L) / 900.0;
        for (int i = 0; i < 60; i++) {
            int x = Math.floorMod(i * 7919, Math.max(1, width));
            int y = Math.floorMod(i * 4447, Math.max(1, height / 2));
            int a = 50 + (int) (70 * (0.5 + 0.5 * Math.sin(t + i)));
            ctx.fill(x, y, x + 1, y + 1, (a << 24) | 0xF3EEE6);
        }
        shootingStar(ctx, width, height);
        int mx = (int) (width * 0.86);
        int my = (int) (height * 0.12);
        circle(ctx, mx - 6, my - 6, 34, 34, 17, 0x18F3D9B8);
        circle(ctx, mx, my, 22, 22, 11, 0xFFF0DCC0);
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
            ctx.fill(x, y, x + 2, y + 1, (alpha << 24) | 0xF3EEE6);
        }
    }

    private static void hills(DrawContext ctx, int width, int height, double base, int amp,
                              double freq, double phase, int color) {
        for (int x = 0; x < width; x += 3) {
            double wave = Math.sin(x * freq + phase) + 0.4 * Math.sin(x * freq * 2.7 + phase * 1.3);
            int top = (int) (height * base + wave * amp);
            ctx.fill(x, top, x + 3, height, color);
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
