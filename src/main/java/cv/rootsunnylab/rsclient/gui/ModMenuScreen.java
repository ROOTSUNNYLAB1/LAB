package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.ClientSky;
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

    private static final String[] TABS = {"HUD", "Utility", "Performance", "Chat/View"};
    private static int tab;

    private final Screen parent;
    private long openedAt = Util.getMeasuringTimeMs();

    public ModMenuScreen(Screen parent) {
        super(Text.literal("RS Menu"));
        this.parent = parent;
    }

    private Module[] modules() {
        Config c = RSClient.config;
        return switch (tab) {
            case 0 -> new Module[]{
                    new Module("FPS", () -> c.fpsHud, v -> c.fpsHud = v),
                    new Module("CPS", () -> c.cpsHud, v -> c.cpsHud = v),
                    new Module("Coords", () -> c.coordsHud, v -> c.coordsHud = v),
                    new Module("Ping", () -> c.pingHud, v -> c.pingHud = v),
                    new Module("Keystrokes", () -> c.keystrokes, v -> c.keystrokes = v),
                    new Module("Armor", () -> c.armorHud, v -> c.armorHud = v),
                    new Module("Effects", () -> c.effectsHud, v -> c.effectsHud = v),
                    new Module("Clock", () -> c.clockHud, v -> c.clockHud = v),
                    new Module("RAM", () -> c.ramHud, v -> c.ramHud = v),
                    new Module("Server IP", () -> c.serverHud, v -> c.serverHud = v),
            };
            case 1 -> new Module[]{
                    new Module("Auto Sprint", () -> c.toggleSprint, v -> c.toggleSprint = v),
                    new Module("Fullbright", () -> c.fullbright, v -> c.fullbright = v),
                    new Module("Waypoints", () -> c.waypoints, v -> c.waypoints = v),
                    new Module("Death Point", () -> c.deathPoint, v -> c.deathPoint = v),
                    new Module("Armor Alert", () -> c.armorAlert, v -> c.armorAlert = v),
                    new Module("Freelook", () -> c.freelook, v -> c.freelook = v),
                    new Module("RS Menus", () -> c.customMenus, v -> c.customMenus = v),
            };
            case 3 -> new Module[]{
                    new Module("Music HUD", () -> c.musicHud, v -> c.musicHud = v),
                    new Module("Song on Discord", () -> c.discordSong, v -> c.discordSong = v),
                    new Module("Locator Bar", () -> c.locatorBar, v -> c.locatorBar = v),
                    new Module("Chat Heads", () -> c.chatHeads, v -> c.chatHeads = v),
                    new Module("Chat Time", () -> c.chatTime, v -> c.chatTime = v),
                    new Module("Long Chat", () -> c.chatHistory, v -> c.chatHistory = v),
                    new Module("Low Fire", () -> c.lowFire, v -> c.lowFire = v),
                    new Module("Low Shield", () -> c.lowShield, v -> c.lowShield = v),
            };
            default -> new Module[]{
                    new Module("Idle FPS cap", () -> c.unfocusedLimit, v -> c.unfocusedLimit = v),
                    new Module("Culling", () -> c.entityCulling, v -> c.entityCulling = v),
                    new Module("Low particles", () -> c.fewerParticles, v -> c.fewerParticles = v),
                    new Module("No rain", () -> c.noWeather, v -> c.noWeather = v),
            };
        };
    }

    private int top() {
        return Math.max(2, height / 2 - 118);
    }

    @Override
    protected void init() {
        int left = width / 2 - 154;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(TABS[i], left + i * 78, top() + 24, 74, () -> {
                tab = index;
                clearAndInit();
            });
        }
        button("Music", left + 248, top() + 4, 60, () -> client.setScreen(new MusicScreen(this)));
        Module[] mods = modules();
        for (int i = 0; i < mods.length; i++) {
            Module mod = mods[i];
            addDrawableChild(new ToggleButton(left + (i % 2) * 156, top() + 52 + (i / 2) * 23,
                    152, 20, mod.name(), 30 + i * 30, mod.get(), () -> {
                mod.set().accept(!mod.get().getAsBoolean());
                RSClient.config.save();
            }));
        }
        int row = top() + 168;
        button("Edit HUD", left, row, 100, () -> client.setScreen(new HudEditorScreen(this)));
        button("Crosshair", left + 104, row, 100, () -> client.setScreen(new CrosshairScreen(this)));
        ButtonWidget waypoints = button("Waypoints", left + 208, row, 100,
                () -> client.setScreen(new WaypointScreen(this)));
        waypoints.active = client.world != null;
        button("Profile: " + Config.PROFILES[RSClient.config.profile], left, row + 22, 100, () -> {
            RSClient.config.nextProfile();
            RSClient.config.save();
            clearAndInit();
        });
        button("Discord", left + 104, row + 22, 100, () -> client.setScreen(new DiscordScreen(this)));
        button("Done", left + 208, row + 22, 100, this::close);
        button("Screenshots", left, row + 44, 100, () -> client.setScreen(new GalleryScreen(this)));
        button("Time: " + ClientSky.TIMES[ClientSky.time()], left + 104, row + 44, 100, () -> {
            RSClient.config.timeMode = (ClientSky.time() + 1) % ClientSky.TIMES.length;
            RSClient.config.save();
            clearAndInit();
        });
        button("Sky: " + ClientSky.WEATHER[ClientSky.weather()], left + 208, row + 44, 100, () -> {
            RSClient.config.weatherMode = (ClientSky.weather() + 1) % ClientSky.WEATHER.length;
            RSClient.config.save();
            clearAndInit();
        });
    }

    private ButtonWidget button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float in = Anim.intro(openedAt, 0, 250);
        if (client.world == null) Theme.background(ctx, width, height);
        else ctx.fill(0, 0, width, height, Anim.fade(0x90000000, in));

        int grow = Math.round(in * 162);
        ctx.fill(width / 2 - grow, top(), width / 2 + grow, top() + 236, Theme.PANEL);
        ctx.fill(width / 2 - grow, top(), width / 2 + grow, top() + 2, Theme.ACCENT);
        // underline of the open tab
        int x = width / 2 - 154 + tab * 78;
        ctx.fill(x, top() + 46, x + 74, top() + 48, Theme.ACCENT);
        ctx.drawCenteredTextWithShadow(textRenderer, "RS CLIENT", width / 2, top() + 10, Theme.TEXT);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
