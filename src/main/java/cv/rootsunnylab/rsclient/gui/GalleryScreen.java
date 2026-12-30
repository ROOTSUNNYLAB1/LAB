package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Your screenshots, newest first, eight to a page. Click one to see it large. */
public class GalleryScreen extends Screen {
    private static final int PER_PAGE = 8;
    private static int nextId;

    private static final class Shot {
        final Path file;
        Identifier texture;
        int width;
        int height;
        boolean loading;

        Shot(Path file) {
            this.file = file;
        }
    }

    private final Screen parent;
    private final long openedAt = Util.getMeasuringTimeMs();
    private final List<Shot> shots = new ArrayList<>();
    private int page;
    private int open = -1;
    private boolean confirmDelete;
    private boolean closed;

    public GalleryScreen(Screen parent) {
        super(Text.literal("Screenshots"));
        this.parent = parent;
    }

    private Path folder() {
        return client.runDirectory.toPath().resolve("screenshots");
    }

    private void scan() {
        release();
        shots.clear();
        if (!Files.isDirectory(folder())) return;
        try (Stream<Path> files = Files.list(folder())) {
            files.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png"))
                    // the game names them by date and time
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .forEach(p -> shots.add(new Shot(p)));
        } catch (IOException e) {
            RSClient.LOG.warn("Could not list screenshots", e);
        }
    }

    @Override
    protected void init() {
        closed = false;
        if (shots.isEmpty()) scan();
        int pages = Math.max(1, (shots.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        if (open >= shots.size()) open = shots.size() - 1;
        int y = height - 26;
        int left = width / 2 - 154;
        if (open < 0) {
            button("< Newer", left, y, 74, () -> turn(-1)).active = page > 0;
            button("Older >", left + 78, y, 74, () -> turn(1)).active = page < pages - 1;
            button("Folder", left + 156, y, 74, () -> Util.getOperatingSystem().open(folder().toFile()));
            button("Done", left + 234, y, 74, this::close);
        } else {
            button("< Newer", left, y, 74, () -> step(-1)).active = open > 0;
            button("Older >", left + 78, y, 74, () -> step(1)).active = open < shots.size() - 1;
            button(confirmDelete ? "Sure?" : "Delete", left + 156, y, 74, this::delete);
            button("Back", left + 234, y, 74, () -> {
                open = -1;
                confirmDelete = false;
                clearAndInit();
            });
        }
    }

    private ButtonWidget button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, 20).build());
    }

    private void turn(int by) {
        release();
        page += by;
        clearAndInit();
    }

    private void step(int by) {
        release();
        open += by;
        page = open / PER_PAGE;
        confirmDelete = false;
        clearAndInit();
    }

    private void delete() {
        if (!confirmDelete) {
            confirmDelete = true;
            clearAndInit();
            return;
        }
        confirmDelete = false;
        try {
            Files.deleteIfExists(shots.get(open).file);
        } catch (IOException e) {
            RSClient.LOG.warn("Could not delete screenshot", e);
        }
        int at = open;
        scan();
        open = shots.isEmpty() ? -1 : Math.min(at, shots.size() - 1);
        clearAndInit();
    }

    /** Reads the picture off the render thread, then uploads it. */
    private void load(Shot shot) {
        if (shot.loading || shot.texture != null) return;
        shot.loading = true;
        Util.getIoWorkerExecutor().execute(() -> {
            NativeImage image;
            try (InputStream in = Files.newInputStream(shot.file)) {
                image = NativeImage.read(in);
            } catch (Exception e) {
                RSClient.LOG.warn("Could not read {}", shot.file.getFileName(), e);
                return;
            }
            client.execute(() -> {
                if (closed || !shot.loading) {
                    image.close();
                    return;
                }
                shot.width = image.getWidth();
                shot.height = image.getHeight();
                shot.texture = Identifier.of("rsclient", "shot/" + nextId++);
                client.getTextureManager().registerTexture(shot.texture, new NativeImageBackedTexture(image));
            });
        });
    }

    private void release() {
        for (Shot shot : shots) {
            if (shot.texture != null) client.getTextureManager().destroyTexture(shot.texture);
            shot.texture = null;
            shot.loading = false;
        }
    }

    private int cellWidth() {
        return Math.min(150, (width - 24 - 18) / 4);
    }

    private int cellX(int i) {
        return (width - cellWidth() * 4 - 18) / 2 + (i % 4) * (cellWidth() + 6);
    }

    private int cellY(int i) {
        return 30 + (i / 4) * (cellWidth() * 9 / 16 + 14);
    }

    private void picture(DrawContext ctx, Shot shot, int x, int y, int w, int h) {
        load(shot);
        ctx.fill(x, y, x + w, y + h, 0xFF101010);
        if (shot.texture == null) {
            ctx.drawCenteredTextWithShadow(textRenderer, "...", x + w / 2, y + h / 2 - 4, Theme.MUTED);
            return;
        }
        float scale = Math.min((float) w / shot.width, (float) h / shot.height);
        int dw = Math.round(shot.width * scale);
        int dh = Math.round(shot.height * scale);
        ctx.drawTexture(shot.texture, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0f, 0f,
                shot.width, shot.height, shot.width, shot.height);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, client.world == null ? 0xFF000000 : 0xE0000000);
        float in = Anim.intro(openedAt, 0, 300);
        if (shots.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No screenshots yet. Press F2 in game.",
                    width / 2, height / 2 - 4, Theme.MUTED);
        } else if (open >= 0) {
            Shot shot = shots.get(open);
            ctx.drawCenteredTextWithShadow(textRenderer, shot.file.getFileName().toString(),
                    width / 2, 10, Theme.TEXT);
            picture(ctx, shot, 12, 26, width - 24, height - 60);
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer, "SCREENSHOTS (" + shots.size() + ")",
                    width / 2, 12, Theme.TEXT);
            int w = cellWidth();
            int h = w * 9 / 16;
            for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < shots.size(); i++) {
                int x = cellX(i);
                int y = cellY(i) + Math.round((1f - in) * 12);
                if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
                    ctx.fill(x - 2, y - 2, x + w + 2, y + h + 2, Theme.ACCENT);
                }
                picture(ctx, shots.get(page * PER_PAGE + i), x, y, w, h);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (open < 0 && button == 0) {
            int w = cellWidth();
            for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < shots.size(); i++) {
                if (mouseX >= cellX(i) && mouseX < cellX(i) + w
                        && mouseY >= cellY(i) && mouseY < cellY(i) + w * 9 / 16) {
                    open = page * PER_PAGE + i;
                    clearAndInit();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void removed() {
        closed = true;
        release();
    }

    @Override
    public void close() {
        if (open >= 0) { // Esc on a large picture goes back to the grid first
            open = -1;
            confirmDelete = false;
            clearAndInit();
            return;
        }
        client.setScreen(parent);
    }
}
