package cv.rootsunnylab.rsclient.gui;

import cv.rootsunnylab.rsclient.RSClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Menu background: the bundled night lake, or the player's own PNG. */
public final class Wallpaper {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient-wallpaper.png");
    private static final Identifier BUNDLED = Identifier.of("rsclient", "textures/gui/wallpaper.png");
    private static final Identifier CUSTOM = Identifier.of("rsclient", "custom_wallpaper");

    private static Identifier texture = BUNDLED;
    private static int imageWidth = 640;
    private static int imageHeight = 360;
    private static boolean loaded;

    private Wallpaper() {}

    public static void draw(DrawContext ctx, int width, int height) {
        if (!loaded) {
            loaded = true;
            if (Files.exists(FILE)) load(FILE);
        }
        // cover the screen with a little spare room, then drift slowly across it
        float scale = Math.max(width / (float) imageWidth, height / (float) imageHeight) * 1.06f;
        int w = (int) Math.ceil(imageWidth * scale);
        int h = (int) Math.ceil(imageHeight * scale);
        double t = Util.getMeasuringTimeMs() / 9000.0;
        int x = (int) Math.round((width - w) * (0.5 + 0.5 * Math.sin(t)));
        int y = (height - h) / 2;
        ctx.drawTexture(texture, x, y, w, h, 0f, 0f, imageWidth, imageHeight, imageWidth, imageHeight);
    }

    public static boolean importFrom(Path source) {
        if (!source.getFileName().toString().toLowerCase().endsWith(".png") || !load(source)) return false;
        loaded = true;
        try {
            Files.copy(source, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            RSClient.LOG.warn("Could not save wallpaper", e);
        }
        return true;
    }

    private static boolean load(Path path) {
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() < 320 || image.getHeight() < 180) {
                image.close();
                return false;
            }
            imageWidth = image.getWidth();
            imageHeight = image.getHeight();
            MinecraftClient.getInstance().getTextureManager()
                    .registerTexture(CUSTOM, new NativeImageBackedTexture(image));
            texture = CUSTOM;
            return true;
        } catch (Exception e) {
            RSClient.LOG.warn("Could not load wallpaper {}", path, e);
            return false;
        }
    }
}
