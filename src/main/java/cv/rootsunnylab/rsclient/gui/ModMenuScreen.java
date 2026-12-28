package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ModMenuScreen extends Screen {
    private record Module(String name, BooleanSupplier get, Consumer<Boolean> set) {}

    private final Screen parent;

    public ModMenuScreen(Screen parent) {
        super(Text.literal("RS Menu"));
        this.parent = parent;
    }

    private Module[] modules() {
        var c = RSClient.config;
        return new Module[]{
                new Module("FPS", () -> c.fpsHud, v -> c.fpsHud = v),
                new Module("Coordinates", () -> c.coordsHud, v -> c.coordsHud = v),
                new Module("Ping", () -> c.pingHud, v -> c.pingHud = v),
                new Module("Keystrokes", () -> c.keystrokes, v -> c.keystrokes = v),
                new Module("Armor HUD", () -> c.armorHud, v -> c.armorHud = v),
                new Module("Auto Sprint", () -> c.toggleSprint, v -> c.toggleSprint = v),
                new Module("Fullbright", () -> c.fullbright, v -> c.fullbright = v),
                new Module("Custom Menus", () -> c.customMenus, v -> c.customMenus = v),
                new Module("Idle FPS Limit", () -> c.unfocusedLimit, v -> c.unfocusedLimit = v),
                new Module("Entity Culling", () -> c.entityCulling, v -> c.entityCulling = v),
                new Module("Fewer Particles", () -> c.fewerParticles, v -> c.fewerParticles = v),
                new Module("No Weather", () -> c.noWeather, v -> c.noWeather = v),
        };
    }

    @Override
    protected void init() {
        Module[] mods = modules();
        int startX = width / 2 - 154;
        int startY = Math.max(34, height / 2 - 82);
        for (int i = 0; i < mods.length; i++) {
            Module m = mods[i];
            addDrawableChild(ButtonWidget.builder(label(m), b -> {
                m.set().accept(!m.get().getAsBoolean());
                RSClient.config.save();
                b.setMessage(label(m));
            }).dimensions(startX + (i % 2) * 158, startY + (i / 2) * 24, 150, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 - 75, startY + 150, 150, 20).build());
    }

    private static Text label(Module m) {
        return Text.literal(m.name() + ": " + (m.get().getAsBoolean() ? "ON" : "OFF"));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x80000000);
        int top = Math.max(34, height / 2 - 82);
        Theme.rounded(ctx, width / 2 - 166, top - 26, 332, 204, 10, Theme.PANEL);
        ctx.drawCenteredTextWithShadow(textRenderer, "RS CLIENT", width / 2, top - 17, Theme.ACCENT);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
