package cv.rootsunnylab.rsclient.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Pause menu in the same sidebar style as the home screen. */
public class RSPauseScreen extends Screen {
    private long openedAt = Util.getMeasuringTimeMs();
    private int side;
    private int row;

    public RSPauseScreen() {
        super(Text.literal("Paused"));
    }

    @Override
    public void onDisplayed() {
        openedAt = Util.getMeasuringTimeMs();
    }

    @Override
    protected void init() {
        side = Math.max(130, Math.min(190, width / 3));
        row = 0;
        add("Back to Game", this::close);
        add("Advancements", () -> client.setScreen(new AdvancementsScreen(
                client.player.networkHandler.getAdvancementHandler(), this)));
        add("Statistics", () -> client.setScreen(new StatsScreen(this, client.player.getStatHandler())));
        add("RS Menu", () -> client.setScreen(new ModMenuScreen(this)));
        if (ModMenuLink.present()) add("Mods", () -> ModMenuLink.open(this));
        add("Options", () -> client.setScreen(new OptionsScreen(this, client.options)));
        if (client.getServer() != null && !client.getServer().isRemote()) {
            add("Open to LAN", () -> client.setScreen(new OpenToLanScreen(this)));
        }
        add(client.isInSingleplayer() ? "Save and Quit" : "Disconnect", this::leave);
    }

    private void add(String label, Runnable action) {
        int y = Math.max(46, height / 2 - 88) + row * 22;
        addDrawableChild(new SidebarButton(14, y, side - 28, 20, label, row * 35, () -> openedAt, action));
        row++;
    }

    /** Same steps as the vanilla Disconnect button. */
    private void leave() {
        boolean singleplayer = client.isInSingleplayer();
        ServerInfo server = client.getCurrentServerEntry();
        client.getAbuseReportContext().tryShowDraftScreen(client, this, () -> {
            client.world.disconnect();
            if (singleplayer) client.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
            else client.disconnect();
            TitleScreen title = new TitleScreen();
            if (singleplayer) client.setScreen(title);
            else if (server != null && server.isRealm()) client.setScreen(new RealmsMainScreen(title));
            else client.setScreen(new MultiplayerScreen(title));
        }, true);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float in = Anim.intro(openedAt, 0, 300);
        ctx.fill(0, 0, width, height, Anim.fade(0x80000000, in));
        int edge = Math.round(side * in);
        ctx.fill(0, 0, edge, height, Theme.PANEL);
        ctx.fill(edge, 0, edge + 1, height, Theme.BORDER);

        ctx.getMatrices().push();
        ctx.getMatrices().translate(14, 16, 0);
        ctx.getMatrices().scale(2f, 2f, 1f);
        ctx.drawTextWithShadow(textRenderer, "PAUSED", 0, 0, Anim.fade(Theme.TEXT, Math.max(0.05f, in)));
        ctx.getMatrices().pop();
        ctx.fill(14, 36, 14 + Math.round(36 * in), 38, Theme.ACCENT);
    }
}
