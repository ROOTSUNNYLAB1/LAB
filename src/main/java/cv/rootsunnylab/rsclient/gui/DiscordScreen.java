package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.Config;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.discord.Presence;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class DiscordScreen extends Screen {
    private final Screen parent;

    public DiscordScreen(Screen parent) {
        super(Text.literal("Discord"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Config c = RSClient.config;
        int x = width / 2 - 100;
        int y = height / 2 - 56;
        addDrawableChild(new ToggleButton(x, y, 200, 20, "Rich Presence", 0, () -> c.discordRpc, () -> {
            c.discordRpc = !c.discordRpc;
            c.save();
        }));
        addDrawableChild(new ToggleButton(x, y + 23, 200, 20, "Show server IP", 40, () -> c.discordShowServer, () -> {
            c.discordShowServer = !c.discordShowServer;
            c.save();
        }));
        TextFieldWidget id = new TextFieldWidget(textRenderer, x, y + 62, 200, 20, Text.literal("Application ID"));
        id.setMaxLength(20);
        id.setPlaceholder(Text.literal("Paste Application ID"));
        id.setText(c.discordAppId);
        id.setChangedListener(text -> {
            c.discordAppId = text.trim();
            c.save();
        });
        addDrawableChild(id);
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(x + 25, y + 108, 150, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, 0x90000000);
        ctx.fill(width / 2 - 112, height / 2 - 82, width / 2 + 112, height / 2 + 80, Theme.PANEL);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int y = height / 2 - 56;
        ctx.drawCenteredTextWithShadow(textRenderer, "DISCORD", width / 2, y - 18, Theme.TEXT);
        ctx.drawTextWithShadow(textRenderer, "Application ID", width / 2 - 100, y + 50, Theme.MUTED);
        ctx.drawCenteredTextWithShadow(textRenderer, Presence.status(), width / 2, y + 90, Theme.MUTED);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
