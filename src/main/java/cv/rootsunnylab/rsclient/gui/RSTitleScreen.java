package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.LocalSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.PlayerSkinWidget;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

/** Menu in a left sidebar, player's skin on the right (drag to rotate). */
public class RSTitleScreen extends Screen {
    private int side;

    public RSTitleScreen() {
        super(Text.literal("RS Client"));
    }

    @Override
    protected void init() {
        side = Math.max(120, Math.min(190, width / 3));
        int y = Math.max(56, height / 2 - 62);
        add("Singleplayer", y, () -> client.setScreen(new SelectWorldScreen(this)));
        add("Multiplayer", y + 25, () -> client.setScreen(new MultiplayerScreen(this)));
        add("RS Menu", y + 50, () -> client.setScreen(new ModMenuScreen(this)));
        add("Options", y + 75, () -> client.setScreen(new OptionsScreen(this, client.options)));
        add("Quit Game", y + 106, () -> client.scheduleStop());

        int skinH = Math.min(220, (int) (height * 0.66));
        int skinW = skinH * 2 / 3;
        Supplier<SkinTextures> account = client.getSkinProvider().getSkinTexturesSupplier(client.getGameProfile());
        PlayerSkinWidget skin = new PlayerSkinWidget(skinW, skinH, client.getEntityModelLoader(), () -> {
            SkinTextures local = LocalSkin.textures();
            return local != null ? local : account.get();
        });
        skin.setPosition(skinCenter() - skinW / 2, (height - skinH) / 2);
        addDrawableChild(skin);
    }

    @Override
    public void filesDragged(List<Path> paths) {
        for (Path path : paths) {
            if (LocalSkin.importFrom(path)) return;
        }
    }

    private int skinCenter() {
        return side + (width - side) / 2;
    }

    private void add(String label, int y, Runnable action) {
        addDrawableChild(new SidebarButton(14, y, side - 28, 21, label, action));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Theme.background(ctx, width, height);
        ctx.fill(0, 0, side, height, Theme.PANEL);
        ctx.fill(side, 0, side + 1, height, Theme.BORDER);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(16, 18, 0);
        ctx.getMatrices().scale(2f, 2f, 1f);
        ctx.drawTextWithShadow(textRenderer, "RS", 0, 0, Theme.ACCENT);
        ctx.drawTextWithShadow(textRenderer, " CLIENT", textRenderer.getWidth("RS"), 0, Theme.TEXT);
        ctx.getMatrices().pop();
        Theme.rounded(ctx, 16, 40, 36, 2, 1, Theme.ACCENT);

        ctx.drawTextWithShadow(textRenderer, "Minecraft 1.21.1", 16, height - 14, Theme.MUTED);

        // shadow under the skin, name plate above it
        int cx = skinCenter();
        int skinH = Math.min(220, (int) (height * 0.66));
        int feet = (height + skinH) / 2;
        Theme.rounded(ctx, cx - 40, feet - 4, 80, 10, 5, 0x60000000);
        String user = client.getSession().getUsername();
        int tw = textRenderer.getWidth(user);
        int top = Math.max(6, (height - skinH) / 2 - 20);
        Theme.rounded(ctx, cx - tw / 2 - 8, top, tw + 16, 16, 6, Theme.PANEL);
        ctx.drawCenteredTextWithShadow(textRenderer, user, cx, top + 4, Theme.TEXT);

        ctx.drawCenteredTextWithShadow(textRenderer, "Drop a 64x64 skin PNG here", cx,
                Math.min(height - 28, feet + 10), Theme.MUTED);

        String note = "Not affiliated with Mojang";
        ctx.drawTextWithShadow(textRenderer, note, width - textRenderer.getWidth(note) - 6, height - 14, Theme.MUTED);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
