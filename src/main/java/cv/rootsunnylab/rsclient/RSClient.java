package cv.rootsunnylab.rsclient;

import cv.rootsunnylab.rsclient.gui.ModMenuScreen;
import cv.rootsunnylab.rsclient.gui.Transitions;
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
    private static KeyBinding fullbrightKey;
    private static double oldGamma = 0.5;
    private static boolean gammaApplied = false;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        Transitions.register();
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        zoomKey = key("zoom", GLFW.GLFW_KEY_C);
        fullbrightKey = key("fullbright", GLFW.GLFW_KEY_G);

        HudRenderCallback.EVENT.register((context, tickCounter) -> Hud.render(context));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new ModMenuScreen(client.currentScreen));
            while (fullbrightKey.wasPressed()) {
                config.fullbright = !config.fullbright;
                config.save();
            }
            applyGamma(client);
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
