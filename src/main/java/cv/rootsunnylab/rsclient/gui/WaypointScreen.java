package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Waypoints;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

public class WaypointScreen extends Screen {
    private final Screen parent;
    private final long openedAt = net.minecraft.util.Util.getMeasuringTimeMs();
    private TextFieldWidget name;
    private int page;

    public WaypointScreen(Screen parent) {
        super(Text.literal("Waypoints"));
        this.parent = parent;
    }

    private int rows() {
        return Math.max(1, (height - 100) / 23);
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        name = new TextFieldWidget(textRenderer, left, 28, 196, 20, Text.literal("Name"));
        name.setMaxLength(32);
        name.setPlaceholder(Text.literal("Name (optional)"));
        addDrawableChild(name);
        button("Add here", left + 200, 28, 100, () -> {
            Waypoints.addHere(client, name.getText());
            clearAndInit();
        });

        List<Waypoints.Point> points = Waypoints.current(client);
        int pages = Math.max(1, (points.size() + rows() - 1) / rows());
        page = Math.min(page, pages - 1);
        for (int i = 0; i < rows() && page * rows() + i < points.size(); i++) {
            Waypoints.Point p = points.get(page * rows() + i);
            int y = 56 + i * 23;
            button(p.visible ? "Hide" : "Show", left + 200, y, 48, () -> {
                p.visible = !p.visible;
                Waypoints.save();
                clearAndInit();
            });
            button("Delete", left + 252, y, 48, () -> {
                points.remove(p);
                Waypoints.save();
                clearAndInit();
            });
        }
        if (pages > 1) {
            button("Next " + (page + 1) + "/" + pages, left, height - 28, 96, () -> {
                page = (page + 1) % pages;
                clearAndInit();
            });
        }
        button("Done", width / 2 - 50, height - 28, 100, this::close);
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x90000000);
        Anim.panel(ctx, width / 2 - 158, 6, width / 2 + 158, height - 34, openedAt);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "WAYPOINTS", width / 2, 13, Theme.TEXT);
        List<Waypoints.Point> points = Waypoints.current(client);
        if (points.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No waypoints yet", width / 2, 64, Theme.MUTED);
        }
        int left = width / 2 - 150;
        for (int i = 0; i < rows() && page * rows() + i < points.size(); i++) {
            Waypoints.Point p = points.get(page * rows() + i);
            int y = 56 + i * 23;
            ctx.fill(left, y, left + 196, y + 20, Theme.BUTTON);
            ctx.fill(left, y, left + 3, y + 20, 0xFF000000 | p.color);
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(p.name, 90), left + 8, y + 6, Theme.TEXT);
            String at = (int) Math.floor(p.x) + " " + (int) Math.floor(p.y) + " " + (int) Math.floor(p.z);
            ctx.drawTextWithShadow(textRenderer, at, left + 192 - textRenderer.getWidth(at), y + 6, Theme.MUTED);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
