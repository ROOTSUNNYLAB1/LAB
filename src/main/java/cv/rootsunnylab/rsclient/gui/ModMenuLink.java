package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/** Mod Menu is optional, so it is reached by reflection. */
public final class ModMenuLink {
    private ModMenuLink() {}

    public static boolean present() {
        return FabricLoader.getInstance().isModLoaded("modmenu");
    }

    public static void open(Screen parent) {
        try {
            Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
            MinecraftClient.getInstance().setScreen(
                    (Screen) api.getMethod("createModsScreen", Screen.class).invoke(null, parent));
        } catch (ReflectiveOperationException e) {
            RSClient.LOG.warn("Could not open Mod Menu", e);
        }
    }
}
