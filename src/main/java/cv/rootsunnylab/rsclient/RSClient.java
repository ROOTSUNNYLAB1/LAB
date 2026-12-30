package cv.rootsunnylab.rsclient;

import cv.rootsunnylab.rsclient.discord.Presence;
import cv.rootsunnylab.rsclient.gui.ModMenuScreen;
import cv.rootsunnylab.rsclient.gui.MusicScreen;
import cv.rootsunnylab.rsclient.music.MusicEngine;
import cv.rootsunnylab.rsclient.gui.Transitions;
import cv.rootsunnylab.rsclient.gui.WaypointScreen;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import cv.rootsunnylab.rsclient.hud.Hud;
import cv.rootsunnylab.rsclient.mixin.SimpleOptionAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RSClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("rsclient");
    public static Config config;
    public static KeyBinding zoomKey;
    private static KeyBinding menuKey;
    public static KeyBinding freelookKey;
    private static KeyBinding waypointKey;
    private static boolean wasDead;
    private static boolean wasArmorLow;
    private static KeyBinding fullbrightKey;
    private static double oldGamma = 0.5;
    private static boolean gammaApplied = false;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        LogTail.install();
        Transitions.register();
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        zoomKey = key("zoom", GLFW.GLFW_KEY_C);
        fullbrightKey = key("fullbright", GLFW.GLFW_KEY_G);
        waypointKey = key("waypoints", GLFW.GLFW_KEY_B);
        freelookKey = key("freelook", GLFW.GLFW_KEY_LEFT_ALT);
        KeyBinding musicKey = key("music", GLFW.GLFW_KEY_M);
        KeyBinding playKey = key("music_play", GLFW.GLFW_KEY_BACKSLASH);
        KeyBinding nextKey = key("music_next", GLFW.GLFW_KEY_RIGHT_BRACKET);
        KeyBinding previousKey = key("music_previous", GLFW.GLFW_KEY_LEFT_BRACKET);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (musicKey.wasPressed()) client.setScreen(new MusicScreen(client.currentScreen));
            MusicEngine music = MusicEngine.peek();
            while (playKey.wasPressed()) if (music != null) music.toggle();
            while (nextKey.wasPressed()) if (music != null) music.next();
            while (previousKey.wasPressed()) if (music != null) music.previous();
            if (music != null) music.tick();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (MusicEngine.peek() != null) MusicEngine.peek().shutdown();
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WaypointRenderer::render);

        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            Hud.render(context);
            cv.rootsunnylab.rsclient.hud.LocatorBar.render(context, tickCounter.getTickDelta(false));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new ModMenuScreen(client.currentScreen));
            while (fullbrightKey.wasPressed()) {
                config.fullbright = !config.fullbright;
                config.save();
            }
            applyGamma(client);
            while (waypointKey.wasPressed()) {
                if (client.world != null) client.setScreen(new WaypointScreen(client.currentScreen));
            }
            Freelook.tick(client);
            watchPlayer(client);
            Presence.tick(client);
            if (config.toggleSprint && client.player != null && client.options.forwardKey.isPressed()) {
                client.player.setSprinting(!client.player.isSneaking() && !client.player.isUsingItem()
                        && !client.player.horizontalCollision
                        && client.player.getHungerManager().getFoodLevel() > 6);
            }
        });

        // Keep fullbright's out-of-range gamma out of options.txt
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (gammaApplied) {
                setGamma(client, oldGamma);
                client.options.write();
            }
        });
    }

    /** Records death spots and warns once when armor is about to break. */
    private static void watchPlayer(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            wasDead = false;
            wasArmorLow = false;
            return;
        }
        boolean dead = client.player.isDead();
        if (dead && !wasDead && config.deathPoint) Waypoints.markDeath(client);
        wasDead = dead;

        boolean low = config.armorAlert && ArmorCheck.lowest(client.player) != null;
        if (low && !wasArmorLow) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f));
        }
        wasArmorLow = low;
    }

    private static void applyGamma(MinecraftClient client) {
        if (config.fullbright && !gammaApplied) {
            oldGamma = client.options.getGamma().getValue();
            setGamma(client, 16.0);
            gammaApplied = true;
        } else if (!config.fullbright && gammaApplied) {
            setGamma(client, oldGamma);
            gammaApplied = false;
        }
    }

    private static void setGamma(MinecraftClient client, double value) {
        ((SimpleOptionAccessor) (Object) client.options.getGamma()).rsclient$setValue(value);
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.rsclient." + name, InputUtil.Type.KEYSYM, code, "category.rsclient"));
    }
}
