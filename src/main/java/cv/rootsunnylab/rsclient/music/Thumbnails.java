package cv.rootsunnylab.rsclient.music;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Small cover pictures, at most 48 kept in memory. */
public final class Thumbnails {
    private static final int W = 160;
    private static final int H = 90;
    private static final int KEEP = 48;

    private static final class Entry {
        Identifier texture;
        long readyAt;
    }

    private static final Map<String, Entry> CACHE = new LinkedHashMap<>(64, 0.75f, true);
    private static HttpClient http;
    private static int nextId;

    private Thumbnails() {}

    /** Draws the cover, or a dark tile while it is on its way. Fades in when it arrives. */
    public static void draw(DrawContext ctx, String id, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, 0xFF161616);
        Entry entry = CACHE.get(id);
        if (entry == null) {
            entry = new Entry();
            CACHE.put(id, entry);
            fetch(id, entry);
            trim();
        }
        if (entry.texture == null) return;
        float in = Math.min(1f, (System.currentTimeMillis() - entry.readyAt) / 250f);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        ctx.setShaderColor(1f, 1f, 1f, in);
        ctx.drawTexture(entry.texture, x, y, w, h, 0f, 0f, W, H, W, H);
        ctx.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static void trim() {
        var eldest = CACHE.entrySet().iterator();
        while (CACHE.size() > KEEP && eldest.hasNext()) {
            Entry entry = eldest.next().getValue();
            if (entry.texture != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(entry.texture);
            eldest.remove();
        }
    }

    private static void fetch(String id, Entry entry) {
        if (!id.matches("[A-Za-z0-9_-]{6,20}")) return;
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://i.ytimg.com/vi/" + id + "/mqdefault.jpg"))
                .timeout(Duration.ofSeconds(10)).build();
        http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
            if (response.statusCode() != 200) return;
            try {
                BufferedImage source = ImageIO.read(new ByteArrayInputStream(response.body()));
                if (source == null) return;
                BufferedImage small = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(source, 0, 0, W, H, null);
                g.dispose();
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                ImageIO.write(small, "png", png); // the game only reads PNG
                NativeImage image = NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
                MinecraftClient.getInstance().execute(() -> {
                    if (CACHE.get(id) != entry) {
                        image.close();
                        return;
                    }
                    Identifier texture = Identifier.of("rsclient", "cover/" + nextId++);
                    MinecraftClient.getInstance().getTextureManager()
                            .registerTexture(texture, new NativeImageBackedTexture(image));
                    entry.texture = texture;
                    entry.readyAt = System.currentTimeMillis();
                });
            } catch (Exception ignored) {
                // the dark tile stays
            }
        });
    }
}
