package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class RSTitleScreen extends Screen {
    public RSTitleScreen() {
        super(Text.literal("RS Client"));
    }

    @Override
    protected void init() {
        int w = Math.min(200, width - 40);
        int x = (width - w) / 2;
        int y = Math.max(70, height / 2 - 36);
        add("Singleplayer", x, y, w, () -> client.setScreen(new SelectWorldScreen(this)));
        add("Multiplayer", x, y + 26, w, () -> client.setScreen(new MultiplayerScreen(this)));
        add("RS Menu", x, y + 52, w, () -> client.setScreen(new ModMenuScreen(this)));
        int half = (w - 6) / 2;
        add("Options", x, y + 78, half, () -> client.setScreen(new OptionsScreen(this, client.options)));
        add("Quit", x + half + 6, y + 78, half, () -> client.scheduleStop());
    }

    private void add(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Theme.background(ctx, width, height);
        int w = Math.min(200, width - 40) + 28;
        int top = Math.max(70, height / 2 - 36);
        Theme.rounded(ctx, (width - w) / 2, top - 14, w, 126, 10, Theme.PANEL);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(width / 2f, top - 46, 0);
        ctx.getMatrices().scale(2.5f, 2.5f, 1f);
        ctx.drawCenteredTextWithShadow(textRenderer, "RS CLIENT", 0, 0, Theme.TEXT);
        ctx.getMatrices().pop();

        ctx.drawTextWithShadow(textRenderer, "RS Client 1.0 | Minecraft 1.21.1", 6, height - 12, Theme.MUTED);
        String user = client.getSession().getUsername();
        ctx.drawTextWithShadow(textRenderer, user, width - textRenderer.getWidth(user) - 6, 6, Theme.TEXT);
        String note = "Not affiliated with Mojang";
        ctx.drawTextWithShadow(textRenderer, note, width - textRenderer.getWidth(note) - 6, height - 12, Theme.MUTED);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
