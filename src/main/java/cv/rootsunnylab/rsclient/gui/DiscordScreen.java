package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.discord.Presence;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.BooleanSupplier;

public class DiscordScreen extends Screen {
    private static final Identifier ICON = Identifier.of("rsclient", "icon.png");
    private final Screen parent;

    public DiscordScreen(Screen parent) {
        super(Text.literal("Discord"));
        this.parent = parent;
    }

    private int top() {
        return Math.max(4, height / 2 - 108);
    }

    @Override
    protected void init() {
        Config c = RSClient.config;
        int x = width / 2 - 154;
        int y = top() + 26;
        toggle("Rich Presence", x, y, 0, () -> c.discordRpc, () -> c.discordRpc = !c.discordRpc);
        toggle("Activity", x + 156, y, 30, () -> c.discordActivity, () -> c.discordActivity = !c.discordActivity);
        toggle("Dimension", x, y + 23, 60, () -> c.discordDimension, () -> c.discordDimension = !c.discordDimension);
        toggle("Players online", x + 156, y + 23, 90, () -> c.discordPlayers, () -> c.discordPlayers = !c.discordPlayers);
        toggle("Play timer", x, y + 46, 120, () -> c.discordTimer, () -> c.discordTimer = !c.discordTimer);
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 - 75, top() + 186, 150, 20).build());
    }

    private void toggle(String label, int x, int y, int delay, BooleanSupplier state, Runnable flip) {
        addDrawableChild(new ToggleButton(x, y, 152, 20, label, delay, state, () -> {
            flip.run();
            RSClient.config.save();
        }));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x90000000);
        ctx.fill(width / 2 - 162, top(), width / 2 + 162, top() + 214, Theme.PANEL);
        ctx.fill(width / 2 - 162, top(), width / 2 + 162, top() + 2, Theme.ACCENT);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = width / 2 - 154;
        ctx.drawCenteredTextWithShadow(textRenderer, "DISCORD", width / 2, top() + 10, Theme.TEXT);

        // preview card, laid out like the profile
        int card = top() + 100;
        ctx.fill(x, card, x + 308, card + 78, Theme.BUTTON);
        ctx.drawTextWithShadow(textRenderer, "Playing", x + 8, card + 7, Theme.MUTED);
        ctx.drawTexture(ICON, x + 8, card + 22, 44, 44, 0f, 0f, 128, 128, 128, 128);
        ctx.drawTextWithShadow(textRenderer, "RS Client", x + 60, card + 25, Theme.TEXT);
        ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(Presence.previewDetails(), 240),
                x + 60, card + 38, Theme.TEXT);
        ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(Presence.previewState(), 240),
                x + 60, card + 51, Theme.MUTED);

        // connection state, with a small square indicator
        String status = Presence.status();
        int w = textRenderer.getWidth(status);
        ctx.drawTextWithShadow(textRenderer, status, x + 300 - w, card + 7, Theme.MUTED);
        ctx.fill(x + 291 - w, card + 8, x + 296 - w, card + 13,
                "Connected".equals(status) ? 0xFF8FB89A : 0xFF6A6A6A);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
