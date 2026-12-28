package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.hud.Hud;
import cv.rootsunnylab.rsclient.hud.HudElement;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Drag HUD elements around. Snaps to screen edges and centre lines. */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 5;

    private final Screen parent;
    private HudElement dragging;
    private int grabX;
    private int grabY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        dragging = null;
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
            RSClient.config.hudPositions.clear();
            RSClient.config.hudScales.clear();
        })
                .dimensions(width / 2 - 104, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 + 4, height - 28, 100, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x70000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "Drag to move, scroll to resize", width / 2, height - 42, Theme.MUTED);
        if (dragging != null) {
            ctx.fill(width / 2, 0, width / 2 + 1, height, 0x30FFFFFF);
            ctx.fill(0, height / 2, width, height / 2 + 1, 0x30FFFFFF);
        }
        for (HudElement element : Hud.ELEMENTS) {
            if (!element.enabled()) continue;
            int x = element.x(client, width);
            int y = element.y(client, height);
            int w = element.boxWidth(client);
            int h = element.boxHeight(client);
            ctx.fill(x, y, x + w, y + h, 0x20FFFFFF);
            element.render(ctx, client, x, y);
            boolean hot = element == dragging || (dragging == null && inside(mouseX, mouseY, x, y, w, h));
            ctx.drawBorder(x - 1, y - 1, w + 2, h + 2, hot ? 0xFFFFFFFF : 0x60FFFFFF);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // last drawn is on top, so search backwards
            for (int i = Hud.ELEMENTS.size() - 1; i >= 0; i--) {
                HudElement element = Hud.ELEMENTS.get(i);
                if (!element.enabled()) continue;
                int x = element.x(client, width);
                int y = element.y(client, height);
                if (inside(mouseX, mouseY, x, y, element.boxWidth(client), element.boxHeight(client))) {
                    dragging = element;
                    grabX = (int) mouseX - x;
                    grabY = (int) mouseY - y;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (int i = Hud.ELEMENTS.size() - 1; i >= 0; i--) {
            HudElement element = Hud.ELEMENTS.get(i);
            if (element.enabled() && inside(mouseX, mouseY, element.x(client, width), element.y(client, height),
                    element.boxWidth(client), element.boxHeight(client))) {
                element.zoom(vertical);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        int x = snap((int) mouseX - grabX, dragging.boxWidth(client), width);
        int y = snap((int) mouseY - grabY, dragging.boxHeight(client), height);
        dragging.moveTo(client, x, y, width, height);
        return true;
    }

    private static int snap(int pos, int size, int screen) {
        if (Math.abs(pos) <= SNAP) return 0;
        if (Math.abs(screen - size - pos) <= SNAP) return screen - size;
        if (Math.abs(pos + size / 2 - screen / 2) <= SNAP) return screen / 2 - size / 2;
        return pos;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != null && button == 0) {
            dragging = null;
            RSClient.config.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void removed() {
        RSClient.config.save();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
