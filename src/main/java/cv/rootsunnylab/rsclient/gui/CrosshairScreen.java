package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.Crosshair;
import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.Supplier;

public class CrosshairScreen extends Screen {
    private final Screen parent;
    private final long openedAt = net.minecraft.util.Util.getMeasuringTimeMs();

    public CrosshairScreen(Screen parent) {
        super(Text.literal("Crosshair"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Config c = RSClient.config;
        int y = height / 2 - 24;
        cycle(y, () -> "Style: " + Crosshair.STYLES[Math.floorMod(c.crosshairStyle, Crosshair.STYLES.length)],
                () -> c.crosshairStyle = (c.crosshairStyle + 1) % Crosshair.STYLES.length);
        cycle(y + 23, () -> "Color: " + Crosshair.COLOR_NAMES[Math.floorMod(c.crosshairColor, Crosshair.COLOR_NAMES.length)],
                () -> c.crosshairColor = (c.crosshairColor + 1) % Crosshair.COLOR_NAMES.length);
        cycle(y + 46, () -> "Size: " + c.crosshairSize, () -> c.crosshairSize = c.crosshairSize % 10 + 1);
        cycle(y + 69, () -> "Gap: " + c.crosshairGap, () -> c.crosshairGap = (c.crosshairGap + 1) % 7);
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 - 75, y + 98, 150, 20).build());
    }

    private void cycle(int y, Supplier<String> label, Runnable next) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            next.run();
            RSClient.config.save();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(width / 2 - 75, y, 150, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x90000000);
        int top = height / 2 - 92;
        Anim.panel(ctx, width / 2 - 90, top, width / 2 + 90, height / 2 + 100, openedAt);
        ctx.drawCenteredTextWithShadow(textRenderer, "CROSSHAIR", width / 2, top + 8, Theme.TEXT);
        // preview
        ctx.fill(width / 2 - 24, top + 20, width / 2 + 24, top + 62, 0xFF3A3A3A);
        if (RSClient.config.crosshairStyle == 0) {
            ctx.drawCenteredTextWithShadow(textRenderer, "+", width / 2, top + 37, Theme.TEXT);
        } else {
            Crosshair.draw(ctx, width / 2, top + 41);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
