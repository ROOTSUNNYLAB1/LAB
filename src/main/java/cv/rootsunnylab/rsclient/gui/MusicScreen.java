package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.music.Library;
import cv.rootsunnylab.rsclient.music.MusicEngine;
import cv.rootsunnylab.rsclient.music.Song;
import cv.rootsunnylab.rsclient.music.Thumbnails;
import cv.rootsunnylab.rsclient.music.YtDlp;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** The music player: search, queue, liked songs and the player bar. */
public class MusicScreen extends Screen {
    private static final String[] TABS = {"Search", "Queue", "Liked"};
    private static final int ROW = 30;
    private static final int SIDE = 78;
    private static final int BAR = 58;

    // kept while the game runs, so reopening shows what you left
    private static List<Song> results = new ArrayList<>();
    private static String lastQuery = "";
    private static int tab;

    private final Screen parent;
    private final MusicEngine music = MusicEngine.get();
    private final long openedAt = Util.getMeasuringTimeMs();
    private long listAt = Util.getMeasuringTimeMs();
    private TextFieldWidget search;
    private boolean searching;
    private float scroll;
    private float scrollTarget;
    private int dragging; // 1 = seek, 2 = volume
    private float seekShare;
    private final Anim.Smooth tabLine = new Anim.Smooth(tab);
    private final Anim.Smooth glowY = new Anim.Smooth();
    private final Anim.Smooth glow = new Anim.Smooth();
    private final Anim.Smooth progress = new Anim.Smooth();
    private final float[] bars = new float[5];

    // panel rectangle, worked out in init
    private int left, top, right, bottom;

