package cv.rootsunnylab.rsclient.hud;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Theme;
import cv.rootsunnylab.rsclient.music.MusicEngine;
import cv.rootsunnylab.rsclient.music.Song;
import cv.rootsunnylab.rsclient.music.Thumbnails;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** Mini player on the HUD; only there while a song is loaded. */
class NowPlaying extends HudElement {
    private static final int WIDTH = 150;

    NowPlaying() {
        super("music");
    }

    @Override
    public boolean enabled() {
        MusicEngine music = MusicEngine.peek();
        return RSClient.config.musicHud && music != null && music.current() != null;
    }

    @Override
    public int width(MinecraftClient mc) {
        return WIDTH;
    }

    @Override
    public int height(MinecraftClient mc) {
        return 34;
    }

    @Override
    public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
        MusicEngine music = MusicEngine.peek();
        Song song = music == null ? null : music.current(); // the HUD editor draws it empty
        ctx.fill(x, y, x + WIDTH, y + 34, Theme.PANEL);
        if (song == null) {
            ctx.drawTextWithShadow(mc.textRenderer, "Now Playing", x + 8, y + 13, Theme.MUTED);
            return;
        }
        Thumbnails.draw(ctx, song.id, x + 3, y + 4, 43, 24);
        String title = mc.textRenderer.trimToWidth(song.title, WIDTH - 54);
        String author = mc.textRenderer.trimToWidth(song.author, WIDTH - 74);
        ctx.drawTextWithShadow(mc.textRenderer, title, x + 50, y + 6, Theme.TEXT);
        ctx.drawTextWithShadow(mc.textRenderer, author, x + 50, y + 18, Theme.MUTED);
        float level = music.level();
        long now = Util.getMeasuringTimeMs();
        for (int i = 0; i < 4; i++) {
            int h = 1 + Math.round(level * (5 + 4 * MathHelper.sin(now / (100f + i * 31f) + i * 2f)));
            ctx.fill(x + WIDTH - 20 + i * 4, y + 26 - h, x + WIDTH - 17 + i * 4, y + 26, Theme.TEXT);
        }
        float share = song.length <= 0 ? 0f : MathHelper.clamp(music.position() / (float) song.length, 0f, 1f);
        ctx.fill(x, y + 32, x + WIDTH, y + 34, 0xFF2A2A2A);
        ctx.fill(x, y + 32, x + Math.round(WIDTH * share), y + 34, Theme.ACCENT);
    }

    @Override
    protected int defaultX(MinecraftClient mc, int screenWidth) {
        return screenWidth - WIDTH - 6;
    }

    @Override
    protected int defaultY(MinecraftClient mc, int screenHeight) {
        return screenHeight / 2 - 17;
    }
}
