package cv.rootsunnylab.rsclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** A skin PNG picked by the player, stored in config/rsclient-skin.png. */
public final class LocalSkin {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient-skin.png");
    private static final Identifier ID = Identifier.of("rsclient", "local_skin");
    private static SkinTextures textures;
    private static boolean loaded;

    private LocalSkin() {}

    /** Null when no local skin is set. Call on the render thread. */
    public static SkinTextures textures() {
        if (!loaded) {
            loaded = true;
            if (Files.exists(FILE)) load(FILE);
        }
        return textures;
    }

    public static boolean importFrom(Path source) {
        if (!source.getFileName().toString().toLowerCase().endsWith(".png") || !load(source)) return false;
        loaded = true;
        try {
            Files.copy(source, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            RSClient.LOG.warn("Could not save skin", e);
        }
        return true;
    }

    private static boolean load(Path path) {
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                image.close();
                return false;
            }
            // Slim (3px arm) skins leave this pixel empty
            boolean slim = (image.getColor(54, 20) >>> 24) == 0;
            MinecraftClient.getInstance().getTextureManager()
                    .registerTexture(ID, new NativeImageBackedTexture(image));
            textures = new SkinTextures(ID, null, null, null,
                    slim ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, false);
            return true;
        } catch (Exception e) {
            RSClient.LOG.warn("Could not load skin {}", path, e);
            return false;
        }
    }
}
