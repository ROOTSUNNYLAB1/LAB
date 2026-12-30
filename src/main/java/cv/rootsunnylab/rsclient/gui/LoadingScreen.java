package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.LogTail;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

import java.util.List;
import java.util.Locale;

/** Black loading screen: logo, progress, live log and system details. */
public final class LoadingScreen {
    private LoadingScreen() {}

    public static void draw(DrawContext ctx, float alpha, float progress, long openedAt) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 10);
        ctx.draw(() -> content(ctx, alpha, Math.max(0f, Math.min(1f, progress)), openedAt));
        ctx.getMatrices().pop();
    }

    private static void content(DrawContext ctx, float alpha, float progress, long openedAt) {
        long now = Util.getMeasuringTimeMs();
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        ctx.fill(0, 0, width, height, Anim.fade(0xFF000000, alpha));

        int pixel = Math.max(2, Math.min(width / 100, height / 55));
        int w = BlockLogo.width(pixel);
        int x = (width - w) / 2;
        int y = Math.max(12, height / 2 - pixel * 16);
        float rise = Anim.intro(openedAt, 0, 700);
        BlockLogo.draw(ctx, x, y + Math.round((1f - rise) * 10), pixel, Anim.fade(0xFFF2F2F2, alpha * rise));

        // progress bar with a light moving along the filled part
        int barY = y + pixel * 10;
        ctx.fill(x, barY, x + w, barY + 3, Anim.fade(0xFF202020, alpha));
        int filled = Math.round(w * progress);
        ctx.fill(x, barY, x + filled, barY + 3, Anim.fade(0xFFBDBDBD, alpha));
        int shine = (int) (now / 4 % (w + 40)) - 40;
        int from = Math.max(0, shine);
        int to = Math.min(filled, shine + 40);
        if (to > from) ctx.fill(x + from, barY, x + to, barY + 3, Anim.fade(0xFFFFFFFF, alpha));

        String label = progress >= 1f ? "Ready" : "Loading resources" + ".".repeat((int) (now / 350 % 4));
        PixelFont.draw(ctx, label, x, barY + 8, Anim.fade(0xFF9A9A9A, alpha));
        String percent = Math.round(progress * 100) + "%";
        PixelFont.draw(ctx, percent, x + w - PixelFont.width(percent), barY + 8, Anim.fade(0xFFF2F2F2, alpha));

        log(ctx, alpha, width, height, barY + 22);
        footer(ctx, alpha, width, height, now - openedAt);
    }

    private static void log(DrawContext ctx, float alpha, int width, int height, int top) {
        int rows = Math.min(9, (height - 20 - top) / 8);
        if (rows < 1) return;
        List<String> lines = LogTail.last(rows);
        int boxWidth = Math.min(width - 24, 340);
        int left = (width - boxWidth) / 2;
        int chars = (boxWidth - 12) / 4;
        ctx.fill(left, top, left + boxWidth, top + rows * 8 + 6, Anim.fade(0xFF0B0B0B, alpha));
        ctx.fill(left, top, left + 1, top + rows * 8 + 6, Anim.fade(0xFF4A4A4A, alpha));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.length() > chars) line = line.substring(0, chars);
            float age = (i + 1f) / lines.size(); // newest is brightest
            PixelFont.draw(ctx, line, left + 7, top + 4 + i * 8, Anim.fade(0xFF8C8C8C, alpha * (0.35f + 0.65f * age)));
        }
    }

    private static void footer(DrawContext ctx, float alpha, int width, int height, long elapsed) {
        int color = Anim.fade(0xFF6E6E6E, alpha);
        String game = "Minecraft " + SharedConstants.getGameVersion().getName() + " | Fabric | "
                + FabricLoader.getInstance().getAllMods().size() + " mods";
        PixelFont.draw(ctx, game, 8, height - 11, color);

        Runtime rt = Runtime.getRuntime();
        String system = String.format(Locale.ROOT, "Java %d | RAM %d/%d MB | %.1fs", Runtime.version().feature(),
                (rt.totalMemory() - rt.freeMemory()) / 1048576, rt.maxMemory() / 1048576, elapsed / 1000f);
        // on a narrow window the two lines stack instead of overlapping
        boolean stack = PixelFont.width(game) + PixelFont.width(system) + 24 > width;
        PixelFont.draw(ctx, system, width - PixelFont.width(system) - 8, height - (stack ? 19 : 11), color);
    }
}