    public MusicScreen(Screen parent) {
        super(Text.literal("Music"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(440, width - 12);
        int h = Math.min(260, height - 8);
        left = (width - w) / 2;
        top = (height - h) / 2;
        right = left + w;
        bottom = top + h;
        search = new TextFieldWidget(textRenderer, left + SIDE + 14, top + 13, w - SIDE - 66, 12, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(200);
        search.setText(lastQuery);
        addDrawableChild(search);
        search.visible = tab == 0;
        if (tab == 0 && results.isEmpty()) setInitialFocus(search);
    }

    private List<Song> list() {
        return switch (tab) {
            case 1 -> music.queue();
            case 2 -> Library.liked();
            default -> results;
        };
    }

    private int listLeft() { return left + SIDE + 6; }
    private int listRight() { return right - 6; }
    private int listTop() { return top + 32; }
    private int listBottom() { return bottom - BAR - 4; }

    private void show(int next) {
        tab = next;
        scroll = scrollTarget = 0;
        listAt = Util.getMeasuringTimeMs();
        search.visible = tab == 0;
    }

    private void runSearch() {
        String query = search.getText().trim();
        if (query.isEmpty() || searching) return;
        lastQuery = query;
        searching = true;
        music.search(query, found -> {
            searching = false;
            results = new ArrayList<>(found);
            scroll = scrollTarget = 0;
            listAt = Util.getMeasuringTimeMs();
        });
    }

    // ---- drawing ----

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float in = Anim.intro(openedAt, 0, 320);
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, Anim.fade(0xA0000000, in));
        int lift = Math.round((1f - in) * 18);

        ctx.fill(left, top + lift, right, bottom + lift, Theme.PANEL);
        int half = Math.round((right - left) / 2f * in);
        ctx.fill(width / 2 - half, top + lift, width / 2 + half, top + lift + 2, Theme.ACCENT);
        if (lift > 2) return;

        sidebar(ctx, mouseX, mouseY);
        if (tab == 0) {
            ctx.fill(listLeft(), top + 7, listRight(), top + 27, 0xFF141414);
            ctx.fill(listLeft(), top + 26, listRight(), top + 27, search.isFocused() ? Theme.ACCENT : Theme.BORDER);
            if (search.getText().isEmpty() && !search.isFocused()) {
                ctx.drawTextWithShadow(textRenderer, "Search songs or paste a link", listLeft() + 8, top + 13, Theme.MUTED);
            }
            button(ctx, listRight() - 38, top + 8, 36, 18, "GO", mouseX, mouseY);
        } else {
            String heading = tab == 1 ? "Up next (" + music.queue().size() + ")"
                    : "Liked songs (" + Library.liked().size() + ")";
            ctx.drawTextWithShadow(textRenderer, heading, listLeft() + 4, top + 13, Theme.TEXT);
            if (tab == 2 && !Library.liked().isEmpty()) {
                button(ctx, listRight() - 60, top + 8, 58, 18, "Play all", mouseX, mouseY);
            }
        }
        if (YtDlp.ready()) songs(ctx, mouseX, mouseY);
        else setup(ctx, mouseX, mouseY);
        playerBar(ctx, mouseX, mouseY);
    }

    private void sidebar(DrawContext ctx, int mouseX, int mouseY) {
        ctx.fill(left, top + 2, left + SIDE, bottom - BAR, 0xFF050505);
        ctx.drawTextWithShadow(textRenderer, "MUSIC", left + 10, top + 13, Theme.TEXT);
        equalizer(ctx, left + 46, top + 21);
        float line = tabLine.to(tab);
        int y = top + 34 + Math.round(line * 22);
        ctx.fill(left, y, left + SIDE, y + 20, 0xFF161616);
        ctx.fill(left, y, left + 2, y + 20, Theme.ACCENT);
        for (int i = 0; i < TABS.length; i++) {
            int ty = top + 34 + i * 22;
            boolean hover = inside(mouseX, mouseY, left, ty, SIDE, 20);
            ctx.drawTextWithShadow(textRenderer, TABS[i], left + 12, ty + 6, i == tab || hover ? Theme.TEXT : Theme.MUTED);
        }
        int y2 = bottom - BAR - 34;
        ctx.drawTextWithShadow(textRenderer, "Autoplay", left + 10, y2,
                RSClient.config.musicAutoplay ? Theme.TEXT : Theme.MUTED);
        ctx.fill(left + 64, y2 + 1, left + 70, y2 + 7, RSClient.config.musicAutoplay ? Theme.ACCENT : 0xFF333333);
        if (YtDlp.ready()) ctx.drawTextWithShadow(textRenderer, "Update", left + 10, y2 - 16, Theme.MUTED);
        int minutes = music.sleepMinutes();
        ctx.drawTextWithShadow(textRenderer, minutes == 0 ? "Sleep off" : "Sleep " + minutes + "m",
                left + 10, y2 + 16, minutes == 0 ? Theme.MUTED : Theme.TEXT);
    }

    private void equalizer(DrawContext ctx, int x, int baseline) {
        long now = Util.getMeasuringTimeMs();
        float level = music.level();
        for (int i = 0; i < bars.length; i++) {
            float wave = 0.55f + 0.45f * MathHelper.sin(now / (90f + i * 23f) + i * 1.7f);
            bars[i] += (level * wave - bars[i]) * 0.2f;
            int h = 1 + Math.round(bars[i] * 9);
            ctx.fill(x + i * 4, baseline - h, x + i * 4 + 3, baseline, Theme.TEXT);
        }
    }

    private void songs(DrawContext ctx, int mouseX, int mouseY) {
        List<Song> songs = list();
        int x1 = listLeft(), x2 = listRight(), y1 = listTop(), y2 = listBottom();
        int max = Math.max(0, songs.size() * ROW - (y2 - y1));
        scrollTarget = MathHelper.clamp(scrollTarget, 0, max);
        scroll += (scrollTarget - scroll) * 0.3f;

        if (searching && tab == 0) {
            spinner(ctx, (x1 + x2) / 2, (y1 + y2) / 2);
            return;
        }
        if (songs.isEmpty()) {
            String hint = switch (tab) {
                case 1 -> "Queue is empty. Press + on a song";
                case 2 -> "Nothing liked yet. Press the heart";
                default -> music.status().isEmpty() ? "Type a song and press Enter" : music.status();
            };
            ctx.drawCenteredTextWithShadow(textRenderer, hint, (x1 + x2) / 2, (y1 + y2) / 2 - 4, Theme.MUTED);
            return;
        }

        int hovered = rowAt(mouseX, mouseY);
        ctx.enableScissor(x1, y1, x2, y2);
        float g = glow.to(hovered >= 0 ? 1f : 0f);
        if (hovered >= 0) {
            float target = hovered * ROW;
            float at = glowY.to(target) - scroll;
            ctx.fill(x1, y1 + Math.round(at), x2, y1 + Math.round(at) + ROW - 2, Anim.fade(0xFF1A1A1A, g));
        }
        Song current = music.current();
        int first = Math.max(0, (int) (scroll / ROW));
        for (int i = first; i < songs.size(); i++) {
            int y = y1 + i * ROW - Math.round(scroll);
            if (y > y2) break;
            float in = Anim.intro(listAt, (i - first) * 35, 280);
            if (in <= 0.05f) continue;
            int x = x1 + Math.round((1f - in) * 30);
            Song song = songs.get(i);
            boolean playing = current != null && current.id.equals(song.id);

            Thumbnails.draw(ctx, song.id, x + 3, y + 2, 43, 24);
            String time = song.length == 0 ? "LIVE" : Song.time(song.length);
            int timeX = x2 - 52 - textRenderer.getWidth(time);
            int textWidth = timeX - (x + 52) - 8;
            text(ctx, song.title, x + 52, y + 5, textWidth, Anim.fade(Theme.TEXT, in), i == hovered);
            text(ctx, song.author, x + 52, y + 17, textWidth, Anim.fade(Theme.MUTED, in), false);
            ctx.drawTextWithShadow(textRenderer, time, timeX, y + 10,
                    Anim.fade(Theme.MUTED, in));
            heart(ctx, x2 - 36, y + 10, Library.isLiked(song), Anim.fade(Theme.TEXT, in));
            if (tab == 1) cross(ctx, x2 - 15, y + 10, Anim.fade(Theme.TEXT, in));
            else plus(ctx, x2 - 15, y + 10, Anim.fade(Theme.TEXT, in));
            if (playing) ctx.fill(x, y, x + 2, y + ROW - 2, Theme.ACCENT);
        }
        ctx.disableScissor();
        if (max > 0) {
            int track = y2 - y1;
            int thumb = Math.max(16, track * track / (track + max));
            int at = y1 + Math.round((track - thumb) * (scroll / max));
            ctx.fill(x2 + 2, at, x2 + 4, at + thumb, 0xFF555555);
        }
    }

    /** Shown until the two helper tools are on this PC. */
    private void setup(DrawContext ctx, int mouseX, int mouseY) {
        int cx = (listLeft() + listRight()) / 2;
        int y = (listTop() + listBottom()) / 2 - 36;
        ctx.drawCenteredTextWithShadow(textRenderer, "One-time music setup", cx, y, Theme.TEXT);
        ctx.drawCenteredTextWithShadow(textRenderer, "Downloads yt-dlp and Deno (about 60 MB)", cx, y + 16, Theme.MUTED);
        ctx.drawCenteredTextWithShadow(textRenderer, "from their official GitHub pages", cx, y + 27, Theme.MUTED);
        if (YtDlp.installing()) {
            spinner(ctx, cx, y + 54);
            ctx.drawCenteredTextWithShadow(textRenderer, YtDlp.progress(), cx, y + 68, Theme.TEXT);
            return;
        }
        button(ctx, cx - 40, y + 44, 80, 20, "Setup", mouseX, mouseY);
        if (!YtDlp.progress().isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, YtDlp.progress(), cx, y + 70, Theme.MUTED);
        }
    }

