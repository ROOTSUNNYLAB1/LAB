package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ModMenuScreen extends Screen {
    private record Module(String name, BooleanSupplier get, Consumer<Boolean> set) {}

    private static final String[] HEADINGS = {"HUD", "UTILITY", "PERFORMANCE"};

    private final Screen parent;
    private final long openedAt = Util.getMeasuringTimeMs();

    public ModMenuScreen(Screen parent) {
        super(Text.literal("RS Menu"));
        this.parent = parent;
    }

    private Module[][] columns() {
        Config c = RSClient.config;
        return new Module[][]{
                {
                        new Module("FPS", () -> c.fpsHud, v -> c.fpsHud = v),
                        new Module("Coords", () -> c.coordsHud, v -> c.coordsHud = v),
                        new Module("Ping", () -> c.pingHud, v -> c.pingHud = v),
                        new Module("Keys", () -> c.keystrokes, v -> c.keystrokes = v),
                        new Module("Armor", () -> c.armorHud, v -> c.armorHud = v),
                        new Module("CPS", () -> c.cpsHud, v -> c.cpsHud = v),
                },
                {
                        new Module("Sprint", () -> c.toggleSprint, v -> c.toggleSprint = v),
                        new Module("Bright", () -> c.fullbright, v -> c.fullbright = v),
                        new Module("RS Menus", () -> c.customMenus, v -> c.customMenus = v),
                },
                {
                        new Module("Idle cap", () -> c.unfocusedLimit, v -> c.unfocusedLimit = v),
                        new Module("Culling", () -> c.entityCulling, v -> c.entityCulling = v),
                        new Module("Low FX", () -> c.fewerParticles, v -> c.fewerParticles = v),
                        new Module("No rain", () -> c.noWeather, v -> c.noWeather = v),
                },
        };
    }

    private int panelWidth() {
        return Math.min(372, width - 12);
    }

    private int top() {
        return Math.max(4, height / 2 - 106);
    }

    @Override
    protected void init() {
        Module[][] cols = columns();
        int left = (width - panelWidth()) / 2;
        int colWidth = (panelWidth() - 24) / 3;
        for (int col = 0; col < cols.length; col++) {
            for (int row = 0; row < cols[col].length; row++) {
                Module m = cols[col][row];
                addDrawableChild(new ToggleButton(left + 6 + col * (colWidth + 6), top() + 44 + row * 23,
                        colWidth, 20, m.name(), 60 + row * 35 + col * 60, m.get(), () -> {
                    m.set().accept(!m.get().getAsBoolean());
                    RSClient.config.save();
                }));
            }
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Edit HUD"),
                        b -> client.setScreen(new HudEditorScreen(this)))
                .dimensions(width / 2 - 104, top() + 186, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 + 4, top() + 186, 100, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float in = Anim.intro(openedAt, 0, 250);
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, Anim.fade(0x90000000, in));

        int w = panelWidth();
        int left = (width - w) / 2;
        int grow = Math.round(in * w / 2f);
        ctx.fill(width / 2 - grow, top(), width / 2 + grow, top() + 212, Theme.PANEL);
        ctx.fill(width / 2 - grow, top(), width / 2 + grow, top() + 2, Theme.ACCENT);

        ctx.drawCenteredTextWithShadow(textRenderer, "RS CLIENT", width / 2, top() + 10, Theme.TEXT);
        int colWidth = (w - 24) / 3;
        for (int col = 0; col < HEADINGS.length; col++) {
            ctx.drawTextWithShadow(textRenderer, HEADINGS[col], left + 6 + col * (colWidth + 6),
                    top() + 30, Theme.MUTED);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
