package cv.rootsunnylab.rsclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.WorldSavePath;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Saved places, kept separately for every world and server. */
public final class Waypoints {
    public static class Point {
        public String name;
        public double x, y, z;
        public String dimension;
        public int color;
        public boolean visible = true;
        public boolean death;
    }

    private static final int[] COLORS = {0xD9A679, 0x8FB8A8, 0x9AA8D0, 0xC99AB8, 0xC9C28A};
    private static final String DEATH_NAME = "Last Death";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient-waypoints.json");
    private static Map<String, List<Point>> all;

    private Waypoints() {}

    private static Map<String, List<Point>> all() {
        if (all != null) return all;
        try {
            if (Files.exists(FILE)) {
                all = GSON.fromJson(Files.readString(FILE),
                        new TypeToken<Map<String, List<Point>>>() {}.getType());
            }
        } catch (Exception e) {
            RSClient.LOG.warn("Waypoints could not be read", e);
            try { // keep the unreadable file instead of overwriting it
                Files.move(FILE, FILE.resolveSibling("rsclient-waypoints.broken.json"));
            } catch (Exception ignored) {
                RSClient.LOG.warn("Could not back up the waypoint file");
            }
        }
        if (all == null) all = new HashMap<>();
        return all;
    }

    private static String worldKey(MinecraftClient mc) {
        if (mc.getServer() != null) {
            return "sp:" + mc.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath()
                    .normalize().getFileName();
        }
        if (mc.getCurrentServerEntry() != null) return "mp:" + mc.getCurrentServerEntry().address;
        return "unknown";
    }

    /** Waypoints of the world you are in (all dimensions). */
    public static List<Point> current(MinecraftClient mc) {
        return all().computeIfAbsent(worldKey(mc), k -> new ArrayList<>());
    }

    public static String dimension(MinecraftClient mc) {
        return mc.world.getRegistryKey().getValue().toString();
    }

    public static void addHere(MinecraftClient mc, String name) {
        if (mc.player == null || mc.world == null) return;
        List<Point> points = current(mc);
        Point p = here(mc, name.isBlank() ? "Point " + (points.size() + 1) : name.trim());
        p.color = COLORS[points.size() % COLORS.length];
        points.add(p);
        save();
    }

    public static void markDeath(MinecraftClient mc) {
        List<Point> points = current(mc);
        points.removeIf(p -> p.death);
        Point p = here(mc, DEATH_NAME);
        p.color = 0xD06A6A;
        p.death = true;
        points.add(p);
        save();
    }

    private static Point here(MinecraftClient mc, String name) {
        Point p = new Point();
        p.name = name;
        p.x = mc.player.getX();
        p.y = mc.player.getY();
        p.z = mc.player.getZ();
        p.dimension = dimension(mc);
        return p;
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(all()));
        } catch (Exception e) {
            RSClient.LOG.warn("Waypoints could not be saved", e);
        }
    }
}