    private void playerBar(DrawContext ctx, int mouseX, int mouseY) {
        int y = bottom - BAR;
        ctx.fill(left, y, right, bottom, 0xFF0C0C0C);
        ctx.fill(left, y, right, y + 1, Theme.BORDER);

        Song song = music.current();
        long duration = music.duration();
        float share = duration <= 0 ? 0f : MathHelper.clamp(music.position() / (float) duration, 0f, 1f);
        float shown = dragging == 1 ? seekShare : progress.to(share);
        int sx = seekLeft(), sw = seekWidth();
        ctx.fill(sx, y + 10, sx + sw, y + 13, 0xFF2A2A2A);
        ctx.fill(sx, y + 10, sx + Math.round(sw * shown), y + 13, Theme.ACCENT);
        if (inside(mouseX, mouseY, sx, y + 6, sw, 11) || dragging == 1) {
            int knob = sx + Math.round(sw * shown);
            ctx.fill(knob - 3, y + 8, knob + 3, y + 15, Theme.ACCENT);
        }
        ctx.drawTextWithShadow(textRenderer, Song.time((long) (shown * duration)), left + 8, y + 8, Theme.MUTED);
        ctx.drawTextWithShadow(textRenderer, Song.time(duration), right - 8 - textRenderer.getWidth(Song.time(duration)),
                y + 8, Theme.MUTED);

        int textWidth = Math.max(20, width / 2 - 62 - (left + 56));
        if (song != null) {
            Thumbnails.draw(ctx, song.id, left + 7, y + 24, 43, 24);
            text(ctx, song.title, left + 56, y + 26, textWidth, Theme.TEXT, true);
            String sub = music.loading() ? "Loading " + music.downloaded() + "%" : music.status().isEmpty() ? song.author : music.status();
            // long messages scroll instead of being cut off
            text(ctx, sub, left + 56, y + 38, textWidth, Theme.MUTED, !music.status().isEmpty());
        } else {
            text(ctx, music.status().isEmpty() ? "Nothing playing" : music.status(), left + 8, y + 32,
                    textWidth + 48, Theme.MUTED, true);
        }

        int cx = width / 2, cy = y + 36;
        control(ctx, cx - 30, cy, mouseX, mouseY);
        control(ctx, cx, cy, mouseX, mouseY);
        control(ctx, cx + 30, cy, mouseX, mouseY);
        skip(ctx, cx - 30, cy, false);
        if (music.paused() || song == null) triangle(ctx, cx - 3, cy - 5, false, Theme.TEXT);
        else {
            ctx.fill(cx - 4, cy - 5, cx - 1, cy + 5, Theme.TEXT);
            ctx.fill(cx + 1, cy - 5, cx + 4, cy + 5, Theme.TEXT);
        }
        skip(ctx, cx + 30, cy, true);

        ctx.drawTextWithShadow(textRenderer, "MIX", cx + 50, cy - 4, music.shuffle() ? Theme.TEXT : 0xFF555555);
        String repeat = music.repeat() == MusicEngine.Repeat.ONE ? "RPT 1" : "RPT";
        ctx.drawTextWithShadow(textRenderer, repeat, cx + 74, cy - 4,
                music.repeat() == MusicEngine.Repeat.OFF ? 0xFF555555 : Theme.TEXT);

        int vx = volumeLeft(), vw = volumeWidth();
        ctx.fill(vx, cy - 1, vx + vw, cy + 2, 0xFF2A2A2A);
        ctx.fill(vx, cy - 1, vx + vw * RSClient.config.musicVolume / 100, cy + 2, Theme.ACCENT);
    }

