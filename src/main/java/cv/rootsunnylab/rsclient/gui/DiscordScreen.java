package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.discord.Presence;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DiscordScreen extends Screen {
    private final Screen parent;

    public DiscordScreen(Screen parent) {
        super(Text.literal("Discord"));
        this.parent = parent;
    }

    private int top() {
        return Math.max(2, height / 2 - 119);
    }

    @Override
    protected void init() {
        Config c = RSClient.config;
        int x = width / 2 - 154;
        int y = top() + 22;
        toggle("Rich Presence", x, y, 0, () -> c.discordRpc, () -> c.discordRpc = !c.discordRpc);
        toggle("Activity", x + 156, y, 30, () -> c.discordActivity, () -> c.discordActivity = !c.discordActivity);
        toggle("Dimension", x, y + 23, 60, () -> c.discordDimension, () -> c.discordDimension = !c.discordDimension);
        toggle("Players online", x + 156, y + 23, 90, () -> c.discordPlayers, () -> c.discordPlayers = !c.discordPlayers);
        toggle("Play timer", x, y + 46, 120, () -> c.discordTimer, () -> c.discordTimer = !c.discordTimer);

        field(x, top() + 102, 308, 64, "Custom line (optional)", c.discordMessage, text -> c.discordMessage = text);
        field(x, top() + 135, 308, 20, "Paste Application ID", c.discordAppId, text -> c.discordAppId = text.trim());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 - 75, top() + 208, 150, 20).build());
    }

    private void toggle(String label, int x, int y, int delay, BooleanSupplier state, Runnable flip) {
        addDrawableChild(new ToggleButton(x, y, 152, 20, label, delay, state, () -> {
            flip.run();
            RSClient.config.save();
        }));
    }

    private void field(int x, int y, int w, int max, String hint, String value, Consumer<String> set) {
        TextFieldWidget field = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(hint));
        field.setMaxLength(max);
        field.setPlaceholder(Text.literal(hint));
        field.setText(value);
        field.setChangedListener(text -> {
            set.accept(text);
            RSClient.config.save();
        });
        addDrawableChild(field);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x90000000);
        ctx.fill(width / 2 - 162, top(), width / 2 + 162, top() + 234, Theme.PANEL);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = width / 2 - 154;
        ctx.drawCenteredTextWithShadow(textRenderer, "DISCORD", width / 2, top() + 8, Theme.TEXT);
        ctx.drawTextWithShadow(textRenderer, "Custom line", x, top() + 92, Theme.MUTED);
        ctx.drawTextWithShadow(textRenderer, "Application ID", x, top() + 125, Theme.MUTED);
        // what your profile will show
        ctx.fill(x, top() + 158, x + 308, top() + 192, Theme.BUTTON);
        ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(Presence.previewDetails(), 296),
                x + 6, top() + 164, Theme.TEXT);
        ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(Presence.previewState(), 296),
                x + 6, top() + 178, Theme.MUTED);
        ctx.drawCenteredTextWithShadow(textRenderer, Presence.status(), width / 2, top() + 196, Theme.MUTED);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
