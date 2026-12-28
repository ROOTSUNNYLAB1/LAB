package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.LocalSkin;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.mixin.PlayerSkinWidgetAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.PlayerSkinWidget;
import net.minecraft.client.util.SkinTextures;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

/** Menu in a left sidebar, player's skin on the right (drag to rotate). */
public class RSTitleScreen extends Screen {
    private long openedAt = Util.getMeasuringTimeMs();
    private int side;
    private int skinHeight;
    private int skinWidth;
    private PlayerSkinWidget skin;
    private float swayYaw = Float.NaN;
    private boolean userRotated;

    public RSTitleScreen() {
        super(Text.literal("RS Client"));
    }

    @Override
    public void onDisplayed() {
        openedAt = Util.getMeasuringTimeMs(); // replay the intro when coming back
    }

    @Override
    protected void init() {
        side = Math.max(120, Math.min(190, width / 3));
        boolean modMenu = FabricLoader.getInstance().isModLoaded("modmenu");
        int y = Math.max(48, height / 2 - (modMenu ? 74 : 62));
        add("Singleplayer", y, 80, () -> client.setScreen(new SelectWorldScreen(this)));
        add("Multiplayer", y += 24, 130, () -> client.setScreen(new MultiplayerScreen(this)));
        add("RS Menu", y += 24, 180, () -> client.setScreen(new ModMenuScreen(this)));
        if (modMenu) add("Mods", y += 24, 230, this::openModMenu);
        add("Options", y += 24, 280, () -> client.setScreen(new OptionsScreen(this, client.options)));
        add("Quit Game", y + 31, 330, () -> client.scheduleStop());

        skinHeight = Math.min(220, (int) (height * 0.66));
        skinWidth = skinHeight * 2 / 3;
        Supplier<SkinTextures> account = client.getSkinProvider().getSkinTexturesSupplier(client.getGameProfile());
        skin = new PlayerSkinWidget(skinWidth, skinHeight, client.getEntityModelLoader(), () -> {
            SkinTextures local = LocalSkin.textures();
            return local != null ? local : account.get();
        });
        skin.setPosition(skinCenter() - skinWidth / 2, (height - skinHeight) / 2);
        addDrawableChild(skin);
        swayYaw = Float.NaN;
        userRotated = false;
    }

    private void add(String label, int y, int delay, Runnable action) {
        addDrawableChild(new SidebarButton(14, y, side - 28, 21, label, delay, () -> openedAt, action));
    }

    /** Mod Menu is optional, so it is called by reflection. */
    private void openModMenu() {
        try {
            Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
            client.setScreen((Screen) api.getMethod("createModsScreen", Screen.class).invoke(null, this));
        } catch (ReflectiveOperationException e) {
            RSClient.LOG.warn("Could not open Mod Menu", e);
        }
    }

    @Override
    public void filesDragged(List<Path> paths) {
        for (Path path : paths) {
            if (LocalSkin.importFrom(path) || Wallpaper.importFrom(path)) return;
        }
    }

    private int skinCenter() {
        return side + (width - side) / 2;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        animateSkin();
        super.render(ctx, mouseX, mouseY, delta);
    }

    /** Slides the model up on open, then turns it gently until the player drags it. */
    private void animateSkin() {
        float in = Anim.intro(openedAt, 150, 600);
        int baseY = (height - skinHeight) / 2;
        skin.setY(baseY + Math.round((1f - in) * (height - baseY)));

        PlayerSkinWidgetAccessor rotation = (PlayerSkinWidgetAccessor) skin;
        if (!Float.isNaN(swayYaw) && rotation.rsclient$getYaw() != swayYaw) userRotated = true;
        if (userRotated) return;
        swayYaw = 20f + (float) Math.sin((Util.getMeasuringTimeMs() - openedAt) / 1400.0) * 22f;
        rotation.rsclient$setYaw(swayYaw);
    }

    private void drawLogo(DrawContext ctx) {
        String logo = "RS CLIENT";
        int x = 0;
        for (int i = 0; i < logo.length(); i++) {
            String letter = String.valueOf(logo.charAt(i));
            float in = Anim.intro(openedAt, 100 + i * 45, 350);
            if (in > 0.05f) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(14 + x * 2, 18 + (1f - in) * 12, 0);
                ctx.getMatrices().scale(2f, 2f, 1f);
                ctx.drawTextWithShadow(textRenderer, letter, 0, 0, Anim.fade(Theme.TEXT, in));
                ctx.getMatrices().pop();
            }
            x += textRenderer.getWidth(letter);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Theme.background(ctx, width, height);
        float panel = Anim.intro(openedAt, 0, 350);
        int edge = Math.round(side * panel);
        ctx.fill(0, 0, edge, height, Theme.PANEL);
        ctx.fill(edge, 0, edge + 1, height, Theme.BORDER);

        float title = Anim.intro(openedAt, 100, 450);
        drawLogo(ctx);
        ctx.fill(14, 40, 14 + Math.round(36 * Anim.intro(openedAt, 300, 500)), 42, Theme.ACCENT);
        if (title > 0.05f) {
            ctx.drawTextWithShadow(textRenderer, "Minecraft 1.21.1", 14, height - 14,
                    Anim.fade(Theme.MUTED, title));
        }

        float name = Anim.intro(openedAt, 450, 400);
        int cx = skinCenter();
        int feet = (height + skinHeight) / 2;
        int shadow = Math.round(40 * name);
        ctx.fill(cx - shadow, feet - 3, cx + shadow, feet + 3, 0x50000000);
        if (name > 0.05f) {
            String user = client.getSession().getUsername();
            int tw = textRenderer.getWidth(user);
            int top = Math.max(6, (height - skinHeight) / 2 - 20);
            ctx.fill(cx - tw / 2 - 8, top, cx + tw / 2 + 8, top + 16, Anim.fade(Theme.PANEL, name));
            ctx.drawCenteredTextWithShadow(textRenderer, user, cx, top + 4, Anim.fade(Theme.TEXT, name));
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