    private int seekLeft() { return left + 44; }
    private int seekWidth() { return right - left - 88; }
    private int volumeLeft() { return Math.max(width / 2 + 104, right - 68); }
    private int volumeWidth() { return Math.max(20, right - 10 - volumeLeft()); }

    private void text(DrawContext ctx, String value, int x, int y, int max, int color, boolean scrolls) {
        int w = textRenderer.getWidth(value);
        if (w <= max) {
            ctx.drawTextWithShadow(textRenderer, value, x, y, color);
        } else if (scrolls) { // slides to show the end, then back
            double t = Util.getMeasuringTimeMs() / 2200.0;
            int shift = (int) ((w - max) * MathHelper.clamp(0.5 - Math.cos(t) * 0.75, 0, 1));
            ctx.enableScissor(x, y - 1, x + max, y + 10);
            ctx.drawTextWithShadow(textRenderer, value, x - shift, y, color);
            ctx.disableScissor();
        } else {
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(value, max - 8) + "..", x, y, color);
        }
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        ctx.fill(x, y, x + w, y + h, hover ? Theme.ACCENT : 0xFF222222);
        ctx.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + (h - 8) / 2,
                hover ? 0xFF000000 : Theme.TEXT, false);
    }

    private void control(DrawContext ctx, int cx, int cy, int mouseX, int mouseY) {
        if (inside(mouseX, mouseY, cx - 11, cy - 11, 22, 22)) ctx.fill(cx - 11, cy - 11, cx + 11, cy + 11, 0xFF242424);
    }

    private static void triangle(DrawContext ctx, int x, int y, boolean back, int color) {
        for (int i = 0; i < 6; i++) {
            int px = back ? x + 5 - i : x + i;
            ctx.fill(px, y + i, px + 1, y + 10 - i, color);
        }
    }

    private static void skip(DrawContext ctx, int cx, int cy, boolean forward) {
        triangle(ctx, forward ? cx - 5 : cx - 2, cy - 5, !forward, Theme.TEXT);
        int bar = forward ? cx + 2 : cx - 4;
        ctx.fill(bar, cy - 5, bar + 2, cy + 5, Theme.TEXT);
    }

    private static void heart(DrawContext ctx, int x, int y, boolean filled, int color) {
        String[] rows = filled
                ? new String[]{".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."}
                : new String[]{".##.##.", "#..#..#", "#.....#", ".#...#.", "..#.#..", "...#..."};
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < 7; c++) {
                if (rows[r].charAt(c) == '#') ctx.fill(x + c, y + r, x + c + 1, y + r + 1, color);
            }
        }
    }

    private static void plus(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y + 3, x + 7, y + 4, color);
        ctx.fill(x + 3, y, x + 4, y + 7, color);
    }

    private static void cross(DrawContext ctx, int x, int y, int color) {
        for (int i = 0; i < 7; i++) {
            ctx.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            ctx.fill(x + 6 - i, y + i, x + 7 - i, y + i + 1, color);
        }
    }

    private static void spinner(DrawContext ctx, int cx, int cy) {
        int step = (int) (Util.getMeasuringTimeMs() / 90 % 8);
        int[][] at = {{0, -9}, {6, -6}, {9, 0}, {6, 6}, {0, 9}, {-6, 6}, {-9, 0}, {-6, -6}};
        for (int i = 0; i < 8; i++) {
            float shade = ((i - step + 8) % 8 + 1) / 8f;
            ctx.fill(cx + at[i][0] - 2, cy + at[i][1] - 2, cx + at[i][0] + 2, cy + at[i][1] + 2,
                    Anim.fade(0xFFFFFFFF, shade));
        }
    }

    // ---- input ----

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int rowAt(double mx, double my) {
        if (mx < listLeft() || mx >= listRight() || my < listTop() || my >= listBottom()) return -1;
        int row = (int) ((my - listTop() + scroll) / ROW);
        return row < list().size() ? row : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        for (int i = 0; i < TABS.length; i++) {
            if (inside(mx, my, left, top + 34 + i * 22, SIDE, 20)) {
                show(i);
                return true;
            }
        }
        int y2 = bottom - BAR - 34;
        if (inside(mx, my, left, y2 - 3, SIDE, 14)) {
            RSClient.config.musicAutoplay = !RSClient.config.musicAutoplay;
            RSClient.config.save();
            return true;
        }
        if (inside(mx, my, left, y2 + 13, SIDE, 14)) {
            music.cycleSleep();
            return true;
        }
        if (tab == 0 && inside(mx, my, listRight() - 38, top + 8, 36, 18)) {
            runSearch();
            return true;
        }
        if (tab == 2 && inside(mx, my, listRight() - 60, top + 8, 58, 18) && !Library.liked().isEmpty()) {
            List<Song> liked = Library.liked();
            music.queue().clear();
            music.play(liked.get(0));
            music.queue().addAll(liked.subList(1, liked.size()));
            return true;
        }

        if (YtDlp.ready() && inside(mx, my, left, y2 - 19, SIDE, 14)) {
            YtDlp.update();
            return true;
        }
        if (!YtDlp.ready()) {
            int setupY = (listTop() + listBottom()) / 2 - 36;
            if (inside(mx, my, (listLeft() + listRight()) / 2 - 40, setupY + 44, 80, 20)) {
                YtDlp.install();
                return true;
            }
        }
        int row = YtDlp.ready() ? rowAt(mx, my) : -1;
        if (row >= 0) {
            Song song = list().get(row);
            if (mx >= listRight() - 20) {
                if (tab == 1) music.removeQueued(row);
                else music.enqueue(song);
            } else if (mx >= listRight() - 42) {
                Library.toggle(song);
            } else {
                if (tab == 1) music.removeQueued(row);
                music.play(song);
            }
            return true;
        }

        int y = bottom - BAR;
        int cx = width / 2, cy = y + 36;
        if (inside(mx, my, seekLeft(), y + 5, seekWidth(), 13) && music.duration() > 0) {
            dragging = 1;
            seekShare = share(mx, seekLeft(), seekWidth());
            return true;
        }
        if (inside(mx, my, volumeLeft() - 3, cy - 7, volumeWidth() + 6, 15)) {
            dragging = 2;
            music.setVolume(Math.round(share(mx, volumeLeft(), volumeWidth()) * 100));
            return true;
        }
        if (inside(mx, my, cx - 41, cy - 11, 22, 22)) music.previous();
        else if (inside(mx, my, cx - 11, cy - 11, 22, 22)) music.toggle();
        else if (inside(mx, my, cx + 19, cy - 11, 22, 22)) music.next();
        else if (inside(mx, my, cx + 48, cy - 7, 22, 15)) music.toggleShuffle();
        else if (inside(mx, my, cx + 72, cy - 7, 30, 15)) music.cycleRepeat();
        else return super.mouseClicked(mx, my, button);
        return true;
    }

    private static float share(double mx, int x, int w) {
        return MathHelper.clamp((float) (mx - x) / w, 0f, 1f);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == 1) seekShare = share(mx, seekLeft(), seekWidth());
        else if (dragging == 2) music.setVolume(Math.round(share(mx, volumeLeft(), volumeWidth()) * 100));
        else return super.mouseDragged(mx, my, button, dx, dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging == 1) music.seek((long) (seekShare * music.duration()));
        if (dragging == 2) RSClient.config.save();
        dragging = 0;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scrollTarget -= (float) vertical * ROW * 1.5f;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == 257 || key == 335) && search.visible && search.isFocused()) { // Enter
            runSearch();
            return true;
        }
        if (key == 32 && !search.isFocused()) { // Space
            music.toggle();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
