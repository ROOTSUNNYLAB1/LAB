package cv.rootsunnylab.rsclient.hud;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** One movable piece of the HUD. */
public abstract class HudElement {
    public final String id;

    protected HudElement(String id) {
        this.id = id;
    }

    public abstract boolean enabled();

    public abstract int width(MinecraftClient mc);

    public abstract int height(MinecraftClient mc);

    public abstract void draw(DrawContext ctx, MinecraftClient mc, int x, int y);

    protected abstract int defaultX(MinecraftClient mc, int screenWidth);

    protected abstract int defaultY(MinecraftClient mc, int screenHeight);

    public float scale() {
        Float s = RSClient.config.hudScales.get(id);
        return s == null ? 1f : Math.max(0.5f, Math.min(2.5f, s));
    }

    public void zoom(double steps) {
        float next = Math.round((scale() + (float) Math.signum(steps) * 0.1f) * 10) / 10f;
        RSClient.config.hudScales.put(id, Math.max(0.5f, Math.min(2.5f, next)));
    }

    /** Size on screen, after scaling. */
    public int boxWidth(MinecraftClient mc) {
        return Math.round(width(mc) * scale());
    }

    public int boxHeight(MinecraftClient mc) {
        return Math.round(height(mc) * scale());
    }

    public void render(DrawContext ctx, MinecraftClient mc, int x, int y) {
        float s = scale();
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(s, s, 1f);
        draw(ctx, mc, 0, 0);
        ctx.getMatrices().pop();
    }

    public int x(MinecraftClient mc, int screenWidth) {
        float[] pos = RSClient.config.hudPositions.get(id);
        int free = Math.max(0, screenWidth - boxWidth(mc));
        int x = pos == null ? defaultX(mc, screenWidth) : Math.round(pos[0] * free);
        return Math.max(0, Math.min(free, x));
    }

    public int y(MinecraftClient mc, int screenHeight) {
        float[] pos = RSClient.config.hudPositions.get(id);
        int free = Math.max(0, screenHeight - boxHeight(mc));
        int y = pos == null ? defaultY(mc, screenHeight) : Math.round(pos[1] * free);
        return Math.max(0, Math.min(free, y));
    }

    public void moveTo(MinecraftClient mc, int x, int y, int screenWidth, int screenHeight) {
        int freeX = Math.max(1, screenWidth - boxWidth(mc));
        int freeY = Math.max(1, screenHeight - boxHeight(mc));
        RSClient.config.hudPositions.put(id, new float[]{
                Math.max(0f, Math.min(1f, x / (float) freeX)),
                Math.max(0f, Math.min(1f, y / (float) freeY))});
    }
}
