package cv.rootsunnylab.rsclient.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import cv.rootsunnylab.rsclient.RSClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Liked songs, kept on this PC. */
public final class Library {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rsclient-music.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static List<Song> liked;

    private Library() {}

    public static List<Song> liked() {
        if (liked != null) return liked;
        try {
            if (Files.exists(FILE)) {
                liked = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Song>>() {}.getType());
            }
        } catch (Exception e) {
            RSClient.LOG.warn("Liked songs could not be read", e);
            try { // keep the unreadable file instead of overwriting it
                Files.move(FILE, FILE.resolveSibling("rsclient-music.broken.json"));
            } catch (Exception ignored) {
                RSClient.LOG.warn("Could not back up the music file");
            }
        }
        if (liked == null) liked = new ArrayList<>();
        liked.removeIf(s -> s == null || s.id == null || s.title == null);
        return liked;
    }

    public static boolean isLiked(Song song) {
        return liked().stream().anyMatch(s -> s.id.equals(song.id));
    }

    public static void toggle(Song song) {
        if (!liked().removeIf(s -> s.id.equals(song.id))) liked().add(0, song);
        try {
            Files.writeString(FILE, GSON.toJson(liked));
        } catch (Exception e) {
            RSClient.LOG.warn("Liked songs could not be saved", e);
        }
    }
}
