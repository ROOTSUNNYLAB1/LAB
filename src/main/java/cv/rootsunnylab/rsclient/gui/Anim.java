package cv.rootsunnylab.rsclient.gui;

import net.minecraft.util.Util;

/** Frame-rate independent animation helpers. */
public final class Anim {
    private Anim() {}

    /** 0..1 ease-out progress of something that started at {@code start} ms. */
    public static float intro(long start, int delayMs, int durationMs) {
        float t = (Util.getMeasuringTimeMs() - start - delayMs) / (float) durationMs;
        t = Math.max(0f, Math.min(1f, t));
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    /** A panel that opens outwards from its middle. */
    public static void panel(net.minecraft.client.gui.DrawContext ctx, int x1, int y1, int x2, int y2, long openedAt) {
        float in = intro(openedAt, 0, 280);
        int cx = (x1 + x2) / 2;
        int half = Math.round((x2 - x1) / 2f * in);
        ctx.fill(cx - half, y1, cx + half, y2, Theme.PANEL);
        ctx.fill(cx - half, y1, cx + half, y1 + 2, Theme.ACCENT);
    }

    /** Scales the alpha channel of an ARGB color. */
    public static int fade(int color, float amount) {
        int alpha = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, amount)));
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    /** A value that glides towards its target. */
    public static final class Smooth {
        private float value;
        private long last;

        public Smooth() {}

        public Smooth(float initial) {
            value = initial;
        }

        public float to(float target) {
            long now = Util.getMeasuringTimeMs();
            float dt = last == 0 ? 0f : Math.min(100L, now - last);
            last = now;
            value += (target - value) * (1f - (float) Math.exp(-dt / 70f));
            return value;
        }
    }
}
